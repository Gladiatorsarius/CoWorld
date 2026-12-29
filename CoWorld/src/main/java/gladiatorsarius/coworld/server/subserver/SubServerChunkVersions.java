package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The boundary every chunk this child owns has produced, and the boundary an install anchored it to.
 *
 * <p>Two records per chunk, because a stop reply asks two different questions of them. The produced boundary is the
 * completed tick the chunk has reached and the version that tick carried: an install writes it when it lands, and the
 * cycle driver writes it as it emits, so a snapshot's staleness is measured against production rather than against the
 * install. The install anchor is the boundary the install itself put the chunk at, and only another install moves it:
 * it is what tells a stop reply whether any cycle has reported a completed tick at all, because a produced boundary
 * that still names the anchor is a chunk no cycle has reported for.
 *
 * <p>Keeping the two apart is the point of the second map. One map made every produced cycle overwrite the anchor it
 * was compared with, so a chunk that had produced was read as still sitting at its anchor and its reply was refused
 * for a tick that had in fact completed.
 *
 * <p>A chunk enters both records at the boundary an install anchored it to, and leaves both when the child stops
 * owning it. The per-tick boundary a stop reports is not mirrored here beyond what the driver writes when it emits: a
 * stop asks the driver for the tick the child actually reached rather than this class writing a second copy of it.
 *
 * <p>Fail closed: a boundary older than the one a chunk already holds is refused rather than applied, so neither
 * record regresses and the completed tick never moves back. The caller decides when a chunk is anchored or produced;
 * this class only records the result.
 *
 * <p>The server thread is the only one that touches this: an install anchors a boundary at a tail, a stop reads one at
 * a tail, and a commit that takes a unit away drops its chunks at the next tail through {@code SubServerReleases},
 * because the reader that receives the commit must not touch state a running tail is reading. The maps are concurrent
 * anyway, so a caller that later has a reason to read them from another thread does not corrupt an entry, and every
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
	 * Where the install put each chunk, kept apart from the boundary production moves: a stop reply compares the tick
	 * the driver produced with this one, so a produced boundary that still names it is a tick nothing produced.
	 */
	private final Map<ChunkHashComparer.ChunkKey, Boundary> installedAnchors = new ConcurrentHashMap<>();

	/**
	 * Records the boundary an install anchored this chunk to, in both records: the produced boundary a stale check
	 * measures a snapshot against, and the install anchor a stop reply measures a produced tick against. A chunk already
	 * past a boundary keeps the newer one: an install that moved it forward wins, and an install that would move it back
	 * is refused.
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
		installedAnchors.put(key, incoming);
		return true;
	}

	/**
	 * Records the boundary a cycle produced for this chunk. Only the produced boundary moves: the install anchor stays
	 * where the install put it, which is what a stop reply reads to tell a produced tick from an anchored one.
	 *
	 * <p>A boundary that would move the chunk back is refused, for the same reason an anchor is: the frontier the child
	 * advertises goes backwards with it, and the real server refuses that.
	 *
	 * @return false when the boundary is older than the one this chunk already holds
	 */
	public boolean produced(Identifier dimension, ChunkPos position, long completedTick, long version) {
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

	/** The boundary this chunk has produced, or empty when the child owns nothing there. */
	public Optional<Boundary> boundary(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return Optional.empty();
		return Optional.ofNullable(boundaries.get(new ChunkHashComparer.ChunkKey(dimension, position)));
	}

	/** The boundary an install anchored this chunk to, or empty when the child owns nothing there. */
	public Optional<Boundary> installedAnchor(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return Optional.empty();
		return Optional.ofNullable(installedAnchors.get(new ChunkHashComparer.ChunkKey(dimension, position)));
	}

	/** Drops a chunk this child no longer owns, so a later anchor starts clean rather than reviving the old version. */
	public boolean drop(Identifier dimension, ChunkPos position) {
		if (dimension == null || position == null) return false;
		var key = new ChunkHashComparer.ChunkKey(dimension, position);
		installedAnchors.remove(key);
		return boundaries.remove(key) != null;
	}
}
