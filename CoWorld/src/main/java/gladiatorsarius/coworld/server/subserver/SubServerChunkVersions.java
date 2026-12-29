package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The version every chunk this child owns is at, and the completed tick it reached.
 *
 * <p>A version advances once per completed tick that changed the chunk, not once per block: docs/delta-sync.md fixes that
 * rule, and a heartbeat's frontier is only true if the numbers in it are. A chunk enters this map at the boundary an
 * install anchored it to, and leaves it when the child stops owning it.
 *
 * <p>Keyed by dimension and position, like the real server's {@code ServerChunkVersions}: a child holds chunks in several
 * dimensions at once, and the same position in two of them is two chunks with unrelated versions. A map keyed by
 * position alone makes the overworld's version refuse the nether's - a chunk whose own version can never overtake the
 * other dimension's is stale forever, so it never installs.
 *
 * <p>Fail closed: an advance for a chunk that was never anchored is refused rather than invented, a tick that does not
 * move forward is refused rather than counted twice, and the version never regresses. The caller decides whether a
 * chunk changed; this class only records the result.
 *
 * <p>Server thread only, like the ownership it mirrors.
 */
public final class SubServerChunkVersions {
	/** One chunk of one dimension: the key every boundary here is recorded under. */
	public record Key(String dimension, ChunkPos position) {
		public Key {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}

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

	private final Map<Key, Boundary> boundaries = new HashMap<>();

	/**
	 * Records the boundary an install anchored this chunk to. Within one generation a chunk already at a boundary keeps
	 * the newer one: an install that moved it forward wins, and an install that would move it back is refused. A
	 * boundary from another generation is not comparable, so it is replaced rather than compared.
	 *
	 * @return false when the anchor is older than what this chunk already has in the same generation
	 */
	public boolean anchor(String dimension, ChunkPos position, long completedTick, long version, long generation) {
		var key = new Key(dimension, position);
		var incoming = new Boundary(completedTick, version, generation);
		var current = boundaries.get(key);
		if (current != null && current.generation() == incoming.generation()
			&& (incoming.completedTick() < current.completedTick() || incoming.version() < current.version())) {
			return false;
		}
		boundaries.put(key, incoming);
		return true;
	}

	/**
	 * Records one completed tick that changed this chunk: the version advances by exactly one and the boundary moves to
	 * that tick.
	 *
	 * @return false when the chunk was never anchored, or the tick does not move forward
	 */
	public boolean advance(String dimension, ChunkPos position, long completedTick) {
		if (position == null) return false;
		var key = new Key(dimension, position);
		var current = boundaries.get(key);
		if (current == null || completedTick <= current.completedTick()) return false;
		boundaries.put(key, new Boundary(completedTick, current.version() + 1, current.generation()));
		return true;
	}

	/**
	 * Records one completed tick that changed nothing in this chunk: the completed tick moves forward and the version
	 * stays where it is, which is the rule for a checked-unchanged tick.
	 */
	public boolean unchanged(String dimension, ChunkPos position, long completedTick) {
		if (position == null) return false;
		var key = new Key(dimension, position);
		var current = boundaries.get(key);
		if (current == null || completedTick <= current.completedTick()) return false;
		boundaries.put(key, new Boundary(completedTick, current.version(), current.generation()));
		return true;
	}

	/** The boundary this chunk is at, or empty when the child owns nothing there. */
	public Optional<Boundary> boundary(String dimension, ChunkPos position) {
		return Optional.ofNullable(position == null ? null : boundaries.get(new Key(dimension, position)));
	}

	/** The catch-up boundary of a chunk, in the form the sync lane uses. */
	public Optional<ChunkCatchUp.Boundary> catchUpBoundary(String dimension, ChunkPos position) {
		return boundary(dimension, position).map(boundary -> new ChunkCatchUp.Boundary(boundary.completedTick(),
			boundary.version()));
	}

	/** Drops a chunk this child no longer owns, so a later anchor starts clean rather than reviving the old version. */
	public boolean drop(String dimension, ChunkPos position) {
		return position != null && boundaries.remove(new Key(dimension, position)) != null;
	}

	/** Every chunk this child holds a boundary for. */
	public Set<Key> chunks() {
		return Set.copyOf(boundaries.keySet());
	}
}
