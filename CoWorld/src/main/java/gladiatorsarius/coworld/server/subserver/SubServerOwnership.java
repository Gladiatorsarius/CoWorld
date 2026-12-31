package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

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
 * <p>Two threads touch this: the link reader applies the steps the real server sends - a stop, a commit, an abort -
 * and the server thread asks who owns a chunk, both when it builds a lane for a delivery and when a hand-back decides
 * whether a unit is still this child's to resume. The maps are concurrent for that reason, and each method here works
 * on one attempt or one unit, so neither thread can corrupt the other's entry. What is not atomic is a decision spread
 * over two calls - a check of ownership followed by an action on it - and the caller owns that ordering.
 */
public final class SubServerOwnership {
	/** Loads and unloads the tickets a committed unit needs to keep simulating. */
	public interface Tickets {
		void retain(TransferUnit unit);

		void release(TransferUnit unit);
	}

	private final Tickets tickets;
	private final Map<Long, TransferUnit> pending = new ConcurrentHashMap<>();
	private final Map<TransferUnit, Long> owned = new ConcurrentHashMap<>();
	/**
	 * The members of an owned unit this child has dropped: a chunk it could not vouch for is released to the real
	 * server on its own, and the rest of the unit keeps ticking. Written from the server thread when a chunk is
	 * abandoned and read from both threads, so the sets are concurrent.
	 */
	private final Map<TransferUnit, Set<ChunkPos>> released = new ConcurrentHashMap<>();
	/**
	 * Written on the link reader when the client names the session and read from the server thread when a delivery or a
	 * hand-back asks who owns a chunk, so it is volatile rather than a plain field.
	 */
	private volatile UUID session;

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
	 * The session the real server accepted for this connection, sent by the client once the link is up. Without it a
	 * commit cannot be attributed: a sub-to-sub handover sends the same commit to both children, and the source would
	 * otherwise claim the unit it just lost.
	 */
	public boolean session(UUID accepted) {
		if (accepted == null) return false;
		session = accepted;
		return true;
	}

	/** The session the real server accepted for this connection, or empty before the client sends it. */
	public java.util.Optional<UUID> session() {
		return java.util.Optional.ofNullable(session);
	}

	/**
	 * The real server committed this attempt. A commit naming this child's session makes the unit its own at that
	 * generation and retains its chunks; a commit naming anybody else - the real server, or the other sub-server in
	 * a sub-to-sub handover - drops the unit, because the child is then the source and no longer owns it.
	 *
	 * <p>The unit comes from the stop when this child was the source, because a stop is what names it there. A
	 * destination child never receives one - the real server sends the stop to the source - and prepared the unit
	 * under the offer it was made, so the offer's unit is the one the commit turns into ownership.
	 *
	 * @return false when neither the stop nor the offer named a unit, the generation is unusable, or the child
	 *         does not know its own session yet
	 */
	public boolean committed(long attemptId, TransferUnit offered, OwnerRef owner, long generation) {
		if (owner == null || generation <= 0 || session == null) return false;
		TransferUnit unit = pending.remove(attemptId);
		if (unit == null) unit = offered;
		if (unit == null) return false;
		if (session.equals(owner.sessionId())) {
			owned.put(unit, generation);
			// A unit that comes back to this child is whole again: a release it reported before the commit is spent,
			// and the real server has committed the unit over it.
			released.remove(unit);
			tickets.retain(unit);
			return true;
		}
		if (owned.remove(unit) != null) {
			released.remove(unit);
			tickets.release(unit);
		}
		return true;
	}

	/** The real server committed this attempt, and the unit is the one the stop named for this child. */
	public boolean committed(long attemptId, OwnerRef owner, long generation) {
		return committed(attemptId, null, owner, generation);
	}

