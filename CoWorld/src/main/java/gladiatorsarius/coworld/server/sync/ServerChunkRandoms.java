package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The real server's own random partitions, one per chunk it captures a snapshot of.
 *
 * <p>adapter.md fixes the model: a chunk's partition is created once from server-provided seed and position state and
 * then evolves, and a snapshot carries it in the {@code random} root. Nothing on this version exposes a live chunk's
 * random streams - neither {@code ChunkAccess} nor {@code LevelChunk} declares one - so the server owns the partition
 * instead of reading it, and the seed is supplied by the caller rather than invented here.
 *
 * <p>Its lifetime is bounded by what the chunk is: a partition is created when a chunk is first captured, dropped when
 * that chunk unloads, when the session it was captured for ends, and when the chunk's ownership returns to the real
 * server. A chunk that is dropped and captured again gets a fresh partition from a fresh seed, which is what "created
 * once" means per capture rather than per world.
 *
 * <p>One partition set per dimension, because {@link RngCapture.Partitions} is keyed by chunk position alone. Nothing
 * here captures a chunk, sends anything, or decides that a chunk may be captured; and a chunk the real server does not
 * capture is never touched, so unowned chunks behave exactly as they do today.
 *
 * <p>The limit this holds open: a real-server chunk has no per-chunk random state before its first handover, so a seed
 * plus position state is a correct initial state under adapter.md, and a ticked chunk is captured from that state. But
 * this does not route the real server's own {@code Level.random} draws into the partition, so a partition the server
 * holds does not evolve as the real server ticks that chunk. That routing is a later piece, and until it exists the
 * return round trip cannot claim random-state continuity across a handover.
 *
 * <p>Server thread only.
 */
public final class ServerChunkRandoms {
	/** The server-provided seed and position state for one chunk's partition. */
	public interface Seeds {
		RngCapture.PartitionState seedFor(ChunkHashComparer.ChunkKey chunk);
	}

	private final Seeds seeds;
	private final Map<Identifier, RngCapture.Partitions> partitions = new HashMap<>();
	private final Map<ChunkHashComparer.ChunkKey, Identifier> held = new HashMap<>();

	public ServerChunkRandoms(Seeds seeds) {
		this.seeds = Objects.requireNonNull(seeds, "seeds");
	}

	/**
	 * Create this chunk's partition from the server's seed, if it has none.
	 *
	 * @return false when this chunk already holds a partition
	 */
	public boolean adopt(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		if (held.containsKey(chunk)) return false;
		partitions.computeIfAbsent(chunk.dimension(), dimension -> new RngCapture.Partitions())
			.install(chunk.position(), seeds.seedFor(chunk));
		held.put(chunk, chunk.dimension());
		return true;
	}

	/** This dimension's partitions, for a capture that needs to read them. */
	public RngCapture.Partitions partitions(Identifier dimension) {
		return partitions.computeIfAbsent(Objects.requireNonNull(dimension, "dimension"),
			key -> new RngCapture.Partitions());
	}

	/** Whether this chunk currently holds a partition. */
	public boolean holds(ChunkHashComparer.ChunkKey chunk) {
		return held.containsKey(Objects.requireNonNull(chunk, "chunk"));
	}

	/** Drop one chunk's partition: it unloaded, or its ownership returned to the real server. */
	public boolean release(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		if (held.remove(chunk) == null) return false;
		RngCapture.Partitions dimension = partitions.get(chunk.dimension());
		if (dimension != null) dimension.release(chunk.position());
		return true;
	}

	/** Drop every partition of one dimension: the session that captured them has ended. */
	public int releaseAll(Identifier dimension) {
		Objects.requireNonNull(dimension, "dimension");
		int dropped = 0;
		var entries = held.entrySet().iterator();
		while (entries.hasNext()) {
			var entry = entries.next();
			if (!entry.getValue().equals(dimension)) continue;
			entries.remove();
			dropped++;
		}
		partitions.remove(dimension);
		return dropped;
	}

	/** How many chunks currently hold a partition. */
	public int heldCount() {
		return held.size();
	}
}
