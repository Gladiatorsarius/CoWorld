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
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncAttemptTest {
	@TempDir
	Path temp;

	private final ExecutorService writes = Executors.newSingleThreadExecutor();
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
		ExecutorService bounded = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(1), new ThreadPoolExecutor.AbortPolicy());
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
			bounded.execute(() -> { });
			SyncManifest manifest = manifest();
			SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
				() -> new SyncAllowance(10_000), value -> current[0], results::add,
				bounded, Runnable::run);

			attempt.open(manifest);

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
				held, Runnable::run);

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
	void closeOnAFullQueueStillDeletesStaging() throws Exception {
		ExecutorService bounded = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(1), new ThreadPoolExecutor.AbortPolicy());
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
			bounded.execute(() -> { });
			SyncManifest manifest = manifest();
			SyncAttempt attempt = new SyncAttempt(1L, manifest.sessionId(), cache(),
				() -> new SyncAllowance(10_000), value -> current[0], results::add,
				bounded, Runnable::run);

			attempt.open(manifest);
			attempt.close();
			release.countDown();
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
			while (results.isEmpty() && System.nanoTime() < deadline) {
				Thread.sleep(10);
			}

			assertEquals(1, results.size());
			assertFalse(results.getFirst().accepted());
			assertFalse(Files.exists(new CachePublisher(cache()).stagingPath(manifest.revisionId())));
		} finally {
			release.countDown();
			bounded.shutdownNow();
		}
	}

	@Test
	void retireDuringAHeldWriteCleansUpOnlyAfterTheWriteEnds() throws Exception {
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
			value -> current[0], results::add, writes, Runnable::run);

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
			writes, held::add);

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
			writes, Runnable::run);

		attempt.open(manifest);
		drain();

		assertEquals(1, results.size());
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, results.getFirst().reason());
		assertFalse(Files.exists(cache()));
	}

	private SyncAttempt attempt(SyncManifest manifest, long generation, boolean isCurrent) {
		current[0] = isCurrent;
		return new SyncAttempt(generation, manifest.sessionId(), cache(),
			() -> new SyncAllowance(10_000), value -> current[0], results::add, writes, Runnable::run);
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
