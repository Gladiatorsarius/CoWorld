package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The parts of a snapshot waiting to be sent to one session, one part per tick.
 *
 * <p>A snapshot can be up to 16 MiB, and one packet that size pays the session's limit nothing. Queued as parts, every
 * part pays the bucket before it is sent, the same way a sync file part does, so a large snapshot is paced instead of
 * arriving as one unbudgeted burst. Only one snapshot per session is queued: a newer snapshot replaces an older one
 * that has not finished, because the older one describes a boundary the session has already moved past.
 *
 * <p>A session whose limit cannot pay for one part header and one byte is a configuration refusal, not a wait: its
 * snapshot is refused and the caller decides what that means. Nothing here sends anything or reads a chunk.
 */
public final class SessionSnapshotParts {
	private final Map<UUID, ArrayDeque<SnapshotPackets.SnapshotPart>> queues = new HashMap<>();
	private long nextSnapshotId = 1L;

	/**
	 * Queue one snapshot for this session, replacing any snapshot still queued for it.
	 *
	 * @return false when the session's limit cannot pay for one part, which is a configuration refusal
	 */
	public boolean enqueue(UUID session, SnapshotPackets.Snapshot snapshot, long sessionLimit) {
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(snapshot, "snapshot");
		int partBytes = SnapshotParts.partBytes(sessionLimit);
		if (partBytes < 1) return false;
		long snapshotId = nextSnapshotId++;
		queues.put(session, new ArrayDeque<>(SnapshotParts.split(snapshot, snapshotId, partBytes)));
		return true;
	}

	/** The part to send next for this session, or null when nothing is queued. */
	public SnapshotPackets.SnapshotPart next(UUID session) {
		ArrayDeque<SnapshotPackets.SnapshotPart> queue = queues.get(Objects.requireNonNull(session, "session"));
		return queue == null ? null : queue.peek();
	}

	/** Record that the part {@link #next} returned was sent, which may complete the snapshot. */
	public void sent(UUID session) {
		ArrayDeque<SnapshotPackets.SnapshotPart> queue = queues.get(Objects.requireNonNull(session, "session"));
		if (queue == null) return;
		queue.poll();
		if (queue.isEmpty()) queues.remove(session);
	}

	/** Whether this session has a snapshot part waiting. */
	public boolean pending(UUID session) {
		return next(session) != null;
	}

	/** How many parts are queued for this session. */
	public int queued(UUID session) {
		ArrayDeque<SnapshotPackets.SnapshotPart> queue = queues.get(Objects.requireNonNull(session, "session"));
		return queue == null ? 0 : queue.size();
	}

	/** Drop this session's queue: it ended, or its snapshot is no longer wanted. */
	public boolean drop(UUID session) {
		return queues.remove(Objects.requireNonNull(session, "session")) != null;
	}

	/** How many sessions have a snapshot queued. */
	public int sessionCount() {
		return queues.size();
	}
}
