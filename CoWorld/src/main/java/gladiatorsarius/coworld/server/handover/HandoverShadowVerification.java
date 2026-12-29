package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The optional shadow verification of docs/handover.md: after a commit, the state the commit installed is compared
 * with what the new owner really holds, at the boundary the commit names.
 *
 * <p>Comparison is by canonical digest at that boundary, never at arrival time: the boundary is fixed here when the
 * commit lands, and a digest of a chunk as it stands when a message happens to arrive would compare a different state.
 * The baseline is taken once, at the commit, from the state the real server held for the unit then; keeping the
 * digest instead of the copy means a later change to that copy cannot turn an agreeing destination into a mismatch.
 *
 * <p>Only digests travel. A mismatch does not publish anything: it selects the former owner's complete state at the
 * compared boundary by asking {@link Recovery} to run the transfer back, which is an ordinary handover with a fresh
 * generation. If that former owner cannot take the unit, nothing here grants authority: the caller falls to disconnect
 * recovery. With {@code handover_verification_ticks} at its default 0 this class holds nothing and asks for nothing, so
 * a server with verification off behaves exactly as before.
 *
 * <p>Server thread only, like the ledger and the coordinator it answers to.
 */
public final class HandoverShadowVerification {
	/** What a shadow compares against: the real server's canonical digest of one member at one boundary. */
	@FunctionalInterface
	public interface Digests {
		/** The canonical digest of one member at the boundary, or null when the server cannot produce it. */
		byte[] canonical(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary);
	}

	/** Starts the transfer back to the former owner. Returns false when that owner cannot take the unit now. */
	@FunctionalInterface
	public interface Recovery {
		boolean transferBack(TransferUnit unit, OwnershipLedger.Owner from, OwnershipLedger.Owner to, long now);
	}

	/** One live shadow: the committed transfer, its boundary, the baseline and the tick it stops being verified. */
	public record Shadow(long attemptId, TransferUnit unit, OwnershipLedger.Owner formerOwner,
						OwnershipLedger.Owner newOwner, Map<ChunkPos, HandoverPackets.Frontier> boundary,
						Map<ChunkPos, byte[]> baseline, long expiresAt) {
		public Shadow {
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(formerOwner, "former owner");
			Objects.requireNonNull(newOwner, "new owner");
			boundary = Map.copyOf(boundary);
			baseline = Map.copyOf(baseline);
			if (!unit.chunks().equals(boundary.keySet())) {
				throw new IllegalArgumentException("a shadow boundary covers exactly its unit");
			}
			if (!unit.chunks().containsAll(baseline.keySet())) {
				throw new IllegalArgumentException("a shadow baseline covers only its unit");
			}
		}
	}

	/** What one comparison decided. */
	public enum Verdict {
		/** Every member's digest agreed at the boundary. */
		MATCH,
		/** A member differed, and the transfer back was started. */
		MISMATCH,
		/** A member differed but the former owner cannot take the unit now, so recovery is not this path's. */
		UNAVAILABLE,
		/** No shadow is live for that attempt, or the report did not come from the owner the shadow names. */
		STALE
	}

	private final int verificationTicks;
	private final Digests digests;
	private final Recovery recovery;
	private final Map<Long, Shadow> shadows = new LinkedHashMap<>();

	public HandoverShadowVerification(int verificationTicks, Digests digests, Recovery recovery) {
		if (verificationTicks < 0) throw new IllegalArgumentException("negative verification window");
		this.verificationTicks = verificationTicks;
		this.digests = Objects.requireNonNull(digests);
		this.recovery = Objects.requireNonNull(recovery);
	}

	/** Whether this server verifies at all. Off is the default, and an off server keeps no shadow. */
	public boolean enabled() {
		return verificationTicks > 0;
	}

	/**
	 * Start a shadow for one committed transfer, taking the baseline at that moment. Does nothing when verification is
	 * off, so a transfer costs the same as before.
	 *
	 * @return the shadow that was kept, or empty when nothing is verified
	 */
	public Optional<Shadow> committed(OwnershipLedger.Commit commit, long now) {
		if (!enabled() || commit == null) return Optional.empty();
		var installed = commit.installed();
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		var baseline = new LinkedHashMap<ChunkPos, byte[]>();
		for (var member : commit.offer().unit().chunks()) {
			var frontier = installed.boundary().chunks().get(member);
			if (frontier == null) return Optional.empty();
			var wire = new HandoverPackets.Frontier(frontier.completedTick(), frontier.version());
			boundary.put(member, wire);
			// A member the real server cannot hash is left out: it is not compared, and an empty answer is not a match.
			var digest = digests.canonical(commit.offer().unit().dimension(), member, wire);
			if (digest != null) baseline.put(member, digest);
		}
		var shadow = new Shadow(commit.offer().id(), commit.offer().unit(), commit.offer().source(),
			commit.ownership().owner(), boundary, baseline, now + verificationTicks);
		shadows.put(shadow.attemptId(), shadow);
		CoWorldLog.debug("[handover] shadow started attempt={} members={} compared={} until={}",
			shadow.attemptId(), shadow.unit().chunks().size(), shadow.baseline().size(), shadow.expiresAt());
		return Optional.of(shadow);
	}

	/** Forget a shadow whose request could not be sent: nothing will answer it. */
	public boolean drop(long attemptId) {
		return shadows.remove(attemptId) != null;
	}

	/**
	 * Compare one report against the shadow. A report that does not answer for every member is refused as stale rather
	 * than treated as a partial match: an unanswered member is not an agreeing one. A report from any role but the new
	 * owner the shadow names is refused the same way, because the comparison is about that owner's state.
	 */
	public Verdict report(long attemptId, OwnershipLedger.Owner reporter, Map<ChunkPos, byte[]> reported, long now) {
		var shadow = shadows.remove(attemptId);
		if (shadow == null) return Verdict.STALE;
		if (!shadow.newOwner().equals(reporter) || reported == null
				|| !reported.keySet().equals(shadow.unit().chunks())) {
			CoWorldLog.debug("[handover] shadow report refused attempt={} reporter={}", attemptId, reporter);
			return Verdict.STALE;
		}
		for (var member : shadow.unit().chunks()) {
			var expected = shadow.baseline().get(member);
			if (expected == null || Arrays.equals(expected, reported.get(member))) continue;
			CoWorldLog.debug("[handover] shadow mismatch attempt={} member={} boundary={}",
				attemptId, member, shadow.boundary().get(member));
			boolean started = recovery.transferBack(shadow.unit(), shadow.newOwner(), shadow.formerOwner(), now);
			return started ? Verdict.MISMATCH : Verdict.UNAVAILABLE;
		}
		CoWorldLog.debug("[handover] shadow matched attempt={} members={}", attemptId, shadow.unit().chunks().size());
		return Verdict.MATCH;
	}

	/**
	 * Drop the shadows whose window has passed. A shadow that never got its report is dropped here: the destination
	 * did not answer inside the window, and comparing after it would compare a state that has moved on.
	 */
	public int expire(long now) {
		if (shadows.isEmpty()) return 0;
		int dropped = 0;
		var iterator = shadows.values().iterator();
		while (iterator.hasNext()) {
			var shadow = iterator.next();
			if (now < shadow.expiresAt()) continue;
			iterator.remove();
			dropped++;
			CoWorldLog.debug("[handover] shadow expired attempt={}", shadow.attemptId());
		}
		return dropped;
	}

	/** The live shadows, for a test and for a caller that reports state. */
	public List<Shadow> live() {
		return List.copyOf(new ArrayList<>(shadows.values()));
	}
}
