package gladiatorsarius.coworld.client.sync;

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
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.CacheUseIndex;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.ExecutionFileInspection;
import gladiatorsarius.coworld.common.sync.SyncAdmission;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncAttempt;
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
		publish(a, manifest);
		drain(io);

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
		assertNull(bridge.declaredCache("test.example"));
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
	void makeRoomLeavesAdmissionAloneWhenTheCacheCannotBeRanked() throws Exception {
		Path notADirectory = Files.write(cache.resolve("unusable"), new byte[0]);
		SyncManifest manifest = manifest();

		assertDoesNotThrow(() -> bridge.makeRoom(notADirectory, 500, new ClientSyncBridge.Offer(
			new byte[32], 300, UUID.randomUUID(), UUID.randomUUID())));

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
			"1.0.0", "26.3", 1, 1, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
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
