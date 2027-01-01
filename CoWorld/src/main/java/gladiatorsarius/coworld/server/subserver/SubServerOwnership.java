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
	 * Chunks of an owned unit the real server has contradicted: it named a generation older than the claim, on two
	 * separate snapshots. The claim on those chunks is gone while the unit itself stays owned, so nothing is unloaded
	 * and a hand-back still knows whose the unit is.
	 */
	private final Map<Chunk, Long> disowned = new ConcurrentHashMap<>();
	/**
	 * The first capture the real server named below the claim, per chunk. Two *distinct* captures taken after the claim
	 * are what drop it: one capture can be queued and drained twice, and a capture taken before the claim can still be
	 * in flight when the commit lands.
	 */
	private final Map<Chunk, Capture> contradicted = new ConcurrentHashMap<>();
	/** One capture's boundary: the completed tick and version a snapshot names. */
	private record Capture(long tick, long version) { }
	/** One chunk of one dimension, as the ownership maps key it. */
	private record Chunk(Identifier dimension, ChunkPos position) {
		private Chunk {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}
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
			// A commit is the real server naming this child the owner again, so any chunk of the unit it contradicted
			// earlier is this child's once more.
			for (var position : unit.chunks()) {
				var key = new Chunk(unit.dimension(), position);
				disowned.remove(key);
				contradicted.remove(key);
			}
			tickets.retain(unit);
			return true;
		}
		if (owned.remove(unit) != null) tickets.release(unit);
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
		for (var position : unit.chunks()) {
			var key = new Chunk(unit.dimension(), position);
			disowned.remove(key);
			contradicted.remove(key);
		}
		tickets.release(unit);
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

	/**
	 * The generation of the owned unit that contains this chunk, or empty when this child owns nothing there. A unit
	 * carries a set of chunks, so the question one chunk asks is which owned unit holds it rather than whether a unit
	 * of exactly that one chunk is owned.
	 */
	public OptionalLong generationOf(Identifier dimension, ChunkPos chunk) {
		if (dimension == null || chunk == null) return OptionalLong.empty();
		if (disowned.containsKey(new Chunk(dimension, chunk))) return OptionalLong.empty();
		for (var entry : owned.entrySet()) {
			if (entry.getKey().dimension().equals(dimension) && entry.getKey().chunks().contains(chunk)) {
				return OptionalLong.of(entry.getValue());
			}
		}
		return OptionalLong.empty();
	}

	/**
	 * The real server named a generation older than this child's claim for one chunk of a unit it owns.
	 *
	 * <p>That is the one thing a claim cannot survive: a child outlives the real server process it took the unit from,
	 * and the server that follows it has never committed the chunk, so it stamps every snapshot of it at generation
	 * zero and the child refuses all of them, forever (run 53193900319: chunk -10,-38, snapshot_generation=0
	 * owned_generation=1, eleven times).
	 *
	 * <p>Two things are needed before the claim goes, because neither a repeat nor a straggler is evidence. A capture
	 * taken at or before the claim's own boundary can still be in flight when the commit lands - a multi-frame state can
	 * finish after it - so only a capture taken after the claim counts. And one capture can be queued and drained twice,
	 * or arrive again after a refusal, so the two have to be different boundaries. A claim stripped by either would
	 * never come back, silently.
	 *
	 * <p>Only the chunk goes. The unit stays owned, so its tickets stay held, the chunk is not unloaded, {@link #owns}
	 * still answers for it - an abandoned install of a committed chunk is still this child's failure to report - and a
	 * hand-back still knows the unit is this child's and carries the chunk's state with it.
	 *
	 * @param namedGeneration the generation the snapshot names
	 * @param captureTick     the completed tick that snapshot was captured at
	 * @param captureVersion  the version that capture carries
	 * @param claimTick       the completed tick this child's own claim installed the chunk at, or {@link Long#MIN_VALUE}
	 * @return true when this call dropped the claim
	 */
	public boolean contradicted(Identifier dimension, ChunkPos chunk, long namedGeneration, long captureTick,
			long captureVersion, long claimTick) {
		if (dimension == null || chunk == null) return false;
		var key = new Chunk(dimension, chunk);
		if (disowned.containsKey(key)) return false;
		var held = generationOf(dimension, chunk);
		if (held.isEmpty() || namedGeneration >= held.getAsLong()) {
			contradicted.remove(key);
			return false;
		}
		if (claimTick == Long.MIN_VALUE || captureTick <= claimTick) return false;
		var capture = new Capture(captureTick, captureVersion);
		var first = contradicted.putIfAbsent(key, capture);
		if (first == null || first.equals(capture)) return false;
		contradicted.remove(key);
		// The generation the real server named is kept with the drop: the chunk is installed at that generation and no
		// other, so a snapshot the server sends for it is authorized while a stale one at any other generation is not.
		disowned.put(key, namedGeneration);
		return true;
	}

	/**
	 * The generation the real server named for a chunk whose claim it contradicted, or empty when it contradicted none.
	 * The chunk is the real server's again, so a snapshot of it is installed at that generation and no other.
	 */
	public OptionalLong disownedAt(Identifier dimension, ChunkPos chunk) {
		if (dimension == null || chunk == null) return OptionalLong.empty();
		Long named = disowned.get(new Chunk(dimension, chunk));
		return named == null ? OptionalLong.empty() : OptionalLong.of(named);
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
		if (dimension == null || chunk == null) return false;
		// A chunk whose claim the real server contradicted is still part of a unit this child owns: the drop is about
		// who may install there, not about whose failure a committed chunk's bad verification is (SubServerAgent.abandon
		// reports it on this answer).
		for (var unit : owned.keySet()) {
			if (unit.dimension().equals(dimension) && unit.chunks().contains(chunk)) return true;
		}
		return false;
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
