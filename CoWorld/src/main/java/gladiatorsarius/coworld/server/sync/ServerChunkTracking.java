package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Tracks the chunks whose snapshot or transfer is in flight, so their versions advance while they travel.
 *
 * <p>docs/sync.md requires capturing a snapshot at an identified tick and tracking every later change while it is in
 * transit. The first attempt tracked a chunk by capturing it every tick and comparing the capture, which measured at
 * roughly 36 ms per tracked chunk per tick - about 70% of a tick - and cannot be paid on a production path. Detection is
 * therefore driven by {@link ServerChunkMarks}: a caller marks the family it saw change, and a tick consumes the marks
 * and moves the version. A quiet tracked chunk costs a map lookup, and the full capture happens only when a snapshot is
 * actually sent.
 *
 * <p>Cost is bounded by design: only chunks a caller tracked are ever looked at, a chunk is released when its transfer
 * completes or aborts and when it unloads, a session's chunks are released when the session ends, the tracked set has a
 * hard limit and refuses to grow rather than tracking without bound, and a tracker with nothing tracked does nothing at
 * all - so a server nobody is offloading from pays nothing.
 *
 * <p>What this cannot see is what nothing marks: a change no caller marks keeps the version, and a snapshot taken from
 * such a chunk would describe state its version does not distinguish. The marks are the coverage.
 *
 * <p>Server thread only.
 */
public final class ServerChunkTracking {
	/** What one tracked tick did to a chunk. */
	public enum Outcome {
		/** The chunk was marked as changed: its version advanced by one for this tick. */
		CHANGED,
		/** Nothing marked the chunk as changed: the tick moved and the version stayed. */
		UNCHANGED,
		/** The chunk is not tracked, so nothing was recorded. */
		UNTRACKED
	}

	private final ServerChunkVersions versions;
	private final ServerChunkMarks marks;
	private final int limit;
	private final Map<ChunkHashComparer.ChunkKey, UUID> sessions = new HashMap<>();

	public ServerChunkTracking(ServerChunkVersions versions, ServerChunkMarks marks, int limit) {
		this.versions = Objects.requireNonNull(versions, "versions");
		this.marks = Objects.requireNonNull(marks, "marks");
		if (limit <= 0) throw new IllegalArgumentException("invalid tracking limit");
		this.limit = limit;
	}

	/** Whether a snapshot of this chunk is in flight, which is what owns its anchor. */
	public boolean tracks(ChunkHashComparer.ChunkKey chunk) {
		return sessions.containsKey(Objects.requireNonNull(chunk, "chunk"));
	}

	/**
	 * Start tracking this chunk for a session, at the boundary its state is taken from. No capture happens here: the
	 * caller has just sent a snapshot, and the marks start clean.
	 *
	 * @return false when the set is full or the chunk is already tracked
	 */
	public boolean track(ChunkHashComparer.ChunkKey chunk, UUID session, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(session, "session");
		if (sessions.containsKey(chunk)) return false;
		if (sessions.size() >= limit) return false;
		versions.anchor(chunk, completedTick, 0L);
		marks.watch(chunk);
		sessions.put(chunk, session);
		return true;
	}

	/** Consume this chunk's marks and move its boundary. Nothing is captured. */
	public Outcome tick(ChunkHashComparer.ChunkKey chunk, long completedTick) {
		Objects.requireNonNull(chunk, "chunk");
		if (!sessions.containsKey(chunk)) return Outcome.UNTRACKED;
		if (!marks.takeChanged(chunk)) {
			return versions.unchanged(chunk, completedTick) ? Outcome.UNCHANGED : Outcome.UNTRACKED;
		}
		return versions.advance(chunk, completedTick) ? Outcome.CHANGED : Outcome.UNTRACKED;
	}

	/**
	 * Consume every tracked chunk's marks for this completed tick. This is the tick loop itself, so a per-tick caller
	 * does not have to copy the tracked set to walk it; a chunk this is not tracking costs nothing either way.
	 *
	 * <p>The set's own entries are walked rather than its keys looked up again: every chunk in the loop is tracked by
	 * construction, so the tracked-set probe {@link #tick} needs is one hash of the chunk's key per tracked chunk per
	 * tick that this loop does not pay.
	 */
	public void tickAll(long completedTick) {
		for (var entry : sessions.entrySet()) tickTracked(entry.getKey(), completedTick);
	}

	/** One tracked chunk's tick, without the probe that asks whether it is tracked at all. */
	private void tickTracked(ChunkHashComparer.ChunkKey chunk, long completedTick) {
		if (marks.takeChanged(chunk)) {
			versions.advance(chunk, completedTick);
			return;
		}
		versions.unchanged(chunk, completedTick);
	}

	/** Every tracked chunk, for a caller that needs to look at the set itself. */
	public java.util.Set<ChunkHashComparer.ChunkKey> tracked() {
		return java.util.Set.copyOf(sessions.keySet());
	}

	/**
	 * Stop tracking one chunk: its transfer completed, aborted, or the chunk unloaded.
	 *
	 * <p>The version goes with it. A chunk that unloads and comes back cannot be trusted to have changed nothing while
	 * it was gone - its saved scheduled ticks come back without a mark - so a stale version must not survive to be read
	 * as a boundary. Tracking it again anchors a fresh version from the state that is sent then.
	 */
	public boolean release(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		marks.unwatch(chunk);
		boolean tracked = sessions.remove(chunk) != null;
		versions.drop(chunk);
		return tracked;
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
			marks.unwatch(entry.getKey());
			versions.drop(entry.getKey());
			dropped++;
		}
		return dropped;
	}

	/** How many chunks are tracked. */
	public int trackedCount() {
		return sessions.size();
	}
}
