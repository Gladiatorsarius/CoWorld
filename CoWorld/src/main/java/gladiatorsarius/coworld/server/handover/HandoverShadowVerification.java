package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Arrays;
import java.util.LinkedHashMap;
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
 * <p>Detection only. A mismatch is reported at warn and nothing moves: the recovery docs/handover.md describes
 * installs the former owner's complete state at the compared tick, and the install seam for that is not wired, so a
 * transfer back here would install the very state that just failed the comparison. Until that seam exists a mismatch
 * is a fact to act on by hand, not an authority transfer.
 *
 * <p>With {@code handover_verification_ticks} at its default 0 this class holds nothing and asks for nothing, so a
 * server with verification off behaves exactly as before. Server thread only, like the ledger it answers to.
 */
public final class HandoverShadowVerification {
	/** What a shadow compares against: the real server's canonical digest of one member at one boundary. */
	@FunctionalInterface
	public interface Digests {
		/** The canonical digest of one member at the boundary, or null when the server cannot produce it. */
		byte[] canonical(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary);
	}

	/**
	 * The state a shadow keeps, so a mismatch has something to install. It is the same capture the digest is taken
	 * from, kept whole instead of hashed: docs/handover.md selects "the former owner's complete transfer-unit shadow
	 * snapshot at the compared completed tick K", and a digest cannot be installed.
	 */
	@FunctionalInterface
	public interface States {
		/** The canonical state of one member at the boundary, or null when the server cannot capture it. */
		byte[] state(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary);
	}

	/** One live shadow: the committed transfer, its boundary, the baseline and the tick it stops being verified. */
	public record Shadow(long attemptId, TransferUnit unit, OwnershipLedger.Owner formerOwner,
						OwnershipLedger.Owner newOwner, Map<ChunkPos, HandoverPackets.Frontier> boundary,
						Map<ChunkPos, byte[]> baseline, Map<ChunkPos, byte[]> state, long expiresAt) {
		public Shadow {
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(formerOwner, "former owner");
			Objects.requireNonNull(newOwner, "new owner");
			boundary = Map.copyOf(boundary);
			baseline = Map.copyOf(baseline);
			state = Map.copyOf(state);
			if (!unit.chunks().equals(boundary.keySet())) {
				throw new IllegalArgumentException("a shadow boundary covers exactly its unit");
			}
			if (!unit.chunks().containsAll(baseline.keySet())) {
				throw new IllegalArgumentException("a shadow baseline covers only its unit");
			}
			if (!unit.chunks().containsAll(state.keySet())) {
				throw new IllegalArgumentException("a shadow state covers only its unit");
			}
		}
	}

	/** What one comparison decided. */
	public enum Verdict {
		/** Every member the server could hash agreed at the boundary. */
		MATCH,
		/** A member differed. Reported, and nothing else: recovery is not live. */
		DETECTED,
		/** Nothing was compared, because the server could hash no member of the unit. Not a match. */
		UNCOMPARED,
		/** No live shadow for that attempt, or a report that is not this shadow's to compare. */
		STALE
	}

	private final int verificationTicks;
	private final Digests digests;
	private final States states;
	private final Map<Long, Shadow> shadows = new LinkedHashMap<>();

	public HandoverShadowVerification(int verificationTicks, Digests digests, States states) {
		if (verificationTicks < 0) throw new IllegalArgumentException("negative verification window");
		this.verificationTicks = verificationTicks;
		this.digests = Objects.requireNonNull(digests);
		this.states = Objects.requireNonNull(states);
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
		var state = new LinkedHashMap<ChunkPos, byte[]>();
		for (var member : commit.offer().unit().chunks()) {
			var frontier = installed.boundary().chunks().get(member);
			if (frontier == null) return Optional.empty();
			var wire = new HandoverPackets.Frontier(frontier.completedTick(), frontier.version());
			boundary.put(member, wire);
			// A member the real server cannot hash is left out: it is not compared, and an empty answer is not a match.
			var digest = digests.canonical(commit.offer().unit().dimension(), member, wire);
			if (digest != null) baseline.put(member, digest);
			// The same capture, kept whole: it is what a selected recovery installs, and it is only worth keeping for a
			// member that can be compared at all.
			if (digest == null) continue;
			var captured = states.state(commit.offer().unit().dimension(), member, wire);
			if (captured != null) state.put(member, captured);
		}
		var shadow = new Shadow(commit.offer().id(), commit.offer().unit(), commit.offer().source(),
			commit.ownership().owner(), boundary, baseline, state, now + verificationTicks);
		shadows.put(shadow.attemptId(), shadow);
		CoWorldLog.debug("[handover] shadow started attempt={} members={} compared={} kept={} until={}",
			shadow.attemptId(), shadow.unit().chunks().size(), shadow.baseline().size(), shadow.state().size(),
			shadow.expiresAt());
		return Optional.of(shadow);
	}

	/** The live shadow for one attempt, so a mismatch can still be recovered after its report is compared. */
	public Optional<Shadow> shadow(long attemptId) {
		return Optional.ofNullable(shadows.get(attemptId));
	}

	/** Forget a shadow whose request could not be sent: nothing will answer it. */
	public boolean drop(long attemptId) {
		return shadows.remove(attemptId) != null;
	}

	/**
	 * Compare one report against the shadow.
	 *
	 * <p>A report that is not this shadow's to compare - a reporter that is not the owner the shadow names, or a set of
	 * members that is not the unit's - is refused and the shadow is kept: a damaged or misdirected message must not
	 * spend the one comparison the window allows. Only a report that passes those checks ends the shadow.
	 */
	public Verdict report(long attemptId, OwnershipLedger.Owner reporter, Map<ChunkPos, byte[]> reported, long now) {
		var shadow = shadows.get(attemptId);
		if (shadow == null) return Verdict.STALE;
		if (!shadow.newOwner().equals(reporter) || reported == null
				|| !reported.keySet().equals(shadow.unit().chunks())) {
			CoWorldLog.debug("[handover] shadow report refused attempt={} reporter={}", attemptId, reporter);
			return Verdict.STALE;
		}
		shadows.remove(attemptId);
		int compared = 0;
		for (var member : shadow.unit().chunks()) {
			var expected = shadow.baseline().get(member);
			if (expected == null) continue;
			compared++;
			if (Arrays.equals(expected, reported.get(member))) continue;
			CoWorldLog.warn("[handover] shadow mismatch detected, recovery not live attempt={} member={} boundary={}",
				attemptId, member, shadow.boundary().get(member));
			return Verdict.DETECTED;
		}
		if (compared == 0) {
			// Nothing was hashed on both sides, so this report says nothing about the destination. Not a match.
			CoWorldLog.debug("[handover] shadow compared nothing attempt={}", attemptId);
			return Verdict.UNCOMPARED;
		}
		CoWorldLog.debug("[handover] shadow matched attempt={} compared={}", attemptId, compared);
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
}
