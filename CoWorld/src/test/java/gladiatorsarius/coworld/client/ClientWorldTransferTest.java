package gladiatorsarius.coworld.client;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldLaunchGate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientWorldTransferTest {
	private static final UUID SESSION = new UUID(0L, 31L);
	private static final UUID SERVER = new UUID(0L, 32L);
	private static final UUID WORLD = new UUID(0L, 33L);

	@TempDir
	Path temp;

	private static byte[] content(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static SyncPackets.WorldManifestEntry wireEntry(int rootKind, String path, String text)
		throws Exception {
		byte[] data = content(text);
		return new SyncPackets.WorldManifestEntry(rootKind, path, data.length,
			MessageDigest.getInstance("SHA-256").digest(data));
	}

	private static SyncPackets.WorldManifest manifest(long generation, String... pathsAndTexts) throws Exception {
		var entries = new java.util.ArrayList<gladiatorsarius.coworld.common.sync.WorldManifestEntry>();
		long total = 0;
		for (int i = 0; i < pathsAndTexts.length; i += 2) {
			byte[] data = content(pathsAndTexts[i + 1]);
			int rootKind = pathsAndTexts[i].contains("pack") ? 6 : 5;
			entries.add(new gladiatorsarius.coworld.common.sync.WorldManifestEntry(rootKind, pathsAndTexts[i],
				data.length, MessageDigest.getInstance("SHA-256").digest(data)));
			total += data.length;
		}
		var captured = new gladiatorsarius.coworld.common.sync.WorldManifest(entries, List.of(), total);
		return gladiatorsarius.coworld.common.sync.WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD,
			generation);
	}

	private static byte[] otherRevision(long generation, String path, String text) throws Exception {
		return manifest(generation, path, text).revisionId();
	}

	private byte[] theRevision;
	private byte[] anotherRevision;

	@BeforeEach
	void revisions() throws Exception {
		theRevision = manifest(1L, "level.dat", "level").revisionId();
		anotherRevision = manifest(2L, "level.dat", "level").revisionId();
	}

	private ClientWorldTransfer transfer() {
		return new ClientWorldTransfer(temp.resolve("transfers"));
	}

	@Test
	void noManifestMeansNothingIsKnownAndNothingIsRefused() {
		var state = transfer();

		assertEquals(ClientWorldTransfer.Status.NONE, state.status());
		assertNull(state.manifest());
		assertFalse(state.complete());
		assertFalse(state.installInto(temp.resolve("level")), "there is nothing to install");
	}

	@Test
	void aManifestOpensATransferForItsRevision() throws Exception {
		var state = transfer();
		var manifest = manifest(1L, "level.dat", "level");

		state.onManifest(manifest);

		assertEquals(ClientWorldTransfer.Status.RECEIVING, state.status());
		assertNotNull(state.manifest());
		assertArrayEquals(manifest.revisionId(), state.manifest().revisionId());
		assertArrayEquals(new int[] {0}, state.missing());
	}

	@Test
	void aPartOfTheOfferedRevisionIsTakenAndOneOfAnotherIsNot() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));

		boolean foreign = state.onPart(new SyncPackets.SyncWorldPart(SESSION, anotherRevision, 0, 0L, 5L,
			content("level")));
		boolean ours = state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L,
			content("level")));

		assertFalse(foreign, "a part of another revision must never be written into this transfer");
		assertTrue(ours);
		assertTrue(state.complete());
	}

	@Test
	void everyPartThenInstallPutsTheWorldInTheLevelDirectory() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		Path level = temp.resolve("child").resolve("world");
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("level")));

		assertTrue(state.installInto(level));

		assertEquals(ClientWorldTransfer.Status.INSTALLED, state.status());
		assertEquals("level", Files.readString(level.resolve("level.dat")));
	}

	@Test
	void bytesThatDoNotMatchTheHashRefuseTheTransfer() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		Path level = temp.resolve("child").resolve("world");
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("LEVEL")));

		assertFalse(state.installInto(level));

		assertEquals(ClientWorldTransfer.Status.REFUSED, state.status());
		assertNotNull(state.reason());
		assertFalse(Files.exists(level), "a refused transfer writes no level directory");
	}

	@Test
	void theHaveListIsWhatTheLevelDirectoryAlreadyHolds() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level", "pack.zip", "pack"));
		Path level = Files.createDirectories(temp.resolve("level"));
		Files.write(level.resolve("level.dat"), content("level"));

		assertArrayEquals(new int[] {0}, state.haveList(level).entryIndexes());
	}

	@Test
	void aPartAfterTheInstallIsNotTaken() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		Path level = temp.resolve("child").resolve("world");
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("level")));
		state.installInto(level);

		assertFalse(state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L,
			content("level"))));
	}

	@Test
	void aSecondManifestForTheSameRevisionKeepsTheTransferThatIsRunning() throws Exception {
		var state = transfer();
		var manifest = manifest(1L, "level.dat", "level");
		state.onManifest(manifest);
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("level")));

		state.onManifest(manifest);

		assertTrue(state.complete(), "a repeated manifest must not throw away parts already received");
	}

	@Test
	void aNewerManifestReplacesTheTransfer() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("level")));

		state.onManifest(manifest(2L, "level.dat", "level"));

		assertFalse(state.complete(), "the new revision starts empty, because its parts are not the old ones");
		assertEquals(ClientWorldTransfer.Status.RECEIVING, state.status());
	}

	@Test
	void refusingForAnotherReasonStopsTheLaunch() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));

		state.refuse("the transfer did not finish in time");

		assertEquals(ClientWorldTransfer.Status.REFUSED, state.status());
		assertEquals("the transfer did not finish in time", state.reason());
	}

	@Test
	void clearingForgetsEverythingSoALateLaunchCannotUseIt() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));

		state.clear();

		assertEquals(ClientWorldTransfer.Status.NONE, state.status());
		assertNull(state.manifest());
		assertFalse(state.complete());
	}

	@Test
	void aPartForAManifestThatWasNeverOfferedIsNotTaken() throws Exception {
		var state = transfer();

		assertFalse(state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L,
			content("level"))));
	}

	@Test
	void aPartThatDoesNotBelongWhereItSaysIsRefused() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));

		// The packet itself is well formed - three bytes at offset two of a five-byte entry - so the refusal has to
		// come from the transfer: a part that starts past where the entry's bytes end would leave a hole in staging.
		assertThrows(SyncFailure.class,
			() -> state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 2L, 5L, content("vel"))));
	}

	@Test
	void aFullHaveListLaunchesAtOnceAndWritesNothing() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		Path level = Files.createDirectories(temp.resolve("child"));
		Files.write(level.resolve("level.dat"), content("level"));

		assertArrayEquals(new int[] {0}, state.haveList(level).entryIndexes(),
			"the level directory already holds the entry");

		assertTrue(state.complete(), "a client that holds every entry is owed nothing and must not wait");
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(state.gateStatus(), true, state.complete(), 0, 100));
		assertTrue(state.installInto(level));
		assertEquals(ClientWorldTransfer.Status.INSTALLED, state.status());
	}

	@Test
	void aPartialHaveListIsSentOnlyTheRestAndCompletesTheLevelDirectory() throws Exception {
		var state = transfer();
		var manifest = manifest(1L, "level.dat", "level", "pack.zip", "pack");
		state.onManifest(manifest);
		Path level = Files.createDirectories(temp.resolve("child"));
		Files.write(level.resolve("level.dat"), content("level"));

		assertArrayEquals(new int[] {0}, state.haveList(level).entryIndexes(), "the unchanged entry is reused");
		assertFalse(state.complete(), "the entry that changed is still owed");
		assertArrayEquals(new int[] {1}, state.missing());
		assertEquals(WorldLaunchGate.Decision.WAIT,
			WorldLaunchGate.decide(state.gateStatus(), true, state.complete(), 5, 100));

		// Only the entry the client does not hold travels; the one it holds is never asked for.
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, manifest.revisionId(), 1, 0L, 4L, content("pack")));

		assertTrue(state.complete());
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(state.gateStatus(), true, state.complete(), 0, 100));
		assertTrue(state.installInto(level));
		assertEquals(ClientWorldTransfer.Status.INSTALLED, state.status());
		assertEquals("level", Files.readString(level.resolve("level.dat")),
			"the entry the client held is kept, not rewritten");
		assertEquals("pack", Files.readString(level.resolve("datapacks/pack.zip")),
			"the level directory is completed with the entry that arrived instead of being replaced");
	}

	@Test
	void aRepeatedManifestForAnInstalledRevisionKeepsItInstalled() throws Exception {
		var state = transfer();
		var manifest = manifest(1L, "level.dat", "level");
		state.onManifest(manifest);
		Path level = Files.createDirectories(temp.resolve("child"));
		Files.write(level.resolve("level.dat"), content("level"));
		state.haveList(level);
		state.installInto(level);

		state.onManifest(manifest);

		assertEquals(ClientWorldTransfer.Status.INSTALLED, state.status(),
			"an installed revision does not go back to waiting for a transfer that already finished");
		assertTrue(state.complete());
	}

	@Test
	void aRefusedTransferLeavesNoStagedBytesBehind() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("level")));
		Path staged;
		try (var revisions = Files.list(temp.resolve("transfers"))) {
			staged = revisions.findFirst().orElseThrow();
		}
		assertTrue(Files.exists(staged.resolve("level.dat")), "the part that arrived was written");

		state.refuse("the launch ran out of time");

		assertFalse(Files.exists(staged), "a transfer that will not be installed keeps nothing on disk");
	}

	@Test
	void aFailedInstallKeepsNoStagedBytesBehind() throws Exception {
		var state = transfer();
		state.onManifest(manifest(1L, "level.dat", "level"));
		Path level = temp.resolve("child").resolve("world");
		// The bytes do not match the manifest hash, so the install verifies them and refuses the transfer.
		state.onPart(new SyncPackets.SyncWorldPart(SESSION, theRevision, 0, 0L, 5L, content("LEVEL")));
		Path staged;
		try (var revisions = Files.list(temp.resolve("transfers"))) {
			staged = revisions.findFirst().orElseThrow();
		}
		assertTrue(Files.exists(staged.resolve("level.dat")), "the part that arrived was written");

		assertFalse(state.installInto(level));

		assertEquals(ClientWorldTransfer.Status.REFUSED, state.status());
		assertFalse(Files.exists(staged), "a transfer that cannot be installed keeps nothing on disk");
	}
}
