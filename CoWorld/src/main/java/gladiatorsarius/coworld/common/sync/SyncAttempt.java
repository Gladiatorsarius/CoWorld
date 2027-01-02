package gladiatorsarius.coworld.common.sync;

import gladiatorsarius.coworld.common.log.CoWorldLog;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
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

	/** Verified file-admission data only. This does not pin files or authorize startup or ownership. */
	public static final class VerifiedRevision {
		private final long generation;
		private final SyncManifest manifest;
		private final Path directory;

		private VerifiedRevision(long generation, SyncManifest manifest, Path directory) {
			this.generation = generation;
			this.manifest = manifest;
			this.directory = directory;
		}

		public long generation() { return generation; }
		public SyncManifest manifest() { return manifest; }
		public Path directory() { return directory; }
	}

	/** A prepared cache pin, not immutable files, permission to start, or ownership. */
	final class PreparedRevision implements AutoCloseable {
		private final VerifiedRevision receipt;
		private final CachePins.Pin pin;
		private final BooleanSupplier retained;

		private PreparedRevision(VerifiedRevision receipt, CachePins.Pin pin, BooleanSupplier retained) {
			this.receipt = receipt;
			this.pin = pin;
			this.retained = retained;
		}

		/**
		 * A point-in-time check of the open pin, receipt and caller's retention probe, not the
		 * play listener. The holder must check again at use, even after a successful claim.
		 */
		Optional<VerifiedRevision> currentRevision() {
			return pin.isOpen() && isCurrentReceipt(receipt, retained) ? Optional.of(receipt) : Optional.empty();
		}

		@Override
		public void close() {
			pin.close();
		}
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
	private volatile VerifiedRevision verified;
	private volatile boolean detached;
	private final Set<PreparedRevision> pendingPreparations = new HashSet<>();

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

	/** This attempt's file-admission receipt while its supplied generation guard accepts it. */
	public Optional<VerifiedRevision> verifiedRevision() {
		return detached || !guard.stillCurrent(generation) ? Optional.empty() : Optional.ofNullable(verified);
	}

	/**
	 * Attempt-scoped preparation. Retirement before claim cancels the handoff. A claim transfers
	 * retention only and does not verify play-listener identity. Retirement after claim can make
	 * currentRevision empty before delivery. The holder closes the handle after normal delivery.
	 * The caller must supply a retention probe that stays false once that session retires.
	 * It may run on the writer and must not use the client or bridge monitor. The caller
	 * must separately check the actual play listener when using the receipt.
	 */
	void prepareRevision(VerifiedRevision expected, CachePins pins, BooleanSupplier retained,
								Consumer<Optional<PreparedRevision>> completion) {
		if (!isCurrentReceipt(expected, retained)
			|| !writes.submit(() -> prepareOnWriteThread(expected, pins, retained, completion))) {
			completion.accept(Optional.empty());
		}
	}

	private boolean isCurrentReceipt(VerifiedRevision expected, BooleanSupplier retained) {
		return expected != null && retained.getAsBoolean() && !detached && verified == expected;
	}

	private void prepareOnWriteThread(VerifiedRevision expected, CachePins pins, BooleanSupplier retained,
									   Consumer<Optional<PreparedRevision>> completion) {
		if (!isCurrentReceipt(expected, retained)) {
			callbackExecutor.execute(() -> completion.accept(Optional.empty()));
			return;
		}
		CachePins.Pin pin = pins.acquire(cacheRoot);
		PreparedRevision prepared = null;
		try {
			CachePublisher publisher = new CachePublisher(cacheRoot);
			SyncManifest manifest = expected.manifest();
			if (publisher.revisionPath(manifest.revisionId()).equals(expected.directory())
				&& publisher.verifyPublished(manifest.revisionId(), manifest.manifest(), manifest.runtimeArtifact())) {
				prepared = new PreparedRevision(expected, pin, retained);
			}
		} catch (IOException | SyncFailure failure) {
			// The receipt is no longer usable for preparation. Never repair or mutate the cache here.
		} finally {
			if (prepared == null) pin.close();
		}
		deliverPrepared(prepared, completion);
	}

	private void deliverPrepared(PreparedRevision prepared, Consumer<Optional<PreparedRevision>> completion) {
		if (prepared != null) {
			synchronized (pendingPreparations) {
				if (detached) prepared.close();
				else pendingPreparations.add(prepared);
			}
		}
		try {
			callbackExecutor.execute(() -> completePreparation(prepared, completion));
		} catch (RuntimeException | Error exception) {
			synchronized (pendingPreparations) {
				if (pendingPreparations.remove(prepared)) prepared.close();
			}
			throw exception;
		}
	}

	private void completePreparation(PreparedRevision prepared, Consumer<Optional<PreparedRevision>> completion) {
		if (prepared != null) {
			boolean delivered = false;
			try {
				// Recheck the retention probe outside the lock that retirement uses.
				if (claimPreparation(prepared) && prepared.currentRevision().isPresent()) {
					completion.accept(Optional.of(prepared));
					delivered = true;
					return;
				}
			} finally {
				if (!delivered) prepared.close();
			}
		}
		completion.accept(Optional.empty());
	}

	private boolean claimPreparation(PreparedRevision prepared) {
		synchronized (pendingPreparations) {
			// Claim and detachment are ordered here. All caller code runs outside this lock.
			return pendingPreparations.remove(prepared) && !detached && verified == prepared.receipt;
		}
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
		Set<PreparedRevision> held;
		synchronized (pendingPreparations) {
			detached = true;
			verified = null;
			held = takePendingPreparations();
		}
		held.forEach(PreparedRevision::close);
		if (retire()) {
			writes.control(this::discard);
		}
	}

	/** Hands the held handles to the retiring thread; the detachment above already ends every use of them. */
	private Set<PreparedRevision> takePendingPreparations() {
		Set<PreparedRevision> held = new HashSet<>(pendingPreparations);
		pendingPreparations.clear();
		return held;
	}

	/** Builds the cache status the caller sees, and writes its one informational line. */
	private SyncCacheStatus reportCacheStatus(SyncManifest manifest, boolean cached) {
		CoWorldLog.info("[sync] cache status sent session={} cached={}", sessionId, cached);
		return new SyncCacheStatus(sessionId, manifest.revisionId(), cached);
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
			if (!cached && cacheStatus == NO_CACHE_STATUS) {
				return;
			}
			VerifiedRevision hit = cached
				? new VerifiedRevision(generation, manifest, publisher.revisionPath(manifest.revisionId())) : null;
			callbackExecutor.execute(() -> {
				if (!closed.get() && guard.stillCurrent(generation)) {
					if (cacheStatus != NO_CACHE_STATUS) {
						cacheStatus.accept(reportCacheStatus(manifest, cached));
					}
					if (hit != null && !detached) verified = hit;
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
			Path published = active.finishIf(() -> publication.compareAndSet(Publication.ACTIVE, Publication.COMMITTING));
			if (published != null) {
				SyncManifest manifest = active.manifest();
				complete(SyncAdmissionResult.accept(sessionId, manifest.revisionId()),
					new VerifiedRevision(generation, manifest, published));
			}
		} catch (SyncFailure failure) {
			complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(), failure.reason()));
		} catch (IOException exception) {
			complete(SyncAdmissionResult.reject(sessionId, offeredRevisionId(),
				SyncPackets.REJECT_WRITE_FAILURE));
		}
	}

	private void complete(SyncAdmissionResult result) {
		complete(result, null);
	}

	private void complete(SyncAdmissionResult result, VerifiedRevision admitted) {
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
				if (admitted != null && !detached) verified = admitted;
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

		public boolean submit(Runnable task) {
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
