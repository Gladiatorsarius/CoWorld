package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/**
 * One admission attempt on one connection. The caller's thread only accepts payloads, retires the
 * attempt and sends the single result; every disk operation and every receiver mutation happens on
 * the supplied write executor, so a close can never race a write or an atomic publish.
 *
 * <p>Every result is guarded by the attempt's connection generation, so a late callback from an old
 * connection cannot terminate newer state.
 */
public final class SyncAttempt {
	public interface Transport {
		void send(SyncAdmissionResult result);
	}

	public interface Guard {
		boolean stillCurrent(long generation);
	}

	private final long generation;
	private final UUID sessionId;
	private final Path cacheRoot;
	private final java.util.function.Supplier<SyncAllowance> allowance;
	private final Guard guard;
	private final Transport transport;
	private final Executor writeExecutor;
	private final Executor callbackExecutor;
	private final AtomicBoolean terminal = new AtomicBoolean();
	private final AtomicBoolean resultSent = new AtomicBoolean();
	private volatile ClientSyncReceiver receiver;

	public SyncAttempt(long generation, UUID sessionId, Path cacheRoot,
					   java.util.function.Supplier<SyncAllowance> allowance,
					   Guard guard, Transport transport, Executor writeExecutor,
					   Executor callbackExecutor) {
		this.generation = generation;
		this.sessionId = sessionId;
		this.cacheRoot = cacheRoot;
		this.allowance = allowance;
		this.guard = guard;
		this.transport = transport;
		this.writeExecutor = writeExecutor;
		this.callbackExecutor = callbackExecutor;
	}

	public long generation() {
		return generation;
	}

	public UUID sessionId() {
		return sessionId;
	}

	public boolean isTerminal() {
		return terminal.get();
	}

	/** Accepts the offered revision, or rejects it without touching disk. */
	public void open(SyncManifest manifest) {
		if (terminal.get() || !guard.stillCurrent(generation)) {
			return;
		}
		if (!manifest.sessionId().equals(sessionId)) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(),
				SyncPackets.REJECT_PROTOCOL_VIOLATION));
			return;
		}
		submit(() -> openOnWriteThread(manifest), manifest.revisionId());
	}

	/** Queues one part; a rejected queue ends the attempt instead of writing on the caller's thread. */
	public void part(SyncFilePart part) {
		if (terminal.get() || !guard.stillCurrent(generation)) {
			return;
		}
		submit(() -> partOnWriteThread(part), part.revisionId());
	}

	/** Retires the attempt; cleanup runs after any in-flight write or publish has finished. */
	public void close() {
		if (!terminal.compareAndSet(false, true)) {
			return;
		}
		try {
			writeExecutor.execute(this::discard);
		} catch (RejectedExecutionException exception) {
			discard();
		}
	}

	private void submit(Runnable task, byte[] revisionId) {
		try {
			writeExecutor.execute(task);
		} catch (RejectedExecutionException exception) {
			complete(SyncAdmissionResult.reject(sessionId, revisionId,
				SyncPackets.REJECT_WRITE_FAILURE));
		}
	}

	private void openOnWriteThread(SyncManifest manifest) {
		if (terminal.get()) {
			return;
		}
		try {
			receiver = new ClientSyncReceiver(new CachePublisher(cacheRoot), allowance.get());
			receiver.onManifest(manifest);
		} catch (SyncFailure failure) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(), failure.reason()));
		} catch (IOException exception) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(),
				SyncPackets.REJECT_WRITE_FAILURE));
		}
	}

	private void partOnWriteThread(SyncFilePart part) {
		ClientSyncReceiver active = receiver;
		if (terminal.get() || active == null) {
			return;
		}
		try {
			active.onPart(part);
			if (!active.isComplete()) {
				return;
			}
			active.finish();
			complete(SyncAdmissionResult.accept(sessionId, part.revisionId()));
		} catch (SyncFailure failure) {
			complete(SyncAdmissionResult.reject(sessionId, part.revisionId(), failure.reason()));
		} catch (IOException exception) {
			complete(SyncAdmissionResult.reject(sessionId, part.revisionId(),
				SyncPackets.REJECT_WRITE_FAILURE));
		}
	}

	private void complete(SyncAdmissionResult result) {
		if (!resultSent.compareAndSet(false, true)) {
			return;
		}
		terminal.set(true);
		callbackExecutor.execute(() -> {
			if (guard.stillCurrent(generation)) {
				transport.send(result);
			}
		});
	}

	private void discard() {
		ClientSyncReceiver active = receiver;
		receiver = null;
		if (active == null) {
			return;
		}
		try {
			active.abort();
		} catch (IOException exception) {
			// Cleanup failure leaves staging behind; the next attempt discards it on open.
			terminal.set(true);
		}
	}
}
