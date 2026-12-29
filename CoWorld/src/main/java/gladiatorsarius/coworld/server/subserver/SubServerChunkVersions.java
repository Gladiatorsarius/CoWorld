package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The version every chunk this child owns is at, and the completed tick it reached.
 *
 * <p>A chunk enters this map at the boundary an install anchored it to, and leaves it when the child stops owning it.
 * The per-tick boundary a stop reports is not mirrored here: the cycle driver already holds the frontier it advertised,
 * and a stop asks the driver when it needs the number rather than this class writing it for every chunk every tick.
 *
 * <p>Fail closed: an anchor older than the boundary a chunk already has is refused rather than applied, so the version
 * never regresses and the completed tick never moves back. The caller decides when a chunk is anchored; this class only
 * records the result.
 *
 * <p>The server thread is the only one that touches this: an install anchors a boundary at a tail, a stop reads one at
 * a tail, and a commit that takes a unit away drops its chunks at the next tail through {@code SubServerReleases},
 * because the reader that receives the commit must not touch state a running tail is reading. The map is concurrent
 * anyway, so a caller that later has a reason to read it from another thread does not corrupt an entry, and every
 * method here works on one key.
 */
public final class SubServerChunkVersions {
	/** One chunk's boundary: the completed tick it reached and the version that tick produced. */
	public record Boundary(long completedTick, long version) {
		public Boundary {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk boundary");
		}
	}

	/**
	 * One chunk's identity is {@link ChunkHashComparer.ChunkKey}, which is what the lane, the stop and the handover all
	 * key a chunk by: a second record with the same two fields would only be a conversion waiting to disagree.
	 */
	private final Map<ChunkHashComparer.ChunkKey, Boundary> boundaries = new ConcurrentHashMap<>();

	/**
	 * Records the boundary an install anchored this chunk to. A chunk already at a boundary keeps the newer one: an
	 * install that moved it forward wins, and an install that would move it back is refused.
	 *
	 * @return false when the anchor is older than what this chunk already has
	 */
	public boolean anchor(Identifier dimension, ChunkPos position, long completedTick, long version) {
		var key = new ChunkHashComparer.ChunkKey(dimension, position);
		var incoming = new Boundary(completedTick, version);
		var current = boundaries.get(key);
		if (current != null && (incoming.completedTick() < current.completedTick()
				|| incoming.version() < current.version())) {
			return false;
		}
		boundaries.put(key, incoming);
		return true;
	}

	/** The boundary this chunk is at, or empty when the child owns nothing there. */
	public Optional<Boundary> boundary(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return Optional.empty();
		return Optional.ofNullable(boundaries.get(new ChunkHashComparer.ChunkKey(dimension, position)));
	}

	/** Drops a chunk this child no longer owns, so a later anchor starts clean rather than reviving the old version. */
	public boolean drop(Identifier dimension, ChunkPos position) {
		return dimension != null && position != null
			&& boundaries.remove(new ChunkHashComparer.ChunkKey(dimension, position)) != null;
	}
}
