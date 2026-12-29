package gladiatorsarius.coworld.client;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncFailure;

/**
 * Writes the received world parts, in the order they arrived, on a worker of its own.
 *
 * <p>A part is written at its offset in the staging directory, so the parts of one revision have to be applied in the
 * order the server sent them: a part applied before an earlier one does not start where that entry ends, and the
 * receiver refuses it. That refusal is not a lost part - it refuses the whole transfer, and the launch that waits on
 * the world with it. So the ordering is this class's job, and it rules out both ways of getting it wrong. A part is
 * never applied on the thread that received it, because a part that arrives while an earlier one is still queued would
 * then overtake it. And a part is never dropped because the queue was full, because the parts behind it belong to the
 * same entries and would be refused against the gap it left.
 *
 * <p>The worker is serial, so the queue is the order. What it holds is bounded by asking instead of dropping:
 * {@link #saturated()} says when enough received data is waiting that the transfer should ask the server for nothing
 * more, and the caller is what stops asking. A worker that stops for good is caught by the launch deadline, which
 * refuses the transfer; the parts still queued for it are then ignored, because it is no longer receiving.
 */
final class WorldPartWriter {
	/** How much received data may wait for the worker before the transfer stops asking the server for more. */
	static final long MAX_PENDING_BYTES = 32L * 1024 * 1024;

	private final Executor worker;
	private final Runnable progress;
	/** The bytes queued and not yet written, so a worker that has stopped is not fed without bound. */
	private final AtomicLong pendingBytes = new AtomicLong();

	/**
	 * @param worker the serial worker the parts are written on
	 * @param progress what a written part tells the launch path, whose deadline runs on progress, not on the clock
	 */
	WorldPartWriter(Executor worker, Runnable progress) {
		this.worker = Objects.requireNonNull(worker, "worker");
		this.progress = Objects.requireNonNull(progress, "progress");
	}

	/** Whether enough received data is waiting that the transfer should ask the server for nothing more yet. */
	boolean saturated() {
		return pendingBytes.get() >= MAX_PENDING_BYTES;
	}

	/** Queue one part, to be written after every part queued before it. */
	void submit(ClientWorldTransfer transfer, SyncPackets.SyncWorldPart part) {
		Objects.requireNonNull(transfer, "transfer");
		Objects.requireNonNull(part, "part");
		pendingBytes.addAndGet(part.length());
		worker.execute(() -> {
			try {
				write(transfer, part);
			} finally {
				pendingBytes.addAndGet(-part.length());
			}
		});
	}

	private void write(ClientWorldTransfer transfer, SyncPackets.SyncWorldPart part) {
		try {
			if (!transfer.onPart(part)) {
				// Not taken: another revision, or a transfer that is no longer receiving because it was refused or
				// already installed. The status is what tells those apart.
				CoWorldLog.debug("[sync] world part ignored entry={} status={}", part.entryIndex(), transfer.status());
				return;
			}
			progress.run();
			if (transfer.complete()) {
				CoWorldLog.debug("[sync] world transfer complete revision={}",
					java.util.HexFormat.of().formatHex(transfer.manifest().revisionId(), 0, 4));
			}
		} catch (IOException | SyncFailure failed) {
			// A transfer that cannot take a part cannot be installed either, so it is refused here, on this worker,
			// rather than posting the discard of its staged bytes to the client thread: the launch reads the status
			// and stops, and a part still queued behind this one finds a transfer that is no longer receiving.
			transfer.refuse(failed.getMessage());
			CoWorldLog.warn("[sync] world transfer refused reason={}", failed.getMessage());
		}
	}
}
