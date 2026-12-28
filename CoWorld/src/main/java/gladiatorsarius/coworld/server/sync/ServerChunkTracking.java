package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Tracks the chunks whose snapshot or transfer is in flight, so their versions advance while they travel.
 *
 * <p>docs/sync.md requires capturing a snapshot at an identified tick and tracking every later change while it is in
 * transit, and docs/delta-sync.md allows a full capture per tracked tick for the proof path. This is that tracking, and
 * it is the only place a chunk's version advances on the real server: the capture is compared with the previous one by
 * content, and a difference advances the version by one for that tick while an identical capture moves the tick and
 * keeps the version. Comparing a digest of the capture rather than the capture itself keeps the tracked state small:
 * one 32-byte digest per chunk instead of a whole canonical root.
 *
 * <p>Cost is bounded by design, because a capture per tracked chunk per tick is real work. Only chunks a caller has
 * tracked are ever captured, a session's tracking is released on completion, abort, unload and session end, and a
 * tracker with nothing tracked returns without reading anything - so a server nobody is offloading from pays nothing.
 * The tracked set has a hard limit and refuses to grow past it rather than tracking without bound.
 *
 * <p>This decides only that a chunk changed. It does not capture for the snapshot itself, send anything, or prove that
 * a version's state is what a receiver will install.
 *
 * <p>Server thread only.
 */
public final class ServerChunkTracking {
	/** What one tracked tick did to a chunk. */
	public enum Outcome {
		/** The chunk changed: its version advanced by one for this tick. */
		CHANGED,
		/** The chunk did not change: the tick moved and the version stayed. */
		UNCHANGED,
		/** The chunk is not tracked, so nothing was captured. */
		UNTRACKED,
		/** The chunk could not be captured, so its version did not move and the caller must not claim a boundary. */
		UNCAPTURED
	}

	/** One canonical capture of a chunk at a completed tick, or empty when it cannot be taken. */
	public interface Captures {
		Optional<byte[]> capture(ChunkHashComparer.ChunkKey chunk, long completedTick);
	}

	private final ServerChunkVersions versions;
	private final Captures captures;
	private final int limit;
	private final Map<ChunkHashComparer.ChunkKey, byte[]> digests = new HashMap<>();
	private final Map<ChunkHashComparer.ChunkKey, UUID> sessions = new HashMap<>();

	public ServerChunkTracking(ServerChunkVersions versions, Captures captures, int limit) {
		this.versions = Objects.requireNonNull(versions, "versions");
		this.captures = Objects.requireNonNull(captures, "captures");
		if (limit <= 0) throw new IllegalArgumentException("invalid tracking limit");
		this.limit = limit;
	}

	/**
	 * Start tracking this chunk for a session, at the boundary its state is taken from.
	 *
	 * @return false when the set is full, the chunk is already tracked, or the chunk cannot be captured
	 */
	public boolean track(ChunkHashComparer.ChunkKey chunk, UUID session, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(session, "session");
		if (digests.containsKey(chunk)) return false;
		if (digests.size() >= limit) return false;
		Optional<byte[]> captured = captures.capture(chunk, completedTick);
		if (captured.isEmpty()) return false;
		byte[] digest = digest(captured.get());
		versions.anchor(chunk, completedTick, 0L);
		digests.put(chunk, digest);
		sessions.put(chunk, session);
		return true;
	}

	/** Compare this chunk's state with the last tracked one and move its boundary. */
	public Outcome tick(ChunkHashComparer.ChunkKey chunk, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		byte[] known = digests.get(chunk);
		if (known == null) return Outcome.UNTRACKED;
		Optional<byte[]> captured = captures.capture(chunk, completedTick);
		if (captured.isEmpty()) return Outcome.UNCAPTURED;
		byte[] digest = digest(captured.get());
		if (java.util.Arrays.equals(known, digest)) {
			return versions.unchanged(chunk, completedTick) ? Outcome.UNCHANGED : Outcome.UNCAPTURED;
		}
		if (!versions.advance(chunk, completedTick)) return Outcome.UNCAPTURED;
		digests.put(chunk, digest);
		return Outcome.CHANGED;
	}

	/** Every tracked chunk, for the caller's tick loop. */
	public java.util.Set<ChunkHashComparer.ChunkKey> tracked() {
		return java.util.Set.copyOf(digests.keySet());
	}

	/** Stop tracking one chunk: its transfer completed, aborted, or the chunk unloaded. */
	public boolean release(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		sessions.remove(chunk);
		return digests.remove(chunk) != null;
	}

	/** Stop tracking everything one session held: it ended. */
	public int releaseSession(UUID session) {
		Objects.requireNonNull(session, "session");
		int dropped = 0;
		var entries = sessions.entrySet().iterator();
		while (entries.hasNext()) {
			var entry = entries.next();
			if (!entry.getValue().equals(session)) continue;
			entries.remove();
			digests.remove(entry.getKey());
			dropped++;
		}
		return dropped;
	}

	/** How many chunks are tracked. */
	public int trackedCount() {
		return digests.size();
	}

	private static byte[] digest(byte[] canonical) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(canonical);
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException("SHA-256 is unavailable", impossible);
		}
	}
}
