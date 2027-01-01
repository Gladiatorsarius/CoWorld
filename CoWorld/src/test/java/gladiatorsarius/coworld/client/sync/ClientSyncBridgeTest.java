package gladiatorsarius.coworld.client.sync;

import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncCacheStatus;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.client.cache.CacheDirectoryManager;
import gladiatorsarius.coworld.client.cache.ManifestValidator;
import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.CacheUseIndex;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.ExecutionFileInspection;
import gladiatorsarius.coworld.common.sync.SyncAdmission;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncAttempt;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class ClientSyncBridgeTest {
	private static final byte[] ARTIFACT = {1, 2, 3};
	private static final String ARTIFACT_NAME = "server.jar";
	@TempDir Path cache;
	private final AtomicLong clock = new AtomicLong();
	private final ArrayDeque<Runnable> io = new ArrayDeque<>();
	private final ArrayDeque<Runnable> client = new ArrayDeque<>();
	private final ClientSyncBridge bridge = new ClientSyncBridge(new SyncAttempt.WriteQueue(io::add, 256),
		() -> cache, clock::get);
	private final Link a = new Link();
	private final Link b = new Link();

	@Test
	void allowanceSeedsTheStoredCacheBytesSoACreditIsAccepted() throws Exception {
		UUID server = UUID.fromString("00000000-0000-4000-8000-000000000011");
		UUID worldId = UUID.fromString("00000000-0000-4000-8000-000000000012");
		Path world = Files.createDirectories(cache.resolve(server.toString()).resolve(worldId.toString()));
		Path revision = Files.createDirectories(world.resolve(CachePublisher.REVISIONS).resolve("rev"));
		Files.write(revision.resolve("file"), new byte[64]);

		SyncAllowance allowance = bridge.newAllowance(cache, world, 4096, new ClientSyncBridge.Offer(
			new byte[32], 0, server, worldId));

		long index = Files.size(cache.resolve(CacheUseIndex.FILE));
		assertEquals(64 + index, allowance.committed());
		assertEquals(4096, allowance.capacity());
		assertEquals(4096 - 64 - index, allowance.remaining());
	}

	@Test
	void anAcceptedRevisionIsDeclaredForTheNextJoin() throws Exception {
		SyncManifest manifest = manifest();
		try (var log = CapturedLog.attach("CoWorldClient")) {
			publish(a, manifest);
			drain(io);

			// The two lines that make an opened attempt and its published revision visible in a log.
			assertEquals("INFO", log.only("[sync] manifest received"));
			assertEquals("INFO", log.only("[sync] attempt opened"));
			// The client's own verdict, spelled out beside the server's.
			assertEquals("INFO", log.only("[sync] admission answered client-side accepted=true reason=none"));
			// The send line names both identities, so a payload that goes out on a moved-on connection is visible.
			String sent = log.lines().stream().filter(line -> line.message().startsWith("[sync] payload sent"))
				.findFirst().orElseThrow().message();
			assertTrue(sent.contains("handler=Object#" + System.identityHashCode(a.sender)), sent);
			assertTrue(sent.contains("live=none#0"), sent);
			// A record the queue accepted is never reported as refused.
			assertTrue(log.lines().stream().noneMatch(line -> line.message().startsWith("[cache] record not queued")),
				log.lines().toString());
		}

		CacheDeclaration declared = bridge.declaredCache("TEST.example:25565");

		assertNotNull(declared);
		assertEquals(manifest.serverUuid(), declared.serverUuid());
		assertEquals(manifest.worldUuid(), declared.worldUuid());
		assertEquals(manifest.minecraftVersion(), declared.minecraftVersion());
		assertEquals(manifest.manifest(), declared.manifest());
	}

	@Test
	void aRecordThatNoLongerMatchesItsFilesIsNotDeclared() throws Exception {
		SyncManifest manifest = manifest();
		publish(a, manifest);
		drain(io);
		Path revision = publisher(manifest).revisionPath(manifest.revisionId());

		assertNotNull(bridge.declaredCache("test.example"));
		Files.delete(revision.resolve(CachePublisher.RUNTIME).resolve(ARTIFACT_NAME));
		CoWorldLog.configure("debug");
		try (var log = CapturedLog.attach("CoWorldClient")) {
			assertNull(bridge.declaredCache("test.example"));

			assertEquals("INFO", log.only("[cache] cached revision not declared"));
		} finally {
			CoWorldLog.configure("info");
		}
	}

	@Test
	void aJoinWithoutAnAddressDeclaresNothing() throws Exception {
		publish(a, manifest());
		drain(io);

		assertNull(bridge.declaredCache(null));
	}

	@Test
	void makeRoomRecordsTheUseOfTheOfferedRevisionsDirectory() throws Exception {
		SyncManifest manifest = manifest();
		SyncIdentity identity = new SyncIdentity(manifest.serverUuid(), manifest.worldUuid());
		Path world = Files.createDirectories(CacheDirectoryManager.directory(cache,
			manifest.serverUuid(), manifest.worldUuid()));

		bridge.makeRoom(cache, 4096, new ClientSyncBridge.Offer(manifest.revisionId(), 0,
			manifest.serverUuid(), manifest.worldUuid()));

		assertEquals(1L, new CacheUseIndex(cache).readUses().get(identity).longValue());
		assertTrue(Files.isDirectory(world));
	}

	@Test
	void makeRoomEvictsAStaleCacheForTheOfferedRevision() throws Exception {
		SyncManifest manifest = manifest();
		Path stale = Files.createDirectories(cache.resolve(manifest.serverUuid().toString())
			.resolve(manifest.worldUuid().toString()).resolve(CachePublisher.REVISIONS).resolve("old"));
		Files.write(stale.resolve("a.jar"), new byte[400]);

		bridge.makeRoom(cache, 500, new ClientSyncBridge.Offer(manifest.revisionId(), 300,
			manifest.serverUuid(), manifest.worldUuid()));

		assertFalse(Files.exists(stale));
	}

	@Test
	void makeRoomReportsWhatItEvictedAndNothingWhenItEvictedNothing() throws Exception {
		SyncManifest manifest = manifest();
		Path stale = Files.createDirectories(cache.resolve(manifest.serverUuid().toString())
			.resolve(manifest.worldUuid().toString()).resolve(CachePublisher.REVISIONS).resolve("old"));
		Files.write(stale.resolve("a.jar"), new byte[400]);
		CoWorldLog.configure("debug");
		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.makeRoom(cache, 500, new ClientSyncBridge.Offer(manifest.revisionId(), 300,
				manifest.serverUuid(), manifest.worldUuid()));
			assertEquals("INFO", log.only("[cache] evicted bytes="));
		}
		// A second offer that reclaims nothing says nothing: the line reports an eviction, not every plan.
		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.makeRoom(cache, 4096, new ClientSyncBridge.Offer(manifest.revisionId(), 0,
				manifest.serverUuid(), manifest.worldUuid()));
			assertTrue(log.lines().isEmpty(), log.lines().toString());
		} finally {
			CoWorldLog.configure("info");
		}
	}

	@Test
	void makeRoomLeavesAdmissionAloneWhenTheCacheCannotBeRanked() throws Exception {
		Path notADirectory = Files.write(cache.resolve("unusable"), new byte[0]);
		SyncManifest manifest = manifest();

		try (var log = CapturedLog.attach("CoWorldClient")) {
			assertDoesNotThrow(() -> bridge.makeRoom(notADirectory, 500, new ClientSyncBridge.Offer(
				new byte[32], 300, UUID.randomUUID(), UUID.randomUUID())));

			// A cache that cannot even be ranked is reported, not thrown at the join.
			assertEquals("WARN", log.only("[cache] eviction unavailable"));
		}
		assertTrue(Files.isRegularFile(notADirectory), "the path it could not rank was replaced");
		assertEquals(0L, Files.size(notADirectory), "the path it could not rank was written to");

		bridge.makeRoom(cache, 4096, new ClientSyncBridge.Offer(manifest.revisionId(), 0,
			manifest.serverUuid(), manifest.worldUuid()));

		assertEquals(1L, new CacheUseIndex(cache).readUses()
			.get(new SyncIdentity(manifest.serverUuid(), manifest.worldUuid())).longValue(),
			"a cache that could not be ranked once stopped the next cache being ranked");
	}

	@Test
	void theSessionPinsItsCacheDirectoryUntilItEnds() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		Path cacheRoot = CacheDirectoryManager.directory(cache, manifest.serverUuid(), manifest.worldUuid());

		assertTrue(CachePins.SHARED.isPinned(cacheRoot));
		bridge.disconnect(a.listener);
		assertFalse(CachePins.SHARED.isPinned(cacheRoot));
	}

	@Test
	void aRevisionAlreadyRecordedForThisAddressIsNotWrittenAgain() throws Exception {
		SyncManifest manifest = manifest();
		bridge.record(manifest, "example.org:25565", 1 << 20);
		Path record = record(manifest);
		Files.setLastModifiedTime(record, java.nio.file.attribute.FileTime.fromMillis(1_000_000L));

		bridge.record(manifest, "example.org:25565", 1 << 20);

		assertEquals(1_000_000L, Files.getLastModifiedTime(record).toMillis());
	}

	@Test
	void aRevisionRecordedForAnotherAddressIsRecordedAgain() throws Exception {
		SyncManifest manifest = manifest();
		bridge.record(manifest, "example.org:25565", 1 << 20);
		Path record = record(manifest);
		Files.setLastModifiedTime(record, java.nio.file.attribute.FileTime.fromMillis(1_000_000L));

		bridge.record(manifest, "other.example.org:25565", 1 << 20);

		assertNotEquals(1_000_000L, Files.getLastModifiedTime(record).toMillis());
	}

	private Path record(SyncManifest manifest) {
		return cache.resolve(manifest.serverUuid().toString()).resolve(manifest.worldUuid().toString())
			.resolve(CachePublisher.RECORD);
	}

	@Test
	void storedBytesCountsTheArtifactAndEveryEntry() throws Exception {
		SyncManifest manifest = new SyncManifest(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
			"1.0.0", "26.3", ProtocolVersion.CACHE_FORMAT_VERSION, ChunkSnapshotCapture.HASH_FORMAT, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
			new RuntimeArtifact("server.jar", 7, MessageDigest.getInstance("SHA-256").digest(ARTIFACT)),
			List.of(new gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry(1, "a.jar", 5,
					MessageDigest.getInstance("SHA-256").digest(ARTIFACT)),
				new gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry(2, "b.toml", 11,
					MessageDigest.getInstance("SHA-256").digest(ARTIFACT))));

		assertEquals(23, ClientSyncBridge.storedBytes(manifest));
	}

	@Test
	void preJoinDisconnectCancelsBindingEvenIfTheLiveProbeStillPasses() throws Exception {
		bridge.initialize(a.listener);
		bridge.disconnect(a.listener);
		assertTrue(a.live());
		assertFalse(bind(a));
		bridge.sendJoinPayload(a.listener, manifest());
		assertTrue(a.sent.isEmpty());
		join(b);
		assertTrue(b.sent.isEmpty());
	}

	@Test
	void joinChecksLiveBeforeInstallationAndAgainBeforeHello() throws Exception {
		bridge.initialize(a.listener);
		a.installedListener = new Object();
		assertFalse(bind(a));
		a.installedListener = a.listener;
		bridge.initialize(a.listener);
		assertTrue(bind(a));
		a.connected = false;
		bridge.sendJoinPayload(a.listener, manifest());
		assertTrue(a.sent.isEmpty());
	}

	@Test
	void reportsAnUnpairedJoinSoAMissingHelloIsNeverSilent() {
		assertEquals(ClientSyncBridge.JoinOutcome.NOT_PAIRED, bindOutcome(a));
	}

	@Test
	void reportsAJoinWhoseListenerIsNoLongerLive() throws Exception {
		bridge.initialize(a.listener);
		a.connected = false;
		assertEquals(ClientSyncBridge.JoinOutcome.NOT_LIVE, bindOutcome(a));
	}

	@Test
	void lateOldDisconnectAndOldIngressCannotAffectNewListenerEvenWithSameSession() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drain(io); // Cache status is queued but not delivered yet.
		assertEquals(1, client.size());
		join(b);
		bridge.acceptFrom(b.sender, manifest.sessionId());
		bridge.disconnect(a.listener);
		bridge.acceptFrom(a.sender, UUID.randomUUID());
		bridge.onManifest(a.sender, manifest()); // No rejection may be sent on B.
		bridge.onManifest(a.sender, manifest);
		bridge.onManifest(b.sender, manifest);
		bridge.onPart(a.sender, part(manifest, new byte[] {9, 9, 9}));
		drain(io);
		drain(client);
		assertTrue(a.sent.isEmpty());
		assertEquals(1, b.sent.size());
		assertFalse(assertInstanceOf(SyncCacheStatus.class, b.sent.getFirst()).cached());
		bridge.onPart(b.sender, part(manifest, ARTIFACT));
		drain(io);
		drain(client);
		assertTrue(assertInstanceOf(SyncAdmissionResult.class, b.sent.getLast()).accepted());
		assertTrue(Files.isDirectory(publisher(manifest).revisionPath(manifest.revisionId())));
		bridge.disconnect(b.listener);
		Link next = new Link();
		join(next);
		bridge.acceptFrom(next.sender, manifest.sessionId());
		bridge.onManifest(next.sender, manifest);
		drain(io);
		drain(client);
		assertEquals(1, next.sent.size());
		assertTrue(assertInstanceOf(SyncCacheStatus.class, next.sent.getFirst()).cached());
	}

	@Test
	void sameSocketPlayToConfigWithoutDisconnectRetiresAndCleansUpOnTick() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drain(io);
		Path staging = publisher(manifest).stagingPath(manifest.revisionId());
		assertTrue(Files.isDirectory(staging));
		a.installedListener = new Object(); // The physical channel and ambient play listener are unchanged.
		assertTrue(a.connected);
		assertTrue(a.ambientCurrent);
		drain(client); // Even before the tick, stale status cannot send.
		bridge.tick();
		drain(io);
		assertFalse(Files.exists(staging));
		assertTrue(a.sent.isEmpty());
		bridge.onManifest(a.sender, manifest);
		assertTrue(io.isEmpty());
	}

	@Test
	void disconnectBeforeQueuedManifestAndAfterInstalledManifestBothFailClosed() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		client.add(() -> bridge.onManifest(a.sender, manifest));
		bridge.disconnect(a.listener);
		drain(client);
		assertTrue(io.isEmpty());
		join(b);
		bridge.acceptFrom(b.sender, manifest.sessionId());
		bridge.onManifest(b.sender, manifest);
		assertFalse(io.isEmpty());
		bridge.disconnect(b.listener);
		client.clear(); // Minecraft may drop queued tasks during disconnect.
		drain(io);
		assertFalse(Files.exists(publisher(manifest).stagingPath(manifest.revisionId())));
		assertTrue(client.isEmpty());
		assertTrue(a.sent.isEmpty());
		assertTrue(b.sent.isEmpty());
	}

	@Test
	void duplicateAcceptKeepsAttemptAndTimeoutKeepsJoinedListener() throws Exception {
		SyncManifest first = manifest();
		join(a);
		bridge.acceptFrom(a.sender, first.sessionId());
		bridge.onManifest(a.sender, first);
		drain(io);
		drain(client);
		Path staging = publisher(first).stagingPath(first.revisionId());
		assertTrue(Files.isDirectory(staging));
		bridge.acceptFrom(a.sender, first.sessionId());
		assertTrue(io.isEmpty());
		clock.set(SyncAdmission.IDLE_TIMEOUT_NANOS);
		bridge.tick();
		drain(io);
		assertFalse(Files.exists(staging));
		bridge.onManifest(a.sender, first);
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION,
			assertInstanceOf(SyncAdmissionResult.class, a.sent.getLast()).reason());
		SyncManifest next = manifest();
		bridge.acceptFrom(a.sender, next.sessionId());
		bridge.onManifest(a.sender, next);
		drain(io);
		drain(client);
		assertFalse(assertInstanceOf(SyncCacheStatus.class, a.sent.getLast()).cached());
	}

	@Test
	void differentAcceptOnSameListenerRetiresTheOldAttemptAndDropsItsQueuedStatus() throws Exception {
		SyncManifest first = manifest();
		SyncManifest second = manifest();
		join(a);
		bridge.acceptFrom(a.sender, first.sessionId());
		bridge.onManifest(a.sender, first);
		drain(io);
		Path firstStaging = publisher(first).stagingPath(first.revisionId());
		assertTrue(Files.isDirectory(firstStaging));
		bridge.acceptFrom(a.sender, second.sessionId());
		bridge.onManifest(a.sender, second);
		drain(io);
		drain(client);
		assertFalse(Files.exists(firstStaging));
		assertEquals(1, a.sent.size());
		assertEquals(second.sessionId(), assertInstanceOf(SyncCacheStatus.class, a.sent.getFirst()).sessionId());
	}

	@Test
	void freshAndCachedFileInspectionReturnTheSameMetadataWithoutReadingClientStateOnTheWriter()
		throws Exception {
		SyncManifest manifest = manifest();
		publish(a, manifest);
		var results = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		bridge.inspectExecutionFiles(results::add);
		drainWriterOnAnotherThread();
		assertTrue(results.isEmpty());
		drain(client);
		var fresh = results.getFirst().orElseThrow();
		assertEquals(manifest.sessionId(), fresh.session());
		assertEquals(manifest.runtimeArtifact().name(), fresh.runtimeArtifact());
		assertEquals(ARTIFACT.length, fresh.artifactBytes());

		bridge.disconnect(a.listener);
		join(b);
		bridge.acceptFrom(b.sender, manifest.sessionId());
		bridge.onManifest(b.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		assertTrue(assertInstanceOf(SyncCacheStatus.class, b.sent.getLast()).cached());
		bridge.inspectExecutionFiles(results::add);
		drainWriterOnAnotherThread();
		drain(client);
		assertEquals(fresh, results.getLast().orElseThrow());
	}

	@Test
	void withheldInspectionCannotReachAReplacementListenerWithTheSameSession() throws Exception {
		SyncManifest manifest = manifest();
		publish(a, manifest);
		var results = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		bridge.inspectExecutionFiles(results::add);
		drainWriterOnAnotherThread();
		assertEquals(1, client.size());
		FutureTask<Void> retired = new FutureTask<>(() -> { bridge.disconnect(a.listener); return null; });
		Thread.ofVirtual().start(retired);
		retired.get(3, TimeUnit.SECONDS);
		Runnable delayedOld = client.removeFirst();
		join(b);
		bridge.acceptFrom(b.sender, manifest.sessionId());
		bridge.onManifest(b.sender, manifest);
		delayedOld.run();
		assertEquals(List.of(Optional.empty()), results);
		drainWriterOnAnotherThread();
		drain(client);
		bridge.inspectExecutionFiles(results::add);
		drainWriterOnAnotherThread();
		drain(client);
		assertTrue(results.getLast().isPresent());
	}

	@Test
	void inspectionRechecksTheInstalledListenerBeforeItsDeferredDelivery() throws Exception {
		SyncManifest manifest = manifest();
		publish(a, manifest);
		var results = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		bridge.inspectExecutionFiles(results::add);
		drainWriterOnAnotherThread();
		assertEquals(1, client.size());
		a.installedListener = new Object();
		drain(client); // Listener is already stale, even before the cleanup tick.
		assertEquals(List.of(Optional.empty()), results);
		bridge.tick();
	}

	@Test
	void theWorkerReportsWhenItHasNoRoomForAnotherTask() {
		for (int index = 0; index < 256; index++) {
			assertTrue(bridge.submitOffThread(() -> { }));
		}

		assertFalse(bridge.submitOffThread(() -> { }));
	}

	@Test
	void theProgressHeartbeatWaitsForItsWholeWindow() throws Exception {
		SyncManifest manifest = manifest();
		clock.set(2_000_000_000L);
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		// Four seconds since the attempt opened, under the five-second window, so nothing is written yet.
		clock.set(6_000_000_000L);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onPart(a.sender, part(manifest, ARTIFACT));

			assertTrue(log.lines().stream().noneMatch(line -> line.message().startsWith("[sync] attempt progress")),
				log.lines().toString());
		}
	}

	@Test
	void aLongTransferReportsItsProgress() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		// The heartbeat is five seconds of the bridge's clock; nothing is written before that.
		clock.addAndGet(5_000_000_000L);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onPart(a.sender, part(manifest, ARTIFACT));

			// The count is part of the line: one part received reads parts=1, not a decrement.
			assertEquals("INFO", log.only("[sync] attempt progress session=" + manifest.sessionId() + " parts=1"));
		}
	}

	@Test
	void aRecordedRevisionIsReportedOnceAndThenLeftAlone() throws Exception {
		SyncManifest manifest = manifest();
		CoWorldLog.configure("debug");
		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.record(manifest, "example.org", 4096);
			assertEquals("INFO", log.only("[cache] recorded revision"));

			bridge.record(manifest, "example.org", 4096);
			assertEquals("INFO", log.only("[cache] record already names revision"));
		} finally {
			CoWorldLog.configure("info");
		}
	}

	@Test
	void theIdleTimeoutEndsAnAttemptExactlyAtItsDeadline() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		clock.set(SyncAdmission.IDLE_TIMEOUT_NANOS);
		bridge.tick();

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onPart(a.sender, part(manifest, ARTIFACT));

			// At exactly the deadline the attempt is gone, so the part is dropped with a line.
			assertEquals("WARN", log.only("[sync] part without an open attempt"));
		}
	}

	@Test
	void aPublishedRevisionReachesTheAcceptedRevisionListener() throws Exception {
		SyncManifest manifest = manifest();
		var accepted = new ArrayList<SyncManifest>();
		bridge.onAcceptedRevision(accepted::add);

		publish(a, manifest);
		drain(io);

		assertEquals(List.of(manifest), accepted);
	}

	@Test
	void aRepeatedAcceptForTheSameSessionKeepsTheAttemptWithALine() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.acceptFrom(a.sender, manifest.sessionId());

			assertEquals("WARN", log.only("[sync] repeated Accept"));
		}
	}

	@Test
	void aManifestForAnUnacceptedSessionIsRefusedWithALine() throws Exception {
		SyncManifest manifest = manifest();
		join(a);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onManifest(a.sender, manifest);

			assertEquals("WARN", log.only("[sync] manifest for an unaccepted session"));
		}
	}

	@Test
	void aHelloForAReplacedListenerIsDroppedWithALine() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.disconnect(a.listener);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.sendJoinPayload(a.listener, part(manifest, ARTIFACT));

			assertEquals("INFO", log.only("[handshake] hello dropped"));
		}
	}

	@Test
	void aCacheRootThatCannotBeResolvedIsNotDeclaredWithALine() {
		var broken = new ClientSyncBridge(new SyncAttempt.WriteQueue(io::add, 256), () -> {
			throw new IllegalStateException("no game directory");
		}, clock::get);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			assertNull(broken.declaredCache("example.org"));

			assertEquals("WARN", log.only("[cache] declared cache unavailable"));
		}
	}

	@Test
	void anAllowanceThatCannotReadTheCacheIsRefusedWithALine() throws Exception {
		Path blocker = Files.writeString(cache.resolve("blocker"), "x");
		var offer = new ClientSyncBridge.Offer(new byte[32], 0, UUID.randomUUID(), UUID.randomUUID());

		try (var log = CapturedLog.attach("CoWorldClient")) {
			assertThrows(IllegalStateException.class,
				() -> bridge.newAllowance(cache, blocker.resolve("child"), 4096, offer));

			assertEquals("WARN", log.only("[sync] cache usage unavailable"));
		}
	}

	@Test
	void aRecordThatCannotBeWrittenIsReported() throws Exception {
		SyncManifest manifest = manifest();
		Path world = Files.createDirectories(CacheDirectoryManager.directory(cache, manifest.serverUuid(),
			manifest.worldUuid()));
		// The pending file's name is taken by a directory, so opening it for writing fails.
		Files.createDirectories(world.resolve(ManifestValidator.PENDING));

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.record(manifest, "example.org", 4096);

			assertEquals("WARN", log.only("[cache] metadata write failed"));
		}
	}

	@Test
	void theJoinPayloadGoesOutOnTheBoundPlayConnection() throws Exception {
		SyncManifest manifest = manifest();
		join(a);

		bridge.sendJoinPayload(a.listener, part(manifest, ARTIFACT));

		assertEquals(1, a.sent.size());
	}

	@Test
	void theCacheRootIsTheOneTheBridgeWasBuiltWith() {
		assertEquals(cache, bridge.cacheRoot());
	}

	@Test
	void anInspectionWithheldPastItsSessionReportsNothing() throws Exception {
		SyncManifest manifest = manifest();
		publish(a, manifest);
		var results = new ArrayList<Optional<ExecutionFileInspection.Details>>();
		bridge.inspectExecutionFiles(results::add);
		// The inspection builds its details on the write thread and reports on the client thread; clearing the
		// session in between retires the retention the report is checked against.
		drainWriterOnAnotherThread();
		bridge.disconnect(a.listener);
		drain(client);

		// A report still arrives, but it carries nothing: the retention was retired before it was built.
		assertTrue(results.stream().allMatch(Optional::isEmpty), results.toString());
	}

	@Test
	void aLoggedIdentityIsZeroForNothingAndTheIdentityOtherwise() {
		Object live = new Object();

		assertEquals(0, ClientSyncBridge.identityOrZero(null));
		assertEquals(System.identityHashCode(live), ClientSyncBridge.identityOrZero(live));
	}

	@Test
	void aCachedRevisionIsRecordedForTheNextJoin() throws Exception {
		SyncManifest manifest = manifest();
		publish(a, manifest);
		// The publish's own record job is queued after the part's answer, so it needs one more drain.
		drain(io);
		drain(client);
		Path world = CacheDirectoryManager.directory(cache, manifest.serverUuid(), manifest.worldUuid());
		// The revision is complete but its record is gone, so the answer this session gets is the cached one and the
		// publish it triggers is the only thing that can put the record back.
		Files.delete(world.resolve(CachePublisher.RECORD));

		Link next = new Link();
		join(next);
		bridge.acceptFrom(next.sender, manifest.sessionId());
		bridge.onManifest(next.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		// The cached answer queues the record from inside the open job, so the record needs a drain of its own.
		drain(io);

		assertTrue(assertInstanceOf(SyncCacheStatus.class, next.sent.getFirst()).cached());
		assertTrue(Files.exists(world.resolve(CachePublisher.RECORD)));
		assertNotNull(bridge.declaredCache("test.example"));
	}

	@Test
	void aSessionInsideTheIdleTimeoutKeepsItsAttempt() throws Exception {
		SyncManifest manifest = manifest();
		clock.set(SyncAdmission.IDLE_TIMEOUT_NANOS);
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		// Half the idle timeout after the manifest stamped its progress: the attempt is still live, so a second
		// manifest meets the open attempt instead of the session having been cleared underneath it.
		clock.set(SyncAdmission.IDLE_TIMEOUT_NANOS + SyncAdmission.IDLE_TIMEOUT_NANOS / 2);

		bridge.tick();

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onManifest(a.sender, manifest);
			assertEquals("WARN", log.only("[sync] manifest while an attempt is open"));
		}
	}

	@Test
	void anAcceptedSessionWithoutAnAttemptIsClearedOnTheNextTick() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		// A session accepted but never offered a manifest: there is no attempt to keep alive, so the idle timeout
		// still ends it.
		clock.set(SyncAdmission.IDLE_TIMEOUT_NANOS);

		bridge.tick();

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onManifest(a.sender, manifest);
			assertEquals("WARN", log.only("[sync] manifest for an unaccepted session"));
		}
	}

	@Test
	void aSessionPastTheIdleTimeoutIsClearedOnTheNextTick() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		clock.set(SyncAdmission.IDLE_TIMEOUT_NANOS);

		bridge.tick();

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onManifest(a.sender, manifest);
			assertEquals("WARN", log.only("[sync] manifest for an unaccepted session"));
		}
	}

	@Test
	void anInspectionWithoutAnAttemptReportsNothing() {
		var seen = new ArrayList<Optional<ExecutionFileInspection.Details>>();

		bridge.inspectExecutionFiles(seen::add);

		assertEquals(List.of(Optional.empty()), seen);
	}

	@Test
	void aManifestWhileAnAttemptIsOpenIsIgnoredWithALine() throws Exception {
		SyncManifest manifest = manifest();
		join(a);
		bridge.acceptFrom(a.sender, manifest.sessionId());
		bridge.onManifest(a.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onManifest(a.sender, manifest);

			assertEquals("WARN", log.only("[sync] manifest while an attempt is open"));
		}
	}

	@Test
	void anAdmissionRejectionIsReportedAndAnAcceptanceIsNot() {
		SyncAdmissionResult rejected = new SyncAdmissionResult(UUID.randomUUID(), new byte[32], false,
			SyncPackets.REJECT_HASH_MISMATCH);
		SyncAdmissionResult accepted = new SyncAdmissionResult(UUID.randomUUID(), new byte[32], true, 0);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onAdmissionRejected(rejected);
			bridge.onAdmissionRejected(accepted);

			// One line for the rejection, none for the acceptance: an admitted join is the normal case.
			assertTrue(log.has("WARN", "[sync] admission rejected reason=" + SyncPackets.REJECT_HASH_MISMATCH));
			assertEquals(1, log.lines().size());
		}
	}

	@Test
	void aManifestWithoutALiveSenderIsDroppedWithALine() throws Exception {
		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onManifest(new Object(), manifest());

			assertEquals("WARN", log.only("[sync] manifest dropped reason=no live sender"));
		}
	}

	@Test
	void aPartWithoutAnOpenAttemptIsDroppedWithALine() throws Exception {
		SyncManifest manifest = manifest();
		join(a);

		try (var log = CapturedLog.attach("CoWorldClient")) {
			bridge.onPart(a.sender, part(manifest, ARTIFACT));

			assertEquals("WARN", log.only("[sync] part without an open attempt"));
		}
	}

	private void publish(Link link, SyncManifest manifest) throws Exception {
		join(link);
		bridge.acceptFrom(link.sender, manifest.sessionId());
		bridge.onManifest(link.sender, manifest);
		drainWriterOnAnotherThread();
		drain(client);
		bridge.onPart(link.sender, part(manifest, ARTIFACT));
		drainWriterOnAnotherThread();
		drain(client);
		assertTrue(assertInstanceOf(SyncAdmissionResult.class, link.sent.getLast()).accepted());
	}

	private void drainWriterOnAnotherThread() throws Exception {
		FutureTask<Void> drained = new FutureTask<>(() -> { drain(io); return null; });
		Thread.ofVirtual().start(drained);
		drained.get(3, TimeUnit.SECONDS);
	}

	private void join(Link link) {
		bridge.initialize(link.listener);
		assertTrue(bind(link));
	}

	private boolean bind(Link link) {
		return bindOutcome(link) == ClientSyncBridge.JoinOutcome.BOUND;
	}

	private ClientSyncBridge.JoinOutcome bindOutcome(Link link) {
		return bridge.bind(link.listener, link.sender, link::live, link.sent::add, client::add, 1_000,
			"test.example");
	}

	private CachePublisher publisher(SyncManifest manifest) throws java.io.IOException {
		return new CachePublisher(cache.resolve(manifest.serverUuid().toString()).resolve(manifest.worldUuid().toString()));
	}

	private static SyncManifest manifest() throws Exception {
		return new SyncManifest(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "1.0.0", "26.3", 1, 1,
			ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
			new RuntimeArtifact(ARTIFACT_NAME, ARTIFACT.length, MessageDigest.getInstance("SHA-256").digest(ARTIFACT)),
			List.of());
	}

	private static SyncFilePart part(SyncManifest manifest, byte[] data) {
		return new SyncFilePart(manifest.sessionId(), manifest.revisionId(), 0, 0, data.length, data);
	}

	private static void drain(ArrayDeque<Runnable> queue) {
		for (Runnable task; (task = queue.poll()) != null;) task.run();
	}

	private static final class Link {
		private final Thread clientThread = Thread.currentThread();
		private final Object listener = new Object();
		private final Object sender = new Object();
		private final List<CustomPacketPayload> sent = new ArrayList<>();
		private Object installedListener = listener;
		private boolean ambientCurrent = true;
		private boolean connected = true;

		private boolean live() {
			assertSame(clientThread, Thread.currentThread());
			return ambientCurrent && installedListener == listener && connected;
		}
	}
}
