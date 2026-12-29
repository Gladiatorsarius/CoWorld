package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.syncorder.BackgroundSyncQueue;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One session's next chunk snapshot: the ordering the docs require, the boundary the snapshot must name, and the packet
 * that carries it.
 *
 * <p>{@code docs/sync.md} fixes the order - ownership chunks, then view chunks, then background chunks, each by the
 * nearest-ring/movement-facing tuple - and {@link BackgroundSyncQueue} already implements it. This class drives that
 * queue for one session at a time and turns the chunk it selects into a {@link SnapshotPackets.Snapshot}: the completed
 * tick and version the real server holds the chunk at, the owner generation the snapshot names, and the canonical
 * bytes.
 *
 * <p>Everything it cannot establish it refuses rather than sends. A chunk whose boundary the caller cannot state, or
 * whose capture produces nothing, is finished without a packet and comes back on the next replan if it is still
 * needed; it is never sent with a guessed tick, version or generation. One snapshot is in flight per session, so a
 * replan cannot reorder or restart a send that is already under way.
 *
 * <p>The capture and the boundary are the caller's: this class does not read a chunk, prove that a capture is the real
 * server's authoritative state, or decide that a session may receive a chunk. The caller sends the packet and owns the
 * failure handling.
 */
public final class ChunkSnapshotSender {
	/** The completed boundary a snapshot names: the tick and version the chunk is at, and its owner generation. */
	public record Boundary(long completedTick, long version, long generation) {
		public Boundary {
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative snapshot boundary");
			}
		}
	}

	/** The real server's own boundary for a chunk, or empty when it cannot state one. */
	public interface Boundaries {
		Optional<Boundary> boundaryOf(ChunkHashComparer.ChunkKey chunk);
	}

	/** The canonical snapshot bytes for a chunk at a boundary, or empty when it cannot capture them. */
	public interface Captures {
		Optional<byte[]> capture(ChunkHashComparer.ChunkKey chunk, Boundary boundary);

		/**
		 * Capture one chunk of a unit that also carries entity groups. The members those groups carry travel in the
		 * group's own payload, so they must not appear in a chunk's entity list as well: a group is one transfer
		 * unit even when its members span chunks, and carrying a member twice would install it twice.
		 */
		default Optional<byte[]> capture(ChunkHashComparer.ChunkKey chunk, Boundary boundary,
				java.util.Set<java.util.UUID> carriedMembers) {
			return capture(chunk, boundary);
		}
	}

	/**
	 * Whether the capture this sender is about to send is already what the session holds.
	 *
	 * <p>docs/rejoin.md lets a matching declared hash confirm a snapshot "without resending its payload". The capture
	 * taken here is that snapshot, so the caller hashes this one capture and answers: true means the session's copy is
	 * current and nothing is sent, false means this same capture goes out. One capture per chunk either way.
	 */
	public interface Hashes {
		/** Every capture is sent: no session declares anything. */
		Hashes NEVER = (session, chunk, canonical) -> false;

		boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical);
	}

	/**
	 * Whether the capture this sender is about to send is already what the session holds.
	 *
	 * <p>docs/rejoin.md lets a matching declared hash confirm a snapshot "without resending its payload". The capture
	 * taken here is that snapshot, so the caller hashes this one capture and answers: true means the session's copy is
	 * current and nothing is sent, false means this same capture goes out. One capture per chunk either way.
	 */
	public interface Hashes {
		/** Every capture is sent: no session declares anything. */
		Hashes NEVER = (session, chunk, canonical) -> false;

		boolean reuse(UUID session, ChunkHashComparer.ChunkKey chunk, byte[] canonical);
	}

	private final Boundaries boundaries;
	private final Captures captures;
	private final ServerCaptureBudget budget;
	private final ServerChunkBoundaries.Ticks ticks;
	private final Hashes hashes;
	private final Map<UUID, BackgroundSyncQueue> queues = new HashMap<>();

	public ChunkSnapshotSender(Boundaries boundaries, Captures captures, ServerCaptureBudget budget,
			ServerChunkBoundaries.Ticks ticks) {
		this(boundaries, captures, budget, ticks, Hashes.NEVER);
	}

	public ChunkSnapshotSender(Boundaries boundaries, Captures captures, ServerCaptureBudget budget,
			ServerChunkBoundaries.Ticks ticks, Hashes hashes) {
		this.boundaries = Objects.requireNonNull(boundaries, "boundaries");
		this.captures = Objects.requireNonNull(captures, "captures");
		this.budget = Objects.requireNonNull(budget, "budget");
		this.ticks = Objects.requireNonNull(ticks, "ticks");
		this.hashes = Objects.requireNonNull(hashes, "hashes");
	}

	/**
	 * Plan this session's pending chunks and produce the next snapshot, if one is ready.
	 *
	 * <p>The caller supplies the same ordering inputs the docs name: the two authoritative player samples, the
	 * session's ownership and view chunks in the current dimension, and the stored background chunks per dimension.
	 */
	public Optional<SnapshotPackets.Snapshot> next(UUID sessionId, BackgroundSyncQueue.PlayerSample previous,
			BackgroundSyncQueue.PlayerSample current, Collection<ChunkPos> ownership, Collection<ChunkPos> view,
			Map<Identifier, ? extends Collection<ChunkPos>> background) {
		Objects.requireNonNull(sessionId, "session");
		Objects.requireNonNull(current, "current sample");
		Objects.requireNonNull(ownership, "ownership chunks");
		Objects.requireNonNull(view, "view chunks");
		Objects.requireNonNull(background, "background chunks");
		BackgroundSyncQueue queue = queues.computeIfAbsent(sessionId, key -> new BackgroundSyncQueue());
		// Plan only when nothing is pending: a replan replaces the pending order, so replanning on every call would
		// send the first chunk again and never reach the rest of the plan.
		Optional<BackgroundSyncQueue.Chunk> next = queue.beginNext();
		if (next.isEmpty()) {
			queue.replan(previous, current, ownership, view, background);
			next = queue.beginNext();
		}
		if (next.isEmpty()) return Optional.empty();
		BackgroundSyncQueue.Chunk chunk = next.get();
		try {
			var key = new ChunkHashComparer.ChunkKey(chunk.dimension(), chunk.position());
			Optional<Boundary> boundary = boundaries.boundaryOf(key);
			if (boundary.isEmpty()) return Optional.empty();
			// One full capture per server tick is the server-wide limit; a session refused here keeps its turn and
			// its snapshot waits for the next tick rather than being dropped from the plan.
			if (!budget.tryTake(ticks.completedTick(), sessionId)) {
				queue.requeueFront(chunk);
				return Optional.empty();
			}
			Optional<byte[]> canonical = captures.capture(key, boundary.get());
			if (canonical.isEmpty()) return Optional.empty();
			// The session's declared hash confirms this capture or not: either way it is the one and only capture
			// taken for this chunk, and a confirmed one is not sent.
			if (hashes.reuse(sessionId, key, canonical.get())) return Optional.empty();
			return Optional.of(new SnapshotPackets.Snapshot(sessionId, key.dimension(), key.position().x(),
				key.position().z(), boundary.get().completedTick(), boundary.get().version(),
				boundary.get().generation(), canonical.get()));
		} finally {
			queue.finish(chunk);
		}
	}

	/** Drop this session's queue and its place in the capture budget; it will receive nothing more. */
	public void retire(UUID sessionId) {
		queues.remove(Objects.requireNonNull(sessionId, "session"));
		budget.release(sessionId);
	}

	/** How many sessions this sender is planning for. */
	public int sessionCount() {
		return queues.size();
	}
}
