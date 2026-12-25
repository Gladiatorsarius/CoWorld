package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncCacheStatus;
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
	private final Consumer<SyncCacheStatus> cacheStatus;
	private static final Consumer<SyncCacheStatus> NO_CACHE_STATUS = status -> { };
	private final Executor writeExecutor;
	private final Executor callbackExecutor;
	private final AtomicBoolean terminal = new AtomicBoolean();
	private final AtomicBoolean resultSent = new AtomicBoolean();
	private enum Publication { ACTIVE, RETIRED, COMMITTING }
	private final AtomicReference<Publication> publication = new AtomicReference<>(Publication.ACTIVE);
	private final AtomicBoolean closed = new AtomicBoolean();
	private final AtomicBoolean rejected = new AtomicBoolean();
	private final java.util.concurrent.atomic.AtomicInteger inFlight = new java.util.concurrent.atomic.AtomicInteger();
	private volatile ClientSyncReceiver receiver;
	private volatile SyncManifest offered;

	public SyncAttempt(long generation, UUID sessionId, Path cacheRoot,
					   java.util.function.Supplier<SyncAllowance> allowance,
					   Guard guard, Transport transport, Executor writeExecutor,
					   Executor callbackExecutor) {
		this(generation, sessionId, cacheRoot, allowance, guard, transport, NO_CACHE_STATUS,
			writeExecutor, callbackExecutor);
	}

	public SyncAttempt(long generation, UUID sessionId, Path cacheRoot,
					   java.util.function.Supplier<SyncAllowance> allowance,
					   Guard guard, Transport transport, Consumer<SyncCacheStatus> cacheStatus,
					   Executor writeExecutor, Executor callbackExecutor) {
		this.generation = generation;
		this.sessionId = sessionId;
		this.cacheRoot = cacheRoot;
		this.allowance = allowance;
		this.guard = guard;
		this.transport = transport;
		this.cacheStatus = cacheStatus;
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
		if (terminal.get() || closed.get() || !guard.stillCurrent(generation)) {
			return;
		}
		if (!manifest.sessionId().equals(sessionId)) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(),
				SyncPackets.REJECT_PROTOCOL_VIOLATION));
			return;
		}
		offered = manifest;
		submit(() -> openOnWriteThread(manifest));
	}

	/** Queues one part; a rejected queue ends the attempt instead of writing on the caller's thread. */
	public void part(SyncFilePart part) {
		if (terminal.get() || closed.get() || !guard.stillCurrent(generation)) {
			return;
		}
		submit(() -> partOnWriteThread(part));
	}

	/**
	 * Retires the attempt. Cleanup runs on the write thread when the last in-flight write finishes,
	 * or immediately when nothing is in flight, so it can never race a write or a publish.
	 */
	public void close() {
		requestCleanup();
	}

	private void requestCleanup() {
		publication.compareAndSet(Publication.ACTIVE, Publication.RETIRED);
		closed.set(true);
		if (inFlight.get() == 0) {
			discard();
		}
	}

	private void submit(Runnable task) {
		inFlight.incrementAndGet();
		try {
			writeExecutor.execute(() -> {
				try {
					task.run();
				} finally {
					inFlight.decrementAndGet();
					settle();
				}
			});
		} catch (RejectedExecutionException exception) {
			inFlight.decrementAndGet();
			rejected.set(true);
			requestCleanup();
			settle();
		}
	}

	/**
	 * Runs when a write task ends or the queue refuses one. An in-flight publish always wins over a
	 * refused submission, so the result is only decided once nothing is writing.
	 */
	private void settle() {
		if (inFlight.get() != 0) {
			return;
		}
		if (rejected.get() && resultSent.compareAndSet(false, true)) {
			terminal.set(true);
			closed.set(true);
			callbackExecutor.execute(() -> {
				if (guard.stillCurrent(generation)) {
					transport.send(SyncAdmissionResult.reject(sessionId, offeredRevisionId(),
						SyncPackets.REJECT_WRITE_FAILURE));
				}
			});
		}
		if (closed.get()) {
			discard();
		}
	}

	private byte[] offeredRevisionId() {
		SyncManifest current = offered;
		return current == null ? new byte[32] : current.revisionId();
	}

	private void openOnWriteThread(SyncManifest manifest) {
		if (closed.get()) {
			return;
		}
		try {
			receiver = new ClientSyncReceiver(new CachePublisher(cacheRoot), allowance.get());
			boolean cached = receiver.useCachedRevision(manifest);
			if (closed.get()) {
				return;
			}
			if (cached) {
				terminal.set(true);
			} else {
				receiver.onManifest(manifest);
			}
			if (cacheStatus == NO_CACHE_STATUS) {
				return;
			}
			callbackExecutor.execute(() -> {
				if (!closed.get() && guard.stillCurrent(generation)) {
					cacheStatus.accept(new SyncCacheStatus(sessionId, manifest.revisionId(), cached));
				}
			});
		} catch (SyncFailure failure) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(), failure.reason()));
		} catch (IOException exception) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(),
				SyncPackets.REJECT_WRITE_FAILURE));
		} catch (RuntimeException exception) {
			complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(),
				SyncPackets.REJECT_UNSUPPORTED));
		}
	}

	private void partOnWriteThread(SyncFilePart part) {
		ClientSyncReceiver active = receiver;
		if (closed.get() || active == null) {
			return;
		}
		try {
			active.onPart(part);
			if (!active.isComplete()) {
				return;
			}
			if (!publication.compareAndSet(Publication.ACTIVE, Publication.COMMITTING)) {
				return;
			}
			active.finish();
			complete(SyncAdmissionResult.accept(sessionId, offeredRevisionId()));
		} catch (SyncFailure failure) {
			complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(), failure.reason()));
		} catch (IOException exception) {
			complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(),
				SyncPackets.REJECT_WRITE_FAILURE));
		}
	}

	private void complete(SyncAdmissionResult result) {
		if (!resultSent.compareAndSet(false, true)) {
			return;
		}
		terminal.set(true);
		requestCleanup();
		callbackExecutor.execute(() -> {
			if (guard.stillCurrent(generation)) {
				transport.send(result);
			}
		});
	}

	private synchronized void discard() {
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
