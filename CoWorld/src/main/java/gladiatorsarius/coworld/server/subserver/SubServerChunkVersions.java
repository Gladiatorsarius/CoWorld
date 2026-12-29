package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import net.minecraft.world.level.ChunkPos;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The version every chunk this child owns is at, and the completed tick it reached.
 *
 * <p>A chunk enters this map at the boundary an install anchored it to, moves with the cycles this child produces
 * ({@code SubServerCycleDriver.noteProduced} records the boundary a produced frontier reached) and leaves it when the
 * child stops owning it. docs/delta-sync.md fixes the version rule; this class only records the result the caller
 * states, because the production rule is the produced frontier, not a per-tick advance the child guesses.
 *
 * <p>Keyed by dimension and position, like the real server's {@code ServerChunkVersions}: a child holds chunks in several
 * dimensions at once, and the same position in two of them is two chunks with unrelated versions. A map keyed by
 * position alone makes the overworld's version refuse the nether's - a chunk whose own version can never overtake the
 * other dimension's is stale forever, so it never installs.
 *
 * <p>Fail closed: an anchor older than what the chunk already has in the same generation is refused rather than
 * recorded, and a boundary from another generation replaces the old one instead of being compared with it, because
 * numbers from two ownerships are not comparable.
 *
 * <p>Written on the server thread, like the ownership it mirrors, and read from both: the link reader asks
 * {@link #boundary} from the intake's accept path to decide whether a snapshot is a repeat, while production records a
 * boundary for every produced chunk on every tick. The map is a {@link ConcurrentHashMap} for that reason - the reads
 * and the per-tick writes are concurrent, and a plain map would let a reader see a torn table.
 */
public final class SubServerChunkVersions {
	/**
	 * One chunk's boundary: the completed tick it reached, the version that tick produced, and the ownership generation
	 * the install that anchored it ran under.
	 *
	 * <p>The generation is part of the boundary because the numbers are only comparable within it: a chunk that is
	 * handed back and handed out again starts a new ownership, and a version from the previous one says nothing about
	 * the new one - it can be lower without being older.
	 */
	public record Boundary(long completedTick, long version, long generation) {
		public Boundary {
			if (completedTick < 0 || version < 0 || generation < 0) {
				throw new IllegalArgumentException("negative chunk boundary");
			}
		}
	}

	private final Map<Chunk, Boundary> boundaries = new ConcurrentHashMap<>();

	/**
	 * Records the boundary an install anchored this chunk to. Within one generation a chunk already at a boundary keeps
	 * the newer one: an install that moved it forward wins, and an install that would move it back is refused. A
	 * boundary from another generation is not comparable, so it is replaced rather than compared.
	 *
	 * @return false when the anchor is older than what this chunk already has in the same generation
	 */
	/**
	 * Records the boundary a produced chunk reached, keyed by the chunk identity the frontier already carries: the
	 * production path calls this once per produced chunk per tick, and the frontier's own {@link Chunk} is that key, so
	 * nothing is allocated to look it up.
	 */
	public boolean anchor(Chunk chunk, long completedTick, long version, long generation) {
		Objects.requireNonNull(chunk, "chunk");
		var incoming = new Boundary(completedTick, version, generation);
		var current = boundaries.get(chunk);
		if (current != null && current.generation() == incoming.generation()
			&& (incoming.completedTick() < current.completedTick() || incoming.version() < current.version())) {
			return false;
		}
		boundaries.put(chunk, incoming);
		return true;
	}

	private static Chunk chunk(String dimension, ChunkPos position) {
		return new Chunk(dimension, position.x(), position.z());
	}

	public boolean anchor(String dimension, ChunkPos position, long completedTick, long version, long generation) {
		Objects.requireNonNull(position, "position");
		return anchor(chunk(dimension, position), completedTick, version, generation);
	}

	/** The boundary this chunk is at, or empty when the child owns nothing there. */
	public Optional<Boundary> boundary(String dimension, ChunkPos position) {
		return Optional.ofNullable(position == null ? null : boundaries.get(chunk(dimension, position)));
	}

	/** Drops a chunk this child no longer owns, so a later anchor starts clean rather than reviving the old version. */
	public boolean drop(String dimension, ChunkPos position) {
		return position != null && boundaries.remove(chunk(dimension, position)) != null;
	}
}
