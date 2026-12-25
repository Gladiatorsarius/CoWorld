package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncCacheStatus;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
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

	private void finishTransfer(SyncAttempt attempt, SyncManifest manifest) throws Exception {
		SyncAdmission admission = new SyncAdmission(manifest.sessionId(), new ExecutionSource(roots()));
		admission.begin(manifest);
		SyncFilePart part;
		while ((part = admission.nextPart()) != null) attempt.part(part);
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

	private void drain() throws Exception {
		writes.submit(() -> { }).get(5, TimeUnit.SECONDS);
	}
}
