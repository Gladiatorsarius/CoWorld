package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
import gladiatorsarius.coworld.common.sync.TokenBucket;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The parts of a snapshot waiting to be sent to one session: one queue per session, drained at the rate the
 * session's bucket pays for.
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

	/** Where a drained part goes. The caller owns the connection and the failure handling. */
	public interface Sends {
		void send(SnapshotPackets.SnapshotPart part);
	}

	/**
	 * Sends every part this session's bucket pays for, in order, and returns how many went out.
	 *
	 * <p>The bucket is what paces a snapshot: a part costs the bucket {@code header + length} before it is sent, so a
	 * session with a 10 MB/s limit pays for about 500 KB of parts per tick and a session with no limit pays for the
	 * whole snapshot at once. Stopping after one part per tick instead made the tick the pacing, which capped every
	 * snapshot at 32 KiB per tick - 640 KB/s regardless of the limit the session was granted, and 13 seconds for the
	 * 8 MB a full chunk's snapshot takes. One call hands over at most {@link #BYTES_PER_DRAIN} bytes, so a session
 * with no limit is still bounded per tick, and the first part the bucket cannot pay for ends the drain and
 * stays queued.
	 */
	public int drain(UUID session, TokenBucket bucket, Sends sends) {
		Objects.requireNonNull(bucket, "bucket");
		Objects.requireNonNull(sends, "sends");
		int sent = 0;
		int budget = BYTES_PER_DRAIN;
		for (SnapshotPackets.SnapshotPart part = next(session); part != null; part = next(session)) {
			int cost = SnapshotParts.headerBytes() + part.partLength();
			if (cost > budget) {
				return sent;
			}
			if (!bucket.tryTake(cost)) {
				return sent;
			}
			sent(session);
			sends.send(part);
			sent++;
			budget -= cost;
		}
		return sent;
	}

	/**
	 * The most one drain hands to the connection, however much the session's bucket could pay for.
	 *
	 * <p>A session with no limit starts with a full bucket, so without this bound a single drain could push a whole
	 * snapshot - up to 16 MiB - on the server thread in one tick. The tick budget comes first, and what is left waits
	 * for the next tick.
	 */
	public static final int BYTES_PER_DRAIN = 256 * 1024;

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
