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
 * <p>Fail closed: an advance for a chunk that was never anchored is refused rather than invented, a tick that does not
 * move forward is refused rather than counted twice, and the version never regresses. The caller decides whether a
 * chunk changed; this class only records the result.
 *
 * <p>Server thread only, like the ownership it mirrors.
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

	private final Map<ChunkPos, Boundary> boundaries = new HashMap<>();

	/**
	 * Records the boundary an install anchored this chunk to. Within one generation a chunk already at a boundary keeps
	 * the newer one: an install that moved it forward wins, and an install that would move it back is refused. A
	 * boundary from another generation is not comparable, so it is replaced rather than compared.
	 *
	 * @return false when the anchor is older than what this chunk already has in the same generation
	 */
	public boolean anchor(ChunkPos position, long completedTick, long version, long generation) {
		Objects.requireNonNull(position, "position");
		var incoming = new Boundary(completedTick, version, generation);
		var current = boundaries.get(position);
		if (current != null && current.generation() == incoming.generation()
			&& (incoming.completedTick() < current.completedTick() || incoming.version() < current.version())) {
			return false;
		}
		boundaries.put(position, incoming);
		return true;
	}

	/**
	 * Records one completed tick that changed this chunk: the version advances by exactly one and the boundary moves to
	 * that tick.
	 *
	 * @return false when the chunk was never anchored, or the tick does not move forward
	 */
	public boolean advance(ChunkPos position, long completedTick) {
		if (position == null) return false;
		var current = boundaries.get(position);
		if (current == null || completedTick <= current.completedTick()) return false;
		boundaries.put(position, new Boundary(completedTick, current.version() + 1, current.generation()));
		return true;
	}

	/**
	 * Records one completed tick that changed nothing in this chunk: the completed tick moves forward and the version
	 * stays where it is, which is the rule for a checked-unchanged tick.
	 */
	public boolean unchanged(ChunkPos position, long completedTick) {
		if (position == null) return false;
		var current = boundaries.get(position);
		if (current == null || completedTick <= current.completedTick()) return false;
		boundaries.put(position, new Boundary(completedTick, current.version(), current.generation()));
		return true;
	}

	/** The boundary this chunk is at, or empty when the child owns nothing there. */
	public Optional<Boundary> boundary(ChunkPos position) {
		return Optional.ofNullable(position == null ? null : boundaries.get(position));
	}

	/** The catch-up boundary of a chunk, in the form the sync lane uses. */
	public Optional<ChunkCatchUp.Boundary> catchUpBoundary(ChunkPos position) {
		return boundary(position).map(boundary -> new ChunkCatchUp.Boundary(boundary.completedTick(),
			boundary.version()));
	}

	/** Drops a chunk this child no longer owns, so a later anchor starts clean rather than reviving the old version. */
	public boolean drop(ChunkPos position) {
		return position != null && boundaries.remove(position) != null;
	}

	/** Every chunk this child holds a boundary for. */
	public Set<ChunkPos> chunks() {
		return Set.copyOf(boundaries.keySet());
	}
}