	/**
	 * The real server selected a recovery for this unit and revoked the generation it was committed at: the unit is
	 * dropped and its chunks released. A generation newer than the revoked one is a commit that landed after the
	 * recovery was decided, and it is not this message's to undo.
	 *
	 * @return true when the unit was this child's and is dropped now
	 */
	public boolean revoked(TransferUnit unit, long generation) {
		if (unit == null) return false;
		Long held = owned.get(unit);
		if (held == null || held > generation) return false;
		owned.remove(unit);
		released.remove(unit);
		tickets.release(unit);
		return true;
	}

	/**
	 * This child dropped one member of a unit it owns: a chunk whose install it could not vouch for is neither its old
	 * state nor the snapshot's, so it cannot be ticked and the real server has to take it back. The chunk stops being
	 * this child's, and every other member of the unit keeps its ownership, its generation and its tickets.
	 *
	 * <p>A release of a chunk this child does not own is refused rather than recorded: nothing was handed over, so
	 * there is nothing to give back, and the caller reports the failure it already had.
	 *
	 * @return true when the chunk was this child's and is released now
	 */
	public boolean release(TransferUnit unit, ChunkPos chunk) {
		if (unit == null || chunk == null) return false;
		Long held = owned.get(unit);
		if (held == null || !unit.chunks().contains(chunk)) return false;
		return released.computeIfAbsent(unit, id -> ConcurrentHashMap.newKeySet()).add(chunk);
	}

	/** The members of a unit this child has released, which are no longer its own. */
	public Set<ChunkPos> releasedOf(TransferUnit unit) {
		var dropped = unit == null ? null : released.get(unit);
		return dropped == null ? Set.of() : Set.copyOf(dropped);
	}

	/**
	 * The unit this child owns this chunk through, or empty when it owns none there. A chunk it has released is in no
	 * unit of its own any more, so a caller asking who to give it back to finds nothing rather than the unit it came
	 * from.
	 */
	public java.util.Optional<TransferUnit> unitOf(Identifier dimension, ChunkPos chunk) {
		if (dimension == null || chunk == null) return java.util.Optional.empty();
		for (var entry : owned.entrySet()) {
			if (!entry.getKey().dimension().equals(dimension) || !entry.getKey().chunks().contains(chunk)) continue;
			var dropped = released.get(entry.getKey());
			if (dropped != null && dropped.contains(chunk)) continue;
			return java.util.Optional.of(entry.getKey());
		}
		return java.util.Optional.empty();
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

	/**
	 * The generation of the owned unit that contains this chunk, or empty when this child owns nothing there. A unit
	 * carries a set of chunks, so the question one chunk asks is which owned unit holds it rather than whether a unit
	 * of exactly that one chunk is owned.
	 */
	public OptionalLong generationOf(Identifier dimension, ChunkPos chunk) {
		if (dimension == null || chunk == null) return OptionalLong.empty();
		for (var entry : owned.entrySet()) {
			if (!entry.getKey().dimension().equals(dimension) || !entry.getKey().chunks().contains(chunk)) continue;
			var dropped = released.get(entry.getKey());
			// A chunk this child released is the real server's again, so it is no longer this child's to authorize a
			// snapshot for or to tick. The rest of the unit still is.
			if (dropped != null && dropped.contains(chunk)) continue;
			return OptionalLong.of(entry.getValue());
		}
		return OptionalLong.empty();
	}

	/**
	 * Whether this child owns this chunk, which is what an abandoned install asks before it decides whose failure it is.
	 *
	 * <p>A chunk of a unit this child owns cannot be vouched for, and the real server has to reclaim that unit. A chunk
	 * an attempt was only preparing was never handed over: there is nothing to reclaim beyond that attempt, so its loss
	 * ends the attempt and not the process - stopping the child there takes every other attempt with it, including a
	 * committed unit that was a tick away from publishing its first cycle.
	 */
	public boolean owns(Identifier dimension, ChunkPos chunk) {
		return generationOf(dimension, chunk).isPresent();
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
