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

/**
 * The optional shadow verification of docs/handover.md: after a commit, the former owner keeps a non-authoritative
 * shadow of the transfer unit for {@code handover_verification_ticks} logical ticks and compares it with what the new
 * owner really holds, at the boundary the commit installed.
 *
 * <p>Comparison is by canonical digest at a named boundary, never at arrival time: the boundary the commit installed
 * is fixed here, the destination hashes each member at that same tick and version, and a digest of a chunk as it
 * stands when a message happens to arrive would compare a different state. Only digests travel; the complete state
 * moves only when a mismatch selects a recovery.
 *
 * <p>A mismatch does not publish the shadow. It selects the former owner's complete transfer-unit shadow at the
 * compared completed tick and asks {@link Recovery} to run the transfer back, which is an ordinary handover with a
 * fresh generation. If that former owner is gone, nothing here grants authority: the caller falls to disconnect
 * recovery. With {@code handover_verification_ticks} at its default 0 this class holds nothing and asks for nothing,
 * so a server with verification off behaves exactly as before.
 *
 * <p>Server thread only, like the ledger and the coordinator it answers to.
 */
public final class HandoverShadowVerification {
	/** What a shadow compares against: the former owner's canonical digest of one member at one boundary. */
	@FunctionalInterface
	public interface Digests {
		/** The canonical digest of one member at the boundary, or null when this owner cannot produce it. */
		byte[] canonical(Identifier dimension, ChunkPos member, HandoverPackets.Frontier boundary);
	}

	/** Starts the transfer back to the former owner. Returns false when that owner cannot take the unit now. */
	@FunctionalInterface
	public interface Recovery {
		boolean transferBack(TransferUnit unit, OwnershipLedger.Owner from, OwnershipLedger.Owner to, long now);
	}

	/** One live shadow: the committed transfer, its boundary and the tick it stops being verified. */
	public record Shadow(long attemptId, TransferUnit unit, OwnershipLedger.Owner formerOwner,
						OwnershipLedger.Owner newOwner, Map<ChunkPos, HandoverPackets.Frontier> boundary,
						long expiresAt) {
		public Shadow {
			Objects.requireNonNull(unit, "unit");
			Objects.requireNonNull(formerOwner, "former owner");
			Objects.requireNonNull(newOwner, "new owner");
			boundary = Map.copyOf(boundary);
			if (!unit.chunks().equals(boundary.keySet())) {
				throw new IllegalArgumentException("a shadow boundary covers exactly its unit");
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
		/** No shadow is live for that attempt. */
		STALE
	}

	private final int verificationTicks;
	private final Digests digests;
	private final Recovery recovery;
	private final Map<Long, Shadow> shadows = new LinkedHashMap<>();
	private final Map<Long, Boolean> requested = new LinkedHashMap<>();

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
	 * Start a shadow for one committed transfer. Does nothing when verification is off, so a transfer costs the same
	 * as before.
	 *
	 * @return the shadow that was kept, or empty when nothing is verified
	 */
	public java.util.Optional<Shadow> committed(OwnershipLedger.Commit commit, long now) {
		if (!enabled() || commit == null) return java.util.Optional.empty();
		var installed = commit.installed();
		var boundary = new LinkedHashMap<ChunkPos, HandoverPackets.Frontier>();
		installed.boundary().chunks().forEach((member, frontier) ->
			boundary.put(member, new HandoverPackets.Frontier(frontier.completedTick(), frontier.version())));
		var shadow = new Shadow(commit.offer().id(), commit.offer().unit(), commit.offer().source(),
			commit.ownership().owner(), boundary, now + verificationTicks);
		shadows.put(shadow.attemptId(), shadow);
		CoWorldLog.debug("[handover] shadow started attempt={} members={} until={}",
			shadow.attemptId(), shadow.unit().chunks().size(), shadow.expiresAt());
		return java.util.Optional.of(shadow);
	}

	/** The shadows whose hash request still has to be sent, once each. */
	public List<Shadow> awaitingRequest() {
		var waiting = new ArrayList<Shadow>();
		for (var shadow : shadows.values()) {
			if (!requested.containsKey(shadow.attemptId())) waiting.add(shadow);
		}
		return List.copyOf(waiting);
	}

	/** Record that the boundary-named hash request for this shadow has been sent. */
	public boolean requested(long attemptId) {
		var shadow = shadows.get(attemptId);
		if (shadow == null) return false;
		requested.put(attemptId, Boolean.TRUE);
		return true;
	}

	/**
	 * Compare one report against the shadow. A report that does not answer for every member is refused as stale rather
	 * than treated as a partial match: an unanswered member is not an agreeing one.
	 */
	public Verdict report(long attemptId, Map<ChunkPos, byte[]> reported, long now) {
		var shadow = shadows.remove(attemptId);
		requested.remove(attemptId);
		if (shadow == null) return Verdict.STALE;
		if (reported == null || !reported.keySet().equals(shadow.unit().chunks())) {
			CoWorldLog.debug("[handover] shadow report incomplete attempt={}", attemptId);
			return Verdict.STALE;
		}
		for (var member : shadow.unit().chunks()) {
			var expected = digests.canonical(shadow.unit().dimension(), member, shadow.boundary().get(member));
			if (expected == null || Arrays.equals(expected, reported.get(member))) continue;
			CoWorldLog.debug("[handover] shadow mismatch attempt={} member={} boundary={}",
				attemptId, member, shadow.boundary().get(member));
			boolean started = recovery.transferBack(shadow.unit(), shadow.newOwner(), shadow.formerOwner(), now);
			return started ? Verdict.MISMATCH : Verdict.UNAVAILABLE;
		}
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
			boolean unanswered = requested.remove(shadow.attemptId()) == null;
			dropped++;
			CoWorldLog.debug("[handover] shadow expired attempt={} unanswered={}", shadow.attemptId(),
				unanswered);
		}
		return dropped;
	}

	/** The live shadows, for the tick that sends their requests and for a test. */
	public List<Shadow> live() {
		return List.copyOf(shadows.values());
	}
}
