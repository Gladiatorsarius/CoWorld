package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.types.TransferUnit;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;

/**
 * What this child owns, as the real server told it.
 *
 * <p>A unit becomes owned only at its commit, with the generation that commit names, and it stops being owned when
 * a stop or an abort takes it away. Nothing here guesses: a commit for an attempt this child was never told to
 * stop for is ignored, because the child then does not know which unit the generation belongs to.
 *
 * <p>The chunks of a stopped unit are not retained: docs/handover.md installs the final state from the state that
 * travels, not from a loaded chunk, and a chunk held loaded without ownership would be a ticket nobody asked for.
 *
 * <p>This child has no session identity of its own, so a commit naming a sub-server is taken as this child's own,
 * which is true because one connection carries exactly one sub-server. A commit naming the real server is the
 * hand-back completing, and it drops the unit.
 *
 * <p>Server thread only, like the agent that feeds it.
 */
public final class SubServerOwnership {
	/** Loads and unloads the tickets a committed unit needs to keep simulating. */
	public interface Tickets {
		void retain(TransferUnit unit);

		void release(TransferUnit unit);
	}

	private final Tickets tickets;
	private final Map<Long, TransferUnit> pending = new HashMap<>();
	private final Map<TransferUnit, Long> owned = new HashMap<>();

	public SubServerOwnership(Tickets tickets) {
		this.tickets = Objects.requireNonNull(tickets, "tickets");
	}

	/**
	 * The real server asked this child to stop this unit for an attempt. The unit is remembered for its commit and
	 * nothing is loaded or owned yet.
	 *
	 * @return false when the same attempt id already named another unit
	 */
	public boolean stopped(long attemptId, TransferUnit unit) {
		if (attemptId <= 0 || unit == null) return false;
		TransferUnit known = pending.get(attemptId);
		if (known != null && !known.equals(unit)) return false;
		pending.put(attemptId, unit);
		return true;
	}

	/**
	 * The real server committed this attempt. A sub-server commit makes the unit this child's at that generation and
	 * retains its chunks; a commit naming the real server means the hand-back completed and the unit is dropped.
	 *
	 * @return false when this attempt was never stopped for this child, or the generation is unusable
	 */
	public boolean committed(long attemptId, OwnerRef owner, long generation) {
		if (owner == null || generation <= 0) return false;
		TransferUnit unit = pending.remove(attemptId);
		if (unit == null) return false;
		if (owner == OwnerRef.REAL_SERVER || owner.sessionId() == null) {
			if (owned.remove(unit) != null) tickets.release(unit);
			return true;
		}
		owned.put(unit, generation);
		tickets.retain(unit);
		return true;
	}

	/** The attempt ended without a commit. Nothing was loaded, so nothing is released. */
	public boolean aborted(long attemptId) {
		return pending.remove(attemptId) != null;
	}

	/** The generation this child owns this unit at, or empty when it owns nothing here. */
	public OptionalLong generation(TransferUnit unit) {
		Long generation = owned.get(unit);
		return generation == null ? OptionalLong.empty() : OptionalLong.of(generation);
	}

	/** Every unit this child currently owns. */
	public Set<TransferUnit> units() {
		return Set.copyOf(owned.keySet());
	}

	/** The attempts this child was told to stop for and has not committed or aborted yet. */
	public Set<Long> pendingAttempts() {
		return Set.copyOf(pending.keySet());
	}
}
