package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;
import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.rejoin.CacheCompatibilityValidator;
import java.security.MessageDigest;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerSyncCoordinatorTest {
	private static final SyncIdentity IDENTITY = new SyncIdentity(
		UUID.fromString("00000000-0000-4000-8000-000000000071"),
		UUID.fromString("00000000-0000-4000-8000-000000000072"));
	/** One unit a claim would rank, which is all the readiness question is asked about here. */
	private static final TransferUnit UNIT = new TransferUnit(Identifier.parse("minecraft:overworld"),
		Set.of(new ChunkPos(0, 0)));
	private static final byte[] HASH = new byte[32];

	@Test
	void aReusedCacheIsStillOwedItsManifest() {
		// The client publishes a revision only from an admission it completed, and the child's launch hangs off that
		// publish. A reuse that ended the session with no message left the client waiting for a manifest that never
		// came - no record, no accepted revision, no child - so the answer is owed whether or not anything transfers.
		assertTrue(ServerSyncCoordinator.owedManifest(true, false), "a reused cache still has to be answered");
		assertFalse(ServerSyncCoordinator.owedManifest(true, true), "a session already answered is not answered twice");
		assertTrue(ServerSyncCoordinator.owedManifest(false, false), "an ordinary transfer opens with its manifest");
		assertFalse(ServerSyncCoordinator.owedManifest(false, true), "an answered transfer is not offered again");
	}

	@Test
	void onlyAReusedCacheThatWasAnsweredIsFinishedForTheTick() {
		// The tick guard is where a reused cache and a transfer part ways: a transfer that has sent its manifest still
		// has its parts to hand over, so a guard that stopped every answered session stopped every transfer with it.
		assertTrue(ServerSyncCoordinator.finishedForThisTick(true, true), "an answered reused cache has nothing left");
		assertFalse(ServerSyncCoordinator.finishedForThisTick(true, false), "a reused cache is owed its manifest first");
		assertFalse(ServerSyncCoordinator.finishedForThisTick(false, true),
			"a transfer that sent its manifest still has parts to send");
		assertFalse(ServerSyncCoordinator.finishedForThisTick(false, false), "a transfer starts with its manifest");
	}

	@Test
	void aSessionAdmittedFromCacheIsReadyForAClaim() {
		assertTrue(ServerSyncCoordinator.readyForClaim(true, null, false, false, false),
			"a verified hit has nothing to send and nothing to wait for, so a claim can see it caught up");
	}

	@Test
	void aSessionWithNoAdmissionIsNotReadyForAClaim() {
		assertFalse(ServerSyncCoordinator.readyForClaim(false, null, true, false, true),
			"no admission and no verified hit means the execution files were never established");
	}

	@Test
	void aSessionWithWorkLeftIsNotReadyForAClaim() {
		assertFalse(ServerSyncCoordinator.readyForClaim(false, null, false, true, false),
			"a read in flight is not caught up");
	}

	@Test
	void acceptsADeclaredRevisionThisServerWouldSend() throws Exception {
		SyncManifest manifest = manifest(5);

		assertTrue(ServerSyncCoordinator.reuseDecision(declaration(5), IDENTITY, "0.106.0-alpha", "26.3",
			manifest).reusable());
	}

	@Test
	void refusesADeclaredRevisionWithAnotherEntryLength() throws Exception {
		SyncManifest manifest = manifest(5);

		assertEquals(CacheCompatibilityValidator.Reason.OTHER_CONTENT,
			ServerSyncCoordinator.reuseDecision(declaration(6), IDENTITY, "0.106.0-alpha", "26.3",
				manifest).reason());
	}

	@Test
	void refusesADeclarationForAnotherWorld() throws Exception {
		SyncManifest manifest = manifest(5);
		CacheDeclaration other = new CacheDeclaration(IDENTITY.serverId(), UUID.randomUUID(),
			"0.106.0-alpha", "26.3", ProtocolVersion.CACHE_FORMAT_VERSION, ChunkSnapshotCapture.HASH_FORMAT, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
			List.of(new ManifestEntry(1, "a.jar", 5, HASH)));

		assertEquals(CacheCompatibilityValidator.Reason.OTHER_WORLD,
			ServerSyncCoordinator.reuseDecision(other, IDENTITY, "0.106.0-alpha", "26.3", manifest).reason());
	}

	@Test
	void findsASessionByIdWithoutWalkingEveryLiveSession() {
		var index = new ServerSyncCoordinator.SessionIndex<String>();
		UUID sessionId = UUID.fromString("00000000-0000-4000-8000-0000000000a1");
		index.bind(sessionId, "live");

		assertEquals("live", index.get(sessionId));
		assertNull(index.get(UUID.fromString("00000000-0000-4000-8000-0000000000a2")));
		assertNull(index.get(null));
	}

	@Test
	void aClosingSessionDoesNotDropTheSessionThatTookItsId() {
		var index = new ServerSyncCoordinator.SessionIndex<String>();
		UUID sessionId = UUID.fromString("00000000-0000-4000-8000-0000000000b1");
		index.bind(sessionId, "replaced");
		index.bind(sessionId, "current");

		index.unbind(sessionId, "replaced");

		assertEquals("current", index.get(sessionId));
	}

	@Test
	void forgetsASessionWhenItIsTheOneBound() {
		var index = new ServerSyncCoordinator.SessionIndex<String>();
		UUID sessionId = UUID.fromString("00000000-0000-4000-8000-0000000000c1");
		index.bind(sessionId, "only");

		index.unbind(sessionId, "only");

		assertNull(index.get(sessionId));
	}

	@Test
	void selectsAbsoluteRootsWhenTheDedicatedInstallPathIsRelative(@TempDir Path install) throws Exception {
		Path mods = Files.createDirectory(install.resolve("mods"));
		Path config = Files.createDirectory(install.resolve("config"));
		Path versions = Files.createDirectory(install.resolve("versions"));
		Path libraries = Files.createDirectory(install.resolve("libraries"));
		Path relative = Path.of("").toAbsolutePath().relativize(install);

		assertEquals(List.of(new ExecutionRoot(ExecutionRoot.MODS, mods),
			new ExecutionRoot(ExecutionRoot.CONFIG, config),
			new ExecutionRoot(ExecutionRoot.VERSIONS, versions),
			new ExecutionRoot(ExecutionRoot.LIBRARIES, libraries)),
			ServerSyncCoordinator.executionRoots(relative));
	}

	@Test
	void selectsTheRootsADedicatedInstallHasAndSkipsTheLauncherOne(@TempDir Path install) throws Exception {
		Path mods = Files.createDirectory(install.resolve("mods"));
		Path config = Files.createDirectory(install.resolve("config"));
		Path libraries = Files.createDirectory(install.resolve("libraries"));

		assertEquals(List.of(new ExecutionRoot(ExecutionRoot.MODS, mods),
			new ExecutionRoot(ExecutionRoot.CONFIG, config),
			new ExecutionRoot(ExecutionRoot.LIBRARIES, libraries)),
			ServerSyncCoordinator.executionRoots(install));
	}

	@Test
	void selectsTheModsRootAloneWhenTheInstallationHasNothingElse(@TempDir Path install) throws Exception {
		Path mods = Files.createDirectory(install.resolve("mods"));

		assertEquals(List.of(new ExecutionRoot(ExecutionRoot.MODS, mods)),
			ServerSyncCoordinator.executionRoots(install));
	}

	@Test
	void refusesAnInstallationWithoutAModsRoot(@TempDir Path install) throws Exception {
		Files.createDirectory(install.resolve("config"));
		Files.createDirectory(install.resolve("libraries"));

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> ServerSyncCoordinator.executionRoots(install));

		assertTrue(failure.getMessage().contains("mods root"), failure.getMessage());
	}

	private static SyncManifest manifest(int bytes) throws Exception {
		byte[] artifact = MessageDigest.getInstance("SHA-256").digest(new byte[] {1, 2, 3});
		return new SyncManifest(UUID.randomUUID(), IDENTITY.serverId(), IDENTITY.worldId(), "0.106.0-alpha",
			"26.3", ProtocolVersion.CACHE_FORMAT_VERSION, ChunkSnapshotCapture.HASH_FORMAT, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
			new RuntimeArtifact("server.jar", 3, artifact),
			List.of(new ManifestEntry(1, "a.jar", bytes, HASH)));
	}

	private static CacheDeclaration declaration(int bytes) {
		return new CacheDeclaration(IDENTITY.serverId(), IDENTITY.worldId(), "0.106.0-alpha", "26.3",
			ProtocolVersion.CACHE_FORMAT_VERSION, ChunkSnapshotCapture.HASH_FORMAT, ProtocolVersion.V1_SCHEMA_ID, ProtocolVersion.V1_SCHEMA_VERSION,
			List.of(new ManifestEntry(1, "a.jar", bytes, HASH)));
	}

	@Test
	void aSessionIsFoundByItsIdUntilItCloses() {
		var coordinator = new ServerSyncCoordinator();
		UUID sessionId = new UUID(0, 501);
		try {
			var session = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);

			coordinator.bindSession(session);
			assertSame(session, coordinator.sessionById(sessionId), "a started session is found by its id");

			coordinator.close(session);

			assertNull(coordinator.sessionById(sessionId), "a closed session is not found, so the index cannot grow");
		} finally {
			coordinator.stop();
		}
	}

	@Test
	void theCoordinatorKeepsTheSessionThatTookTheId() {
		var coordinator = new ServerSyncCoordinator();
		UUID sessionId = new UUID(0, 502);
		try {
			var first = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);
			var second = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);
			coordinator.bindSession(first);
			coordinator.bindSession(second);

			coordinator.unbindSession(first);

			assertSame(second, coordinator.sessionById(sessionId), "the session that took the id stays bound");
		} finally {
			coordinator.stop();
		}
	}

	/**
	 * The chain's own blocker: the client joined with a cache this server verified, so the admission ended without a
	 * transfer. The claim round asks the coordinator whether that session is caught up, and a session that closed on
	 * its way out of the admission answers "no" forever - so nothing is ever offered to it and the chain stops with a
	 * child that owns nothing.
	 */
	@Test
	void anAdmissionThatEndedFromItsCacheReadsAsCaughtUp() {
		var coordinator = new ServerSyncCoordinator();
		UUID sessionId = new UUID(0, 503);
		try {
			var session = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);
			coordinator.bindSession(session);

			assertFalse(coordinator.caughtUp(sessionId, UNIT), "an admission still running is not caught up");
			assertTrue(coordinator.admissionPending(session), "an admission still running holds a capture back");

			coordinator.admit(session);

			assertTrue(coordinator.caughtUp(sessionId, UNIT),
				"a cache the server verified admits the session, so a claim may rank it");
			assertFalse(coordinator.admissionPending(session),
				"an admitted session no longer holds a capture back");
		} finally {
			coordinator.stop();
		}
	}

	/** The transfer path ends the same way, so the two ends cannot disagree about readiness. */
	@Test
	void anAdmissionThatEndedFromATransferReadsAsCaughtUp() {
		var coordinator = new ServerSyncCoordinator();
		UUID sessionId = new UUID(0, 504);
		try {
			var session = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);
			coordinator.bindSession(session);

			coordinator.admit(session);

			assertTrue(coordinator.caughtUp(sessionId, UNIT), "a transfer the server sent admits the session");
		} finally {
			coordinator.stop();
		}
	}

	/**
	 * The round line has to be able to say where a candidate's admission stands, because a session that is not
	 * admitted is not ranked and the round then reserves nothing.
	 */
	@Test
	void thePhaseOfASessionSaysWhereItsAdmissionStands() {
		var coordinator = new ServerSyncCoordinator();
		UUID sessionId = new UUID(0, 506);
		try {
			assertEquals("none", coordinator.phaseOf(sessionId), "an id the index does not hold has no admission");

			var session = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);
			coordinator.bindSession(session);
			assertEquals("preparing", coordinator.phaseOf(sessionId),
				"a session whose manifest is still being built is preparing");

			coordinator.admit(session);
			assertEquals("ended", coordinator.phaseOf(sessionId), "an admitted session has ended its admission");

			coordinator.close(session);
			assertEquals("none", coordinator.phaseOf(sessionId), "a closed session is unbound, so it has none");
		} finally {
			coordinator.stop();
		}
	}

	/** A session that is gone owns nothing, however its admission ended. */
	@Test
	void aSessionThatLeftIsNeverCaughtUp() {
		var coordinator = new ServerSyncCoordinator();
		UUID sessionId = new UUID(0, 505);
		try {
			var session = ServerSyncCoordinator.detachedSession(sessionId, 1024L, 32);
			coordinator.bindSession(session);
			coordinator.admit(session);

			coordinator.close(session);

			assertFalse(coordinator.caughtUp(sessionId, UNIT), "a closed session is not found, so it is not caught up");
		} finally {
			coordinator.stop();
		}
	}
}
