package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;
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
	private final WriteQueue writes;
	private final Executor callbackExecutor;
	private final AtomicBoolean terminal = new AtomicBoolean();
	private boolean resultSent;
	private enum Publication { ACTIVE, RETIRED, COMMITTING }
	private final AtomicReference<Publication> publication = new AtomicReference<>(Publication.ACTIVE);
	private final AtomicBoolean closed = new AtomicBoolean();
	private ClientSyncReceiver receiver;
	private volatile SyncManifest offered;

	public SyncAttempt(long generation, UUID sessionId, Path cacheRoot,
					   java.util.function.Supplier<SyncAllowance> allowance,
					   Guard guard, Transport transport, WriteQueue writes,
					   Executor callbackExecutor) {
		this(generation, sessionId, cacheRoot, allowance, guard, transport, NO_CACHE_STATUS,
			writes, callbackExecutor);
	}

	public SyncAttempt(long generation, UUID sessionId, Path cacheRoot,
					   java.util.function.Supplier<SyncAllowance> allowance,
					   Guard guard, Transport transport, Consumer<SyncCacheStatus> cacheStatus,
					   WriteQueue writes, Executor callbackExecutor) {
		this.generation = generation;
		this.sessionId = sessionId;
		this.cacheRoot = cacheRoot;
		this.allowance = allowance;
		this.guard = guard;
		this.transport = transport;
		this.cacheStatus = cacheStatus;
		this.writes = writes;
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
			writes.control(() -> complete(SyncAdmissionResult.reject(sessionId, manifest.revisionId(),
				SyncPackets.REJECT_PROTOCOL_VIOLATION)));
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

	/** Retires before publication if it has not been claimed; the worker owns all cleanup. */
	public void close() {
		if (retire()) {
			writes.control(this::discard);
		}
	}

	private boolean retire() {
		publication.compareAndSet(Publication.ACTIVE, Publication.RETIRED);
		return closed.compareAndSet(false, true);
	}

	private void submit(Runnable task) {
		if (!writes.submit(task) && retire()) {
			// A publish that already claimed the commit point runs before this queued refusal.
			writes.control(() -> complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(),
				SyncPackets.REJECT_WRITE_FAILURE)));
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
			CachePublisher publisher = new CachePublisher(cacheRoot);
			boolean cached = publisher.verifyPublished(manifest.revisionId(), manifest.manifest(), manifest.runtimeArtifact());
			if (closed.get()) {
				return;
			}
			if (cached) {
				terminal.set(true);
			} else {
				// The one client writer serializes cleanup and staging in this game directory.
				publisher.discard(manifest.revisionId());
				receiver = new ClientSyncReceiver(publisher, allowance.get());
				if (closed.get()) {
					return;
				}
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
			if (active.finishIf(() -> publication.compareAndSet(Publication.ACTIVE, Publication.COMMITTING)) != null) {
				complete(SyncAdmissionResult.accept(sessionId, offeredRevisionId()));
			}
		} catch (SyncFailure failure) {
			complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(), failure.reason()));
		} catch (IOException exception) {
			complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(),
				SyncPackets.REJECT_WRITE_FAILURE));
		}
	}

	private void complete(SyncAdmissionResult result) {
		if (resultSent) {
			return;
		}
		resultSent = true;
		terminal.set(true);
		retire();
		discard();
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

	/** One FIFO worker shared across connections. Only pending payload jobs use the bounded quota. */
	public static final class WriteQueue {
		private final Executor worker;
		private final Semaphore pending;

		/** The serial executor is kept accepting for the life of the bridge. */
		public WriteQueue(Executor worker, int maxPending) {
			if (maxPending < 1) {
				throw new IllegalArgumentException("maximum pending writes must be positive");
			}
			this.worker = worker;
			this.pending = new Semaphore(maxPending);
		}

		boolean submit(Runnable task) {
			if (!pending.tryAcquire()) {
				return false;
			}
			worker.execute(() -> {
				pending.release();
				task.run();
			});
			return true;
		}

		private void control(Runnable task) {
			worker.execute(task);
		}
	}

}
