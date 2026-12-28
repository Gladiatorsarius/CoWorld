package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The version and completed tick of every chunk the real server is snapshotting, which is the boundary a snapshot names.
 *
 * <p>docs/delta-sync.md fixes the rule: a changed chunk advances one version for its tick's change set, not one version
 * per block, and a tick that changed nothing moves the completed tick and keeps the version. A snapshot names that
 * version, and the deltas that follow it are versions one after another, so a version that is invented or reused makes
 * every later delta land on the wrong base. The child keeps the same bookkeeping for what it owns
 * ({@code SubServerChunkVersions}); this is its real-server counterpart, keyed by dimension as well as position because
 * the real server holds chunks in several dimensions at once.
 *
 * <p>The caller decides whether a chunk changed. Nothing here reads a chunk or guesses at a change.
 *
 * <p>What a caller must be able to see for these numbers to be true: every change a snapshot carries. A block-state
 * change is the easy case. A block entity's data, an entity's state and a scheduled tick can each change without any
 * block state changing, and none of them is visible to the block-state hook alone
 * ({@code LevelChunkSetBlockStateMixin}). Until a caller covers those, its versions are a floor rather than a proof:
 * two different chunk states can share one version, and a delta computed against the second would be applied to the
 * first.
 *
 * <p>Server thread only.
 */
public final class ServerChunkVersions {
	/** One chunk's boundary: the completed tick it reached and the version that tick produced. */
	public record Boundary(long completedTick, long version) {
		public Boundary {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk boundary");
		}
	}

	private final Map<ChunkHashComparer.ChunkKey, Boundary> boundaries = new HashMap<>();

	/**
	 * Records the boundary a chunk enters at: the tick and version its state is being taken from.
	 *
	 * @return false when the anchor is older than what this chunk already has
	 */
	public boolean anchor(ChunkHashComparer.ChunkKey chunk, long completedTick, long version) {
		Objects.requireNonNull(chunk, "chunk");
		var incoming = new Boundary(completedTick, version);
		var current = boundaries.get(chunk);
		if (current != null && (incoming.completedTick() < current.completedTick()
				|| incoming.version() < current.version())) {
			return false;
		}
		boundaries.put(chunk, incoming);
		return true;
	}

	/**
	 * Records one completed tick that changed this chunk: the version advances by exactly one and the boundary moves to
	 * that tick.
	 *
	 * @return false when the chunk was never anchored, or the tick does not move forward
	 */
	public boolean advance(ChunkHashComparer.ChunkKey chunk, long completedTick) {
		if (chunk == null) return false;
		var current = boundaries.get(chunk);
		if (current == null || completedTick <= current.completedTick()) return false;
		boundaries.put(chunk, new Boundary(completedTick, current.version() + 1));
		return true;
	}

	/**
	 * Records one completed tick that changed nothing in this chunk: the completed tick moves forward and the version
	 * stays where it is.
	 */
	public boolean unchanged(ChunkHashComparer.ChunkKey chunk, long completedTick) {
		if (chunk == null) return false;
		var current = boundaries.get(chunk);
		if (current == null || completedTick <= current.completedTick()) return false;
		boundaries.put(chunk, new Boundary(completedTick, current.version()));
		return true;
	}

	/** The boundary this chunk is at, or empty when nothing was anchored for it. */
	public Optional<Boundary> boundary(ChunkHashComparer.ChunkKey chunk) {
		return Optional.ofNullable(chunk == null ? null : boundaries.get(chunk));
	}

	/** Drops a chunk that is no longer being snapshot, so a later anchor starts clean. */
	public boolean drop(ChunkHashComparer.ChunkKey chunk) {
		return chunk != null && boundaries.remove(chunk) != null;
	}

	/** Every chunk this holds a boundary for. */
	public Set<ChunkHashComparer.ChunkKey> chunks() {
		return Set.copyOf(boundaries.keySet());
	}
}
