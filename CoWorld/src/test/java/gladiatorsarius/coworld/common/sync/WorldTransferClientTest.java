package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTransferClientTest {
	@TempDir
	Path temp;

	private static byte[] revision() {
		byte[] bytes = new byte[32];
		Arrays.fill(bytes, (byte) 8);
		return bytes;
	}

	private static byte[] content(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

	private static WorldManifestEntry entry(int rootKind, String path, String text) throws Exception {
		byte[] data = content(text);
		return new WorldManifestEntry(rootKind, path, data.length,
			MessageDigest.getInstance("SHA-256").digest(data));
	}

	private static WorldManifest manifest(WorldManifestEntry... entries) {
		long total = 0;
		for (WorldManifestEntry entry : entries) {
			total += entry.storedLength();
		}
		return new WorldManifest(List.of(entries), List.of(), total);
	}

	@Test
	void theHaveListIsWhatTheChildsLevelDirectoryAlreadyHolds() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry pack = entry(WorldRoot.DATAPACKS, "pack.zip", "pack");
		WorldManifest manifest = manifest(level, pack);
		Path existing = Files.createDirectories(temp.resolve("existing"));
		Files.write(existing.resolve("level.dat"), content("level"));
		var client = new WorldTransferClient(manifest, revision(), temp.resolve("staging"));

		WorldHave have = client.haveList(existing);

		assertArrayEquals(new int[] {0}, have.entryIndexes(),
			"the entry whose bytes are already there is not asked for again");
		assertEquals(5L, have.heldBytes()[0],
			"a held entry is named with all of its bytes, which is what makes it held");
	}

	@Test
	void aTransferWithNothingHeldAsksForEveryNonEmptyEntry() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry empty = entry(WorldRoot.WORLD, "empty.dat", "");
		var client = new WorldTransferClient(manifest(level, empty), revision(), temp.resolve("staging"));

		assertArrayEquals(new int[] {0}, client.missing());
		assertFalse(client.complete());
	}

	@Test
	void everyPartThenVerifyThenInstallPutsTheWorldInTheLevelDirectory() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry player = entry(WorldRoot.PLAYERS, "player.dat", "player");
		WorldManifest manifest = manifest(level, player);
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest, revision(), temp.resolve("staging"));

		client.accept(0, 0L, content("level"));
		client.accept(1, 0L, content("player"));

		assertTrue(client.complete());
		assertTrue(client.install(levelDirectory));
		assertTrue(client.installed());
		assertEquals("level", Files.readString(levelDirectory.resolve("level.dat")));
		assertEquals("player", Files.readString(levelDirectory.resolve("playerdata/player.dat")));
	}

	@Test
	void anEntryThatNeverArrivedCannotBeInstalled() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry player = entry(WorldRoot.PLAYERS, "player.dat", "player");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level, player), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("level"));

		assertThrows(SyncFailure.class, () -> client.install(levelDirectory));
		assertFalse(client.installed());
		assertFalse(Files.exists(levelDirectory), "nothing is written when the transfer is incomplete");
	}

	@Test
	void bytesThatDoNotMatchTheHashAreRefusedBeforeAnythingIsInstalled() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("LEVEL"));

		assertTrue(client.complete());
		assertThrows(SyncFailure.class, () -> client.install(levelDirectory));
		assertFalse(client.installed());
		assertFalse(Files.exists(levelDirectory));
	}

	@Test
	void aLevelDirectoryThatHoldsNothingOfThisRevisionIsReplaced() throws Exception {
		// The client answered that it holds nothing and the whole world arrived, so there is nothing to complete and
		// nothing to refuse: the directory is a copy this server can send again, and the launch would otherwise be
		// refused on it forever.
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		Files.writeString(levelDirectory.resolve("leftover.dat"), "leftover", StandardCharsets.UTF_8);
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("level"));

		assertTrue(client.install(levelDirectory));
		assertTrue(client.installed());
		assertTrue(client.replacedLevelDirectory());
		assertEquals("level", Files.readString(levelDirectory.resolve("level.dat")));
		assertFalse(Files.exists(levelDirectory.resolve("leftover.dat")),
			"nothing of the world that was there is merged into this one");
	}

	@Test
	void aDirectoryThatWasAlreadyEmptyIsNotCountedAsReplaced() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("level"));

		assertTrue(client.install(levelDirectory));
		assertFalse(client.replacedLevelDirectory());
	}

	@Test
	void aPartAfterTheInstallIsRefused() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("level"));
		client.install(levelDirectory);

		assertThrows(SyncFailure.class, () -> client.accept(0, 0L, content("level")));
	}

	@Test
	void aWorldTheClientAlreadyHoldsNeedsNoTransferAndNoInstall() throws Exception {
		// Every entry is already in the level directory and verified by hash, so there is nothing to receive and
		// nothing to write: the child would run exactly this world.
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		Files.write(levelDirectory.resolve("level.dat"), content("level"));
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));

		assertFalse(client.started());
		assertTrue(client.install(levelDirectory));
		assertTrue(client.installed());
		assertEquals("level", Files.readString(levelDirectory.resolve("level.dat")));
	}

	@Test
	void aClientThatHoldsNothingInstallsNothingUntilTheWorldArrives() throws Exception {
		// The recovery is for a transfer that holds the whole world: a directory holding another world is only
		// replaceable once the bytes that replace it are here, so an install with nothing staged is still refused.
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		Files.writeString(levelDirectory.resolve("level.dat"), "another world", StandardCharsets.UTF_8);
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));

		assertFalse(client.installed());
		assertThrows(SyncFailure.class, () -> client.install(levelDirectory));
		assertEquals("another world", Files.readString(levelDirectory.resolve("level.dat")),
			"a refused install leaves the directory it could not replace alone");
	}

	@Test
	void aResumedEntryStartsWhereTheBytesAlreadyArrived() throws Exception {
		// One answer to a have-list carries a bounded number of bytes, so an entry larger than that bound arrives in
		// pieces. The second piece names the offset the first one ended at, which is what the receiver requires.
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level and more");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));

		client.accept(0, 0L, content("level"));
		assertFalse(client.complete());
		assertArrayEquals(new int[] {0}, client.haveNow().entryIndexes(),
			"an entry that arrived in part is named again, so the rest is what travels");
		assertEquals(5L, client.haveNow().heldBytes()[0]);
		assertArrayEquals(new int[] {0}, client.missing());

		client.accept(0, 5L, content(" and more"));

		assertTrue(client.complete());
		assertTrue(client.install(levelDirectory));
		assertEquals("level and more", Files.readString(levelDirectory.resolve("level.dat")));
	}

	@Test
	void theStagingDirectoryIsEmptiedByASuccessfulInstall() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path staging = temp.resolve("staging");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), staging);
		client.accept(0, 0L, content("level"));

		client.install(levelDirectory);

		assertFalse(Files.exists(staging.resolve("level.dat")), "the installed copy is not kept a second time");
	}

	@Test
	void anEmptyEntryIsCreatedWithoutAPart() throws Exception {
		WorldManifestEntry empty = entry(WorldRoot.STATISTICS, "player.json", "");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(empty), revision(), temp.resolve("staging"));

		assertArrayEquals(new int[0], client.missing());
		assertTrue(client.install(levelDirectory));
		assertEquals(0L, Files.size(levelDirectory.resolve("stats/player.json")));
	}

	@Test
	void theClientHandsBackTheManifestAndRevisionItWasBuiltWith() throws Exception {
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", "level"));
		var client = new WorldTransferClient(manifest, revision(), temp.resolve("staging"));

		assertEquals(manifest, client.manifest());
		assertArrayEquals(revision(), client.revisionId());
	}

	@Test
	void theAnswerIsRecordedOnTheClientSoTheInstallDoesNotWaitForIt() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry pack = entry(WorldRoot.DATAPACKS, "pack.zip", "pack");
		Path existing = Files.createDirectories(temp.resolve("existing"));
		Files.write(existing.resolve("level.dat"), content("level"));
		var client = new WorldTransferClient(manifest(level, pack), revision(), temp.resolve("staging"));

		client.haveList(existing);

		assertTrue(client.isHeld(0), "the entry the answer named is held by this client from now on");
		assertFalse(client.isHeld(1));
	}

	@Test
	void anAnswerThatArrivesAfterPartsStartDoesNotChangeWhatIsHeld() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("le"));
		assertTrue(client.started());

		client.reuse(new WorldHave(new int[] {0}, new long[] {5L}));

		assertFalse(client.isHeld(0), "the transfer is under way, so the late answer changes nothing");
	}

	@Test
	void aTransferThatCannotFitIsRefusedBeforeAnyPartIsTaken() throws Exception {
		WorldManifestEntry big = new WorldManifestEntry(WorldRoot.WORLD, "big.dat", 1L << 40,
			MessageDigest.getInstance("SHA-256").digest(content("x")));
		var client = new WorldTransferClient(manifest(big), revision(), temp.resolve("staging"));
		client.reuse(new WorldHave(new int[] {0}, new long[] {1L << 39}));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> client.accept(0, 1L << 39, content("x")));

		assertTrue(failure.getMessage().contains("549755813888"),
			"the missing half of the entry is what has to fit, not the whole entry: " + failure.getMessage());
		assertFalse(client.started());
	}

	@Test
	void installingATransferThatIsAlreadyInstalledSucceedsQuietly() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("level"));

		assertTrue(client.install(levelDirectory));
		assertTrue(client.install(levelDirectory), "a second install is the same answer, not a failure");
		assertEquals("level", Files.readString(levelDirectory.resolve("level.dat")));
	}

	@Test
	void aLevelDirectoryThatDoesNotExistYetIsNotAReplacement() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"));
		client.accept(0, 0L, content("level"));

		assertTrue(client.install(levelDirectory));

		assertFalse(client.replacedLevelDirectory(), "there was nothing there to replace");
	}
}
