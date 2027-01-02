package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncCacheStatus;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncAttemptTest {
	@TempDir
	Path temp;

	private final ExecutorService writes = Executors.newSingleThreadExecutor();
	private final SyncAttempt.WriteQueue queue = new SyncAttempt.WriteQueue(writes, 256);
	private final List<SyncAdmissionResult> results = new ArrayList<>();
	private final boolean[] current = {true};

	@AfterEach
	void shutdown() {
		writes.shutdownNow();
	}

	/** The attempt carries the generation and the session it was built for; both are what a callback is checked against. */
	@Test
	void anAttemptReportsTheGenerationAndSessionItWasBuiltWith() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 7L, true);

		assertEquals(7L, attempt.generation());
		assertEquals(manifest.sessionId(), attempt.sessionId());
	}

	@Test
	void ignoresEverythingFromAnOldGeneration() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 7L, false);

		attempt.open(manifest);
		attempt.part(firstPart(manifest));
		drain();

		assertTrue(results.isEmpty());
		assertTrue(attempt.verifiedRevision().isEmpty());
		assertFalse(Files.exists(cache()));
	}

	@Test
	void sendsExactlyOneResultPerAttempt() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);

		attempt.open(manifest);
		SyncFilePart wrong = new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0,
			manifest.manifest().getFirst().storedLength(), "bbb".getBytes(StandardCharsets.UTF_8));
		attempt.part(wrong);
		attempt.part(wrong);
		drain();

		assertEquals(1, results.size());
		assertFalse(results.getFirst().accepted());
		assertTrue(attempt.isTerminal());
		assertTrue(attempt.verifiedRevision().isEmpty());
	}

	@Test
	void closeAfterPublishKeepsTheRevision() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(),
			new ExecutionSource(roots()));
		admission.begin(manifest);
		attempt.open(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			attempt.part(part);
		}
		drain();

		attempt.close();
		drain();

		CachePublisher publisher = new CachePublisher(cache());
		assertEquals(1, results.size());
		assertTrue(results.getFirst().accepted());
		assertTrue(Files.isDirectory(publisher.revisionPath(manifest.revisionId())));
		assertFalse(Files.exists(publisher.stagingPath(manifest.revisionId())));
		assertTrue(attempt.verifiedRevision().isEmpty());
	}

	@Test
	void abandonedStagingDoesNotBlockAnExactFitRetry() throws Exception {
		SyncManifest manifest = manifest();
		CachePublisher publisher = new CachePublisher(cache());
		Path staging = publisher.beginRevision(manifest.revisionId());
		Files.writeString(staging.resolve("interrupted-part"), "a");
		long required = manifest.runtimeArtifact().storedLength() + manifest.manifest().getFirst().storedLength();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
			() -> new SyncAllowance(required - assertDoesNotThrow(() -> CacheUsage.committedBytes(cache()))),
			value -> current[0], results::add, queue, Runnable::run);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()));
		admission.begin(manifest);

		attempt.open(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			attempt.part(part);
		}
		drain();

		assertEquals(1, results.size());
		assertTrue(results.getFirst().accepted(), results.getFirst()::reasonName);
		assertTrue(Files.isDirectory(publisher.revisionPath(manifest.revisionId())));
		assertFalse(Files.exists(staging));
	}

	@Test
	void verifiedCacheHitLeavesStagingAndSkipsAllowanceMeasurement() throws Exception {
		SyncManifest manifest = manifest();
		CachePublisher publisher = new CachePublisher(cache());
		publisher.beginRevision(manifest.revisionId());
		Path mod = publisher.entryPath(manifest.revisionId(), manifest.manifest().getFirst());
		Path runtime = publisher.artifactPath(manifest.revisionId(), manifest.runtimeArtifact());
		Files.createDirectories(mod.getParent());
		Files.createDirectories(runtime.getParent());
		Files.writeString(mod, "aaa");
		Files.writeString(runtime, "artifact");
		publisher.publish(manifest.revisionId(), manifest.manifest(), manifest.runtimeArtifact());
		Path stale = publisher.beginRevision(manifest.revisionId()).resolve("interrupted-part");
		Files.writeString(stale, "a");
		AtomicInteger measurements = new AtomicInteger();
		List<SyncCacheStatus> statuses = new ArrayList<>();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> {
			measurements.incrementAndGet();
			return new SyncAllowance(0);
		}, value -> current[0], results::add, statuses::add, queue, Runnable::run);

		attempt.open(manifest);
		drain();

		assertEquals(1, statuses.size());
		assertTrue(statuses.getFirst().cached());
		assertTrue(Files.exists(stale), "a cache hit must not remove staging");
		assertEquals(0, measurements.get());
		assertTrue(results.isEmpty());
	}

	@Test
	void bothVerifiedPathsExposeTheSameAcceptedRevision() throws Exception {
		SyncManifest manifest = manifest();
		var statuses = new ArrayList<SyncCacheStatus>();
		SyncAttempt fresh = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> current[0], results::add, statuses::add, queue, Runnable::run);
		SyncAttempt hit = new SyncAttempt(2L, manifest.sessionId(), cache(), () -> new SyncAllowance(0),
			value -> current[0], results::add, statuses::add, queue, Runnable::run);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		var published = fresh.verifiedRevision().orElseThrow();
		fresh.close();
		hit.open(manifest);
		drain();
		var reused = hit.verifiedRevision().orElseThrow();

		assertSame(manifest, published.manifest());
		assertSame(manifest, reused.manifest());
		assertEquals(new CachePublisher(cache()).revisionPath(manifest.revisionId()), published.directory());
		assertEquals(published.directory(), reused.directory());
		assertEquals(1L, published.generation());
		assertEquals(2L, reused.generation());
		assertEquals(List.of(false, true), statuses.stream().map(SyncCacheStatus::cached).toList());
		assertEquals(1, results.size());
		assertTrue(results.getFirst().accepted());
	}

	@Test
	void partialStagingNeverMakesAVerifiedRevisionAvailable() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()));
		admission.begin(manifest);
		attempt.open(manifest);
		attempt.part(admission.nextPart());
		drain();

		assertTrue(attempt.verifiedRevision().isEmpty());
		assertFalse(attempt.isTerminal());
	}

	@Test
	void corruptedPublishedCacheNeverMakesAVerifiedRevisionAvailable() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt fresh = attempt(manifest, 1L, true);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		Path published = fresh.verifiedRevision().orElseThrow().directory();
		fresh.close();
		Files.writeString(published.resolve(CachePublisher.RUNTIME).resolve(manifest.runtimeArtifact().name()), "incorrect");
		SyncAttempt recheck = attempt(manifest, 2L, true);

		recheck.open(manifest);
		drain();

		assertTrue(recheck.verifiedRevision().isEmpty());
		assertFalse(results.getLast().accepted());
	}

	@Test
	void freshCompletionCannotExposeAReceiptAfterGenerationChanges() throws Exception {
		SyncManifest manifest = manifest();
		var callbacks = new ArrayList<Runnable>();
		SyncAttempt fresh = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> current[0], results::add, queue, callbacks::add);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		assertTrue(fresh.verifiedRevision().isEmpty());
		assertEquals(1, callbacks.size());

		current[0] = false;
		callbacks.getFirst().run();

		assertTrue(fresh.verifiedRevision().isEmpty());
		assertTrue(results.isEmpty());
	}

	@Test
	void closingAFreshlyPublishedAttemptBeforeDeliveryHidesItsReceipt() throws Exception {
		SyncManifest manifest = manifest();
		var callbacks = new ArrayList<Runnable>();
		SyncAttempt fresh = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, queue, callbacks::add);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		assertEquals(1, callbacks.size());

		fresh.close();
		callbacks.getFirst().run();

		assertTrue(fresh.verifiedRevision().isEmpty());
	}

	@Test
	void aPreviouslyVerifiedRevisionIsNotAvailableUnderAStaleGeneration() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt fresh = attempt(manifest, 1L, true);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		assertTrue(fresh.verifiedRevision().isPresent());

		current[0] = false;

		assertTrue(fresh.verifiedRevision().isEmpty());
	}

	@Test
	void closingACacheHitBeforeDeliveryCannotExposeAReceipt() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt fresh = attempt(manifest, 1L, true);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		fresh.close();
		var callbacks = new ArrayList<Runnable>();
		var statuses = new ArrayList<SyncCacheStatus>();
		SyncAttempt hit = new SyncAttempt(2L, manifest.sessionId(), cache(), () -> new SyncAllowance(0),
			value -> true, results::add, statuses::add, queue, callbacks::add);
		hit.open(manifest);
		drain();
		assertEquals(1, callbacks.size());

		hit.close();
		callbacks.getFirst().run();

		assertTrue(hit.verifiedRevision().isEmpty());
		assertTrue(statuses.isEmpty());
	}

	@Test
	void preparedRevisionKeepsItsPinAfterTheConnectionRetires() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		attempt.open(manifest);
		finishTransfer(attempt, manifest);
		var receipt = attempt.verifiedRevision().orElseThrow();
		attempt.prepareRevision(receipt, pins, () -> true, choices::add);
		drain();
		var prepared = choices.getFirst().orElseThrow();
		assertSame(receipt, prepared.currentRevision().orElseThrow());

		attempt.close();
		drain();
		assertTrue(prepared.currentRevision().isEmpty());
		assertTrue(pins.isPinned(cache()));
		prepared.close();
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void preparationCannotReuseAnOldAttemptsReceipt() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt old = attempt(manifest, 1L, true);
		old.open(manifest);
		finishTransfer(old, manifest);
		var receipt = old.verifiedRevision().orElseThrow();
		old.close();
		SyncAttempt hit = attempt(manifest, 2L, true);
		hit.open(manifest);
		drain();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();

		hit.prepareRevision(receipt, pins, () -> true, choices::add);
		drain();

		assertEquals(List.of(Optional.empty()), choices);
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void preparationRevalidatesFilesAndReleasesItsPinOnFailure() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);
		attempt.open(manifest);
		finishTransfer(attempt, manifest);
		var receipt = attempt.verifiedRevision().orElseThrow();
		Files.writeString(receipt.directory().resolve(CachePublisher.RUNTIME).resolve(manifest.runtimeArtifact().name()), "no match");
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();

		attempt.prepareRevision(receipt, pins, () -> true, choices::add);
		drain();

		assertEquals(List.of(Optional.empty()), choices);
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void staleDeliveryClosesTheUndeliveredPin() throws Exception {
		SyncManifest manifest = manifest();
		var callbacks = new ArrayList<Runnable>();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> current[0], results::add, queue, callbacks::add);
		attempt.open(manifest);
		finishTransfer(attempt, manifest);
		callbacks.removeFirst().run();
		var pins = new CachePins();
		var retained = new AtomicBoolean(true);
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, retained::get, choices::add);
		drain();
		assertTrue(pins.isPinned(cache()));

		retained.set(false);
		callbacks.removeFirst().run();

		assertEquals(List.of(Optional.empty()), choices);
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void closingTheConnectionReleasesAPinWithoutWaitingForCallbackDelivery() throws Exception {
		SyncManifest manifest = manifest();
		var callbacks = new ArrayList<Runnable>();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, queue, callbacks::add);
		attempt.open(manifest);
		finishTransfer(attempt, manifest);
		callbacks.removeFirst().run();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> true, choices::add);
		drain();
		assertTrue(pins.isPinned(cache()));

		attempt.close();

		assertFalse(pins.isPinned(cache()));
		assertTrue(choices.isEmpty());
		callbacks.removeFirst().run();
		assertEquals(List.of(Optional.empty()), choices);
	}

	@Test
	void claimedPinRemainsWithTheCallbackIfTheAttemptClosesDuringDelivery() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> true, choice -> {
			try (var pin = choice.orElseThrow()) {
				assertDoesNotThrow(() -> writes.submit(attempt::close).get(5, TimeUnit.SECONDS));
				assertTrue(pin.currentRevision().isEmpty());
				assertTrue(pins.isPinned(cache()));
			}
		});
		drain();

		callbacks.removeFirst().run();

		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void retirementCanFinishWhileTheHandoffRechecksItsToken() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var details = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		var checking = new CountDownLatch(1);
		var unblock = new CountDownLatch(1);
		var defer = new AtomicBoolean();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> {
			if (defer.get()) {
				checking.countDown();
				assertTrue(assertDoesNotThrow(() -> unblock.await(5, TimeUnit.SECONDS)));
			}
			return true;
		}, details::add);
		drain();
		assertTrue(pins.isPinned(cache()));
		defer.set(true);
		var handoff = new FutureTask<Void>(callbacks.removeFirst(), null);
		Thread.ofVirtual().start(handoff);
		try {
			assertTrue(checking.await(5, TimeUnit.SECONDS));
			writes.submit(attempt::close).get(3, TimeUnit.SECONDS);
		} finally {
			unblock.countDown();
		}
		handoff.get(3, TimeUnit.SECONDS);
		assertEquals(List.of(Optional.empty()), details);
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void metadataInspectionReleasesItsPinBeforeSharingDataAndRefusesAChangedArtifact() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var calls = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		var inspection = new ExecutionFileInspection(pins);
		Consumer<Optional<ExecutionFileInspection.Details>> record = result -> {
			assertFalse(pins.isPinned(cache()));
			calls.add(result);
		};
		inspection.inspect(attempt, () -> true, () -> true, record);
		drain();
		assertTrue(pins.isPinned(cache()));
		callbacks.removeFirst().run();
		assertTrue(calls.getFirst().isPresent());

		var verified = attempt.verifiedRevision().orElseThrow();
		Path artifact = verified.directory().resolve(CachePublisher.RUNTIME)
			.resolve(verified.manifest().runtimeArtifact().name());
		Files.writeString(artifact, "no match");
		inspection.inspect(attempt, () -> true, () -> true, record);
		drain();
		callbacks.removeFirst().run();
		assertEquals(Optional.empty(), calls.getLast());
	}

	@Test
	void metadataInspectionSuppressesDeliveryWhenLivenessDropsAfterDescribing() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var liveChecks = new AtomicInteger();
		var results = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		new ExecutionFileInspection(pins).inspect(attempt, () -> true,
			() -> liveChecks.incrementAndGet() < 3, result -> {
				assertFalse(pins.isPinned(cache()));
				results.add(result);
			});
		drain();
		assertTrue(pins.isPinned(cache()));

		callbacks.removeFirst().run();

		assertEquals(3, liveChecks.get());
		assertEquals(List.of(Optional.empty()), results);
	}

	@Test
	void metadataInspectionReleasesItsPinEvenIfTheClientLivenessCheckThrows() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var fail = new AtomicBoolean();
		var calls = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		new ExecutionFileInspection(pins).inspect(attempt, () -> true, () -> {
			if (fail.get()) throw new IllegalStateException("test liveness failure");
			return true;
		}, calls::add);
		drain();
		assertTrue(pins.isPinned(cache()));
		fail.set(true);
		assertThrows(IllegalStateException.class, callbacks.removeFirst()::run);
		assertTrue(calls.isEmpty());
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void thrownFinalRetentionCheckReleasesTheUndeliveredPin() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var failGuard = new AtomicBoolean();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> {
			if (failGuard.get()) throw new IllegalStateException("guard failed");
			return true;
		}, choices::add);
		drain();
		failGuard.set(true);

		assertThrows(IllegalStateException.class, callbacks.removeFirst()::run);

		assertFalse(pins.isPinned(cache()));
		assertTrue(choices.isEmpty());
	}

	@Test
	void thrownCompletionReleasesOnlyItsOwnPin() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var peer = pins.acquire(cache());
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> true, choice -> {
			assertTrue(choice.isPresent());
			throw new IllegalStateException("completion failed");
		});
		drain();

		assertThrows(IllegalStateException.class, callbacks.removeFirst()::run);

		assertTrue(pins.isPinned(cache()));
		peer.close();
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void rejectedCallbackSchedulingReleasesThePendingPin() throws Exception {
		SyncManifest manifest = manifest();
		var pins = new CachePins();
		var disk = new ArrayList<Runnable>();
		var callbacks = new ArrayList<Runnable>();
		var reject = new AtomicBoolean();
		Executor callbackExecutor = task -> {
			if (reject.get()) throw new RejectedExecutionException("callback rejected");
			callbacks.add(task);
		};
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, new SyncAttempt.WriteQueue(disk::add, 256), callbackExecutor);
		queueTransfer(attempt, manifest);
		disk.forEach(Runnable::run);
		disk.clear();
		callbacks.removeFirst().run();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		reject.set(true);
		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> true, choices::add);

		assertThrows(RejectedExecutionException.class, disk.removeFirst()::run);

		assertFalse(pins.isPinned(cache()));
		assertTrue(choices.isEmpty());
	}

	@Test
	void revalidatedCacheHitCanHandOffItsOwnPin() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt fresh = attempt(manifest, 1L, true);
		fresh.open(manifest);
		finishTransfer(fresh, manifest);
		fresh.close();
		SyncAttempt hit = attempt(manifest, 2L, true);
		hit.open(manifest);
		drain();
		var receipt = hit.verifiedRevision().orElseThrow();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();

		hit.prepareRevision(receipt, pins, () -> true, choices::add);
		drain();

		try (var prepared = choices.getFirst().orElseThrow()) {
			assertSame(receipt, prepared.currentRevision().orElseThrow());
			assertTrue(pins.isPinned(cache()));
		}
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void closeBeforeOpenLeavesNothingBehind() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);

		attempt.open(manifest);
		attempt.close();
		drain();

		assertTrue(results.isEmpty());
		assertFalse(Files.exists(new CachePublisher(cache()).stagingPath(manifest.revisionId())));
	}

	@Test
	void fullQueueEndsTheAttemptWithOneRejection() throws Exception {
		ExecutorService bounded = Executors.newSingleThreadExecutor();
		SyncAttempt.WriteQueue limited = new SyncAttempt.WriteQueue(bounded, 1);
		CountDownLatch blocked = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		try {
			bounded.execute(() -> {
				blocked.countDown();
				try {
					release.await(5, TimeUnit.SECONDS);
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
			});
			assertTrue(blocked.await(5, TimeUnit.SECONDS));
			assertTrue(limited.submit(() -> { }));
			SyncManifest manifest = manifest();
			SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
				() -> new SyncAllowance(10_000), value -> current[0], results::add,
				limited, Runnable::run);

			attempt.open(manifest);
			release.countDown();
			bounded.submit(() -> { }).get(5, TimeUnit.SECONDS);

			assertEquals(1, results.size());
			assertFalse(results.getFirst().accepted());
		} finally {
			release.countDown();
			bounded.shutdownNow();
		}
	}

	@Test
	void closeWhileWritesAreQueuedLeavesNoStagingAndNoResult() throws Exception {
		ExecutorService held = Executors.newSingleThreadExecutor();
		CountDownLatch started = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		try {
			held.execute(() -> {
				started.countDown();
				try {
					release.await(5, TimeUnit.SECONDS);
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
			});
			assertTrue(started.await(5, TimeUnit.SECONDS));
			SyncManifest manifest = manifest();
			SyncAdmission admission = new SyncAdmission(manifest.sessionId(),
				new ExecutionSource(roots()));
			admission.begin(manifest);
			SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
				() -> new SyncAllowance(10_000), value -> current[0], results::add,
				new SyncAttempt.WriteQueue(held, 256), Runnable::run);

			attempt.open(manifest);
			SyncFilePart part;
			while ((part = admission.nextPart()) != null) {
				attempt.part(part);
			}
			attempt.close();
			release.countDown();
			held.submit(() -> { }).get(5, TimeUnit.SECONDS);

			assertTrue(results.isEmpty());
			assertFalse(Files.exists(new CachePublisher(cache()).stagingPath(manifest.revisionId())));
		} finally {
			release.countDown();
			held.shutdownNow();
		}
	}

	@Test
	void retirementLeavesStagingForTheWorkerEvenWhenItsQueueIsFull() throws Exception {
		ExecutorService bounded = Executors.newSingleThreadExecutor();
		SyncAttempt.WriteQueue limited = new SyncAttempt.WriteQueue(bounded, 1);
		CountDownLatch blocked = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		try {
			SyncManifest manifest = manifest();
			SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
				() -> new SyncAllowance(10_000), value -> current[0], results::add,
				limited, Runnable::run);
			Path staging = new CachePublisher(cache()).stagingPath(manifest.revisionId());
			attempt.open(manifest);
			bounded.execute(() -> {
				blocked.countDown();
				try {
					release.await(5, TimeUnit.SECONDS);
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
			});
			assertTrue(blocked.await(5, TimeUnit.SECONDS));
			assertTrue(limited.submit(() -> { }));
			assertTrue(Files.isDirectory(staging));

			attempt.close();

			assertTrue(Files.isDirectory(staging), "retiring thread must not touch staging");
			release.countDown();
			bounded.shutdown();
			assertTrue(bounded.awaitTermination(5, TimeUnit.SECONDS));
			assertTrue(results.isEmpty());
			assertFalse(Files.exists(staging));
		} finally {
			release.countDown();
			bounded.shutdownNow();
		}
	}

	@Test
	void rejectingAPartCleansUpTheOpenChannelStagingAndReservation() throws Exception {
		List<Runnable> pending = new ArrayList<>();
		SyncAttempt.WriteQueue limited = new SyncAttempt.WriteQueue(pending::add, 1);
		SyncManifest manifest = manifest();
		SyncAllowance allowance = new SyncAllowance(10_000);
		SyncAdmission sender = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()), 1);
		sender.begin(manifest);
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> allowance,
			value -> current[0], results::add, limited, Runnable::run);
		attempt.open(manifest);
		pending.removeFirst().run();
		attempt.part(sender.nextPart());
		pending.removeFirst().run();
		Path staging = new CachePublisher(cache()).stagingPath(manifest.revisionId());
		assertTrue(Files.isDirectory(staging));
		assertTrue(allowance.reserved() > 0);
		assertTrue(limited.submit(() -> { }));

		attempt.part(sender.nextPart());

		assertTrue(Files.isDirectory(staging));
		assertTrue(results.isEmpty());
		pending.removeFirst().run();
		pending.removeFirst().run();
		assertEquals(0L, allowance.reserved());
		assertFalse(Files.exists(staging));
		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_WRITE_FAILURE, results.getFirst().reason());
	}

	@Test
	void retireDuringHeldOpenCleansUpAfterTheWorkerReturns() throws Exception {
		CountDownLatch inWrite = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		SyncManifest manifest = manifest();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
			() -> {
				inWrite.countDown();
				try {
					release.await(5, TimeUnit.SECONDS);
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
				return new SyncAllowance(10_000);
			},
			value -> current[0], results::add, queue, Runnable::run);

		attempt.open(manifest);
		assertTrue(inWrite.await(5, TimeUnit.SECONDS));
		attempt.close();

		assertTrue(results.isEmpty());

		release.countDown();
		drain();

		CachePublisher publisher = new CachePublisher(cache());
		assertTrue(results.isEmpty());
		assertFalse(Files.exists(publisher.stagingPath(manifest.revisionId())));
		assertFalse(Files.exists(publisher.revisionPath(manifest.revisionId())));
	}

	@Test
	void dropsAResultWhoseDeliveryIsDelayedPastAConnectionChange() throws Exception {
		SyncManifest manifest = manifest();
		List<Runnable> held = new ArrayList<>();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
			() -> new SyncAllowance(10_000), value -> current[0], results::add,
			queue, held::add);

		attempt.open(manifest);
		SyncFilePart wrong = new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0,
			manifest.manifest().getFirst().storedLength(), "bbb".getBytes(StandardCharsets.UTF_8));
		attempt.part(wrong);
		drain();

		assertEquals(1, held.size());
		current[0] = false;
		held.forEach(Runnable::run);

		assertTrue(results.isEmpty());
	}

	@Test
	void rejectsAManifestForAnotherSession() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = new SyncAttempt(1L, UUID.randomUUID(), cache(),
			() -> new SyncAllowance(10_000), value -> current[0], results::add,
			queue, Runnable::run);

		attempt.open(manifest);
		drain();

		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, results.getFirst().reason());
		assertFalse(Files.exists(cache()));
	}

	@Test
	void preparationThatGoesStaleBeforeTheWriterRunsCompletesEmpty() throws Exception {
		SyncManifest manifest = manifest();
		List<Runnable> pending = new ArrayList<>();
		List<Runnable> callbacks = new ArrayList<>();
		AtomicBoolean retained = new AtomicBoolean(true);
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, new SyncAttempt.WriteQueue(pending::add, 16), callbacks::add);
		attempt.open(manifest);
		pump(pending);
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()));
		admission.begin(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) {
			attempt.part(part);
			pump(pending);
		}
		pump(callbacks);
		var receipt = attempt.verifiedRevision().orElseThrow();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();

		attempt.prepareRevision(receipt, pins, retained::get, choices::add);
		retained.set(false);
		pump(pending);
		pump(callbacks);

		assertEquals(List.of(Optional.empty()), choices);
		assertFalse(pins.isPinned(cache()));
	}

	@Test
	void preparationThatDetachesWhileItsPinIsAcquiredReleasesThePin() throws Exception {
		SyncManifest manifest = manifest();
		List<Runnable> callbacks = new ArrayList<>();
		AtomicInteger retentionChecks = new AtomicInteger();
		CountDownLatch writerChecked = new CountDownLatch(1);
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, queue, callbacks::add);
		attempt.open(manifest);
		finishTransfer(attempt, manifest);
		callbacks.removeFirst().run();
		var receipt = attempt.verifiedRevision().orElseThrow();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		CountDownLatch held = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		// The blocker holds the pin registry for as long as this test needs it, with no timeout of its own: a timeout
		// here would let the write thread through before the retirement and the window this test exists for would close
		// unfelt, which is how it used to pass by luck. The finally below always counts the release down.
		Thread blocker = new Thread(() -> {
			synchronized (pins) {
				held.countDown();
				try {
					release.await();
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
			}
		});
		blocker.start();
		try {
			assertTrue(held.await(2, TimeUnit.SECONDS));

			attempt.prepareRevision(receipt, pins, () -> {
				if (retentionChecks.incrementAndGet() == 2) writerChecked.countDown();
				return true;
			}, choices::add);
			assertTrue(writerChecked.await(2, TimeUnit.SECONDS));
			// The write thread has passed its receipt check and is on its way into the registry. Retire only once it is
			// parked there, so the retirement is certain to land between the check and the delivery.
			assertTrue(awaitParkedInPinRegistry(), "the write thread reached the pin registry");

			attempt.close();
			release.countDown();
			blocker.join(2_000);
			drain();

			assertFalse(pins.isPinned(cache()));
			assertTrue(choices.isEmpty());
		} finally {
			release.countDown();
			blocker.join(2_000);
		}
	}

	@Test
	void aPartQueuedAfterRetirementDoesNotQueueASecondRejection() throws Exception {
		SyncManifest manifest = manifest();
		List<Runnable> pending = new ArrayList<>();
		CountDownLatch inGuard = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		SyncAttempt.WriteQueue limited = new SyncAttempt.WriteQueue(pending::add, 1);
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> {
				inGuard.countDown();
				try {
					release.await(2, TimeUnit.SECONDS);
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
				}
				return true;
			},
			results::add, limited, Runnable::run);
		assertTrue(limited.submit(() -> { }));
		Thread caller = new Thread(() -> attempt.part(firstPart(manifest)));
		caller.start();
		try {
			assertTrue(inGuard.await(2, TimeUnit.SECONDS));

			attempt.close();
			release.countDown();
			caller.join(2_000);
			pump(pending);

			assertTrue(results.isEmpty());
		} finally {
			release.countDown();
			caller.join(2_000);
		}
	}

	@Test
	void aRejectedQueueBeforeAnyManifestSendsAZeroRevision() throws Exception {
		SyncManifest manifest = manifest();
		List<Runnable> pending = new ArrayList<>();
		SyncAttempt.WriteQueue limited = new SyncAttempt.WriteQueue(pending::add, 1);
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, limited, Runnable::run);
		assertTrue(limited.submit(() -> { }));

		attempt.part(firstPart(manifest));
		pump(pending);

		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_WRITE_FAILURE, results.getFirst().reason());
		assertEquals(32, results.getFirst().revisionId().length);
		assertEquals(0, new java.math.BigInteger(1, results.getFirst().revisionId()).signum());
	}

	@Test
	void aVerifiedCacheHitEndsTheAttempt() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt first = attempt(manifest, 1L, true);
		first.open(manifest);
		finishTransfer(first, manifest);
		first.close();
		SyncAttempt hit = attempt(manifest, 2L, true);

		hit.open(manifest);
		drain();

		assertTrue(hit.isTerminal(), "a verified cache hit needs no parts");
	}

	@Test
	void aStagingFailureWhileOpeningIsRejectedAsAWriteFailure() throws Exception {
		SyncManifest manifest = manifest();
		Files.writeString(cache(), "not a directory");
		SyncAttempt attempt = attempt(manifest, 1L, true);

		attempt.open(manifest);
		drain();

		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_WRITE_FAILURE, results.getFirst().reason());
	}

	@Test
	void aRejectedCallbackSchedulingWhileOpeningIsRejectedAsUnsupported() throws Exception {
		SyncManifest manifest = manifest();
		AtomicInteger scheduling = new AtomicInteger();
		List<SyncCacheStatus> statuses = new ArrayList<>();
		Executor callbacks = task -> {
			if (scheduling.getAndIncrement() == 0) throw new RejectedExecutionException("rejected");
			task.run();
		};
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> current[0], results::add, statuses::add, queue, callbacks);

		attempt.open(manifest);
		drain();

		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_UNSUPPORTED, results.getFirst().reason());
		assertTrue(statuses.isEmpty());
	}

	@Test
	void aPartWriteFailureIsRejectedWithTheOfferedRevision() throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = attempt(manifest, 1L, true);
		attempt.open(manifest);
		drain();
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()));
		admission.begin(manifest);
		SyncFilePart part = admission.nextPart();
		CachePublisher publisher = new CachePublisher(cache());
		Path target = part.entryIndex() < manifest.manifest().size()
			? publisher.entryPath(manifest.revisionId(), manifest.manifest().get(part.entryIndex()))
			: publisher.artifactPath(manifest.revisionId(), manifest.runtimeArtifact());
		Files.createDirectories(target);

		attempt.part(part);
		drain();

		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_WRITE_FAILURE, results.getFirst().reason());
		assertArrayEquals(manifest.revisionId(), results.getFirst().revisionId());
	}

	@Test
	void aFailedCleanupDuringRetirementMarksTheAttemptTerminal() throws Exception {
		SyncManifest manifest = manifest();
		List<Runnable> pending = new ArrayList<>();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			value -> true, results::add, new SyncAttempt.WriteQueue(pending::add, 16), Runnable::run);
		attempt.open(manifest);
		pump(pending);
		Path staging = new CachePublisher(cache()).stagingPath(manifest.revisionId());
		Files.writeString(staging.resolve("blocker"), "x");
		Files.setPosixFilePermissions(staging, PosixFilePermissions.fromString("r-xr-xr-x"));
		try {
			attempt.close();
			pump(pending);

			assertTrue(attempt.isTerminal(), "an unclean retirement cannot look like a live attempt");
		} finally {
			Files.setPosixFilePermissions(staging, PosixFilePermissions.fromString("rwxr-xr-x"));
		}
	}

	private void pump(List<Runnable> pending) {
		while (!pending.isEmpty()) pending.removeFirst().run();
	}

	/**
	 * A preparation that finds nothing to verify still fires its completion: the caller is waiting on it, and nothing
	 * may be left pinned. The empty choice is the whole answer, delivered once.
	 */
	@Test
	void aPreparationThatFindsNothingStillFiresItsCompletion() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);
		deleteTree(cache());

		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> true, choices::add);
		drain();

		assertTrue(choices.isEmpty(), "the completion waits for the callback");
		assertFalse(pins.isPinned(cache()), "a preparation that found nothing holds no pin");
		callbacks.removeFirst().run();
		assertEquals(List.of(Optional.empty()), choices);
	}

	/**
	 * A delivered preparation is handed on with its pin still open, so the holder can read the revision it names. The
	 * close belongs to the detached case alone, and this pins that without waiting on anything else.
	 */
	@Test
	void aDeliveredPreparationIsHandedOnOpen() throws Exception {
		var callbacks = new ArrayList<Runnable>();
		var pins = new CachePins();
		var choices = new ArrayList<Optional<SyncAttempt.PreparedRevision>>();
		SyncAttempt attempt = freshWithQueuedCallbacks(callbacks, value -> true);

		attempt.prepareRevision(attempt.verifiedRevision().orElseThrow(), pins, () -> true, choices::add);
		drain();
		callbacks.removeFirst().run();

		assertTrue(choices.getFirst().orElseThrow().currentRevision().isPresent(),
			"a delivered preparation keeps its pin open");
	}

	private SyncAttempt freshWithQueuedCallbacks(List<Runnable> callbacks, SyncAttempt.Guard guard) throws Exception {
		SyncManifest manifest = manifest();
		SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(), () -> new SyncAllowance(10_000),
			guard, results::add, queue, callbacks::add);
		queueTransfer(attempt, manifest);
		drain();
		callbacks.removeFirst().run();
		return attempt;
	}

	private void queueTransfer(SyncAttempt attempt, SyncManifest manifest) throws Exception {
		attempt.open(manifest);
		queueTransferParts(attempt, manifest);
	}

	private void queueTransferParts(SyncAttempt attempt, SyncManifest manifest) throws Exception {
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()));
		admission.begin(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) attempt.part(part);
	}

	private void finishTransfer(SyncAttempt attempt, SyncManifest manifest) throws Exception {
		queueTransferParts(attempt, manifest);
		drain();
	}

	private SyncAttempt attempt(SyncManifest manifest, long generation, boolean isCurrent) {
		current[0] = isCurrent;
		return new SyncAttempt(generation, manifest.sessionId(), cache(),
			() -> new SyncAllowance(10_000), value -> current[0], results::add, queue, Runnable::run);
	}

	private SyncFilePart firstPart(SyncManifest manifest) {
		return new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0,
			manifest.manifest().getFirst().storedLength(), "aaa".getBytes(StandardCharsets.UTF_8));
	}

	private Path cache() {
		return temp.resolve("cache");
	}

	private SelectedRoots roots() throws IOException {
		SelectedRoots roots = Fixtures.roots(temp.resolve("server"));
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		return roots;
	}

	private SyncManifest manifest() throws Exception {
		return Fixtures.manifest(new ManifestBuilder().build(roots()), UUID.randomUUID());
	}

	/** Whether the write thread is parked inside the pin registry, which is the window this test needs to hold open. */
	private static boolean awaitParkedInPinRegistry() {
		// A bounded spin on a thread state, not a wait on the clock: the writer is already past its receipt check when
		// this is called, so it is on its way into the registry and the observation lands in the first few dumps. A
		// timed wait here is what let the window close unfelt under load, and a test may not sleep (TestingRulesTest).
		for (int attempt = 0; attempt < 1_000; attempt++) {
			for (var entry : Thread.getAllStackTraces().entrySet()) {
				if (entry.getKey().getState() != Thread.State.BLOCKED) {
					continue;
				}
				for (var frame : entry.getValue()) {
					if (frame.getClassName().equals(CachePins.class.getName())
						&& frame.getMethodName().equals("acquire")) {
						return true;
					}
				}
			}
			Thread.onSpinWait();
		}
		return false;
	}

	private static void deleteTree(java.nio.file.Path path) throws java.io.IOException {
		if (!java.nio.file.Files.exists(path)) {
			return;
		}
		try (var walk = java.nio.file.Files.walk(path)) {
			for (var each : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
				java.nio.file.Files.delete(each);
			}
		}
	}

	private void drain() throws Exception {
		writes.submit(() -> { }).get(5, TimeUnit.SECONDS);
	}
}
