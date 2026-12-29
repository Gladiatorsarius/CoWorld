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
		var client = new WorldTransferClient(manifest, revision(), temp.resolve("staging"), temp.resolve("level"));

		assertArrayEquals(new int[] {0}, client.haveList(existing),
			"the entry whose bytes are already there is not asked for again");
	}

	@Test
	void aTransferWithNothingHeldAsksForEveryNonEmptyEntry() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry empty = entry(WorldRoot.WORLD, "empty.dat", "");
		var client = new WorldTransferClient(manifest(level, empty), revision(), temp.resolve("staging"),
			temp.resolve("level"));

		assertArrayEquals(new int[] {0}, client.missing());
		assertFalse(client.complete());
	}

	@Test
	void everyPartThenVerifyThenInstallPutsTheWorldInTheLevelDirectory() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry player = entry(WorldRoot.PLAYERS, "player.dat", "player");
		WorldManifest manifest = manifest(level, player);
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest, revision(), temp.resolve("staging"), levelDirectory);

		client.accept(0, 0L, content("level"));
		client.accept(1, 0L, content("player"));

		assertTrue(client.complete());
		assertTrue(client.install());
		assertTrue(client.installed());
		assertEquals("level", Files.readString(levelDirectory.resolve("level.dat")));
		assertEquals("player", Files.readString(levelDirectory.resolve("playerdata/player.dat")));
	}

	@Test
	void anEntryThatNeverArrivedCannotBeInstalled() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry player = entry(WorldRoot.PLAYERS, "player.dat", "player");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level, player), revision(), temp.resolve("staging"),
			levelDirectory);
		client.accept(0, 0L, content("level"));

		assertThrows(SyncFailure.class, client::install);
		assertFalse(client.installed());
		assertFalse(Files.exists(levelDirectory), "nothing is written when the transfer is incomplete");
	}

	@Test
	void bytesThatDoNotMatchTheHashAreRefusedBeforeAnythingIsInstalled() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"), levelDirectory);
		client.accept(0, 0L, content("LEVEL"));

		assertTrue(client.complete());
		assertThrows(SyncFailure.class, client::install);
		assertFalse(client.installed());
		assertFalse(Files.exists(levelDirectory));
	}

	@Test
	void aLevelDirectoryThatAlreadyHoldsAWorldIsRefused() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		Files.writeString(levelDirectory.resolve("leftover.dat"), "leftover", StandardCharsets.UTF_8);
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"), levelDirectory);
		client.accept(0, 0L, content("level"));

		assertThrows(SyncFailure.class, client::install);
		assertFalse(client.installed());
	}

	@Test
	void aPartAfterTheInstallIsRefused() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"), levelDirectory);
		client.accept(0, 0L, content("level"));
		client.install();

		assertThrows(SyncFailure.class, () -> client.accept(0, 0L, content("level")));
	}

	@Test
	void aWorldTheClientAlreadyHoldsNeedsNoTransferAndNoInstall() throws Exception {
		// Every entry is already in the level directory and verified by hash, so there is nothing to receive and
		// nothing to write: the child would run exactly this world.
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		Files.write(levelDirectory.resolve("level.dat"), content("level"));
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"), levelDirectory);

		assertFalse(client.started());
		assertTrue(client.install());
		assertTrue(client.installed());
		assertEquals("level", Files.readString(levelDirectory.resolve("level.dat")));
	}

	@Test
	void aLevelDirectoryHoldingSomethingElseStillNeedsTheTransfer() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path levelDirectory = Files.createDirectories(temp.resolve("world"));
		Files.writeString(levelDirectory.resolve("level.dat"), "another world", StandardCharsets.UTF_8);
		var client = new WorldTransferClient(manifest(level), revision(), temp.resolve("staging"), levelDirectory);

		assertFalse(client.installed());
		assertThrows(SyncFailure.class, client::install, "a level directory holding another world is refused");
	}

	@Test
	void theStagingDirectoryIsEmptiedByASuccessfulInstall() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		Path staging = temp.resolve("staging");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(level), revision(), staging, levelDirectory);
		client.accept(0, 0L, content("level"));

		client.install();

		assertFalse(Files.exists(staging.resolve("level.dat")), "the installed copy is not kept a second time");
	}

	@Test
	void anEmptyEntryIsCreatedWithoutAPart() throws Exception {
		WorldManifestEntry empty = entry(WorldRoot.STATISTICS, "player.json", "");
		Path levelDirectory = temp.resolve("child").resolve("world");
		var client = new WorldTransferClient(manifest(empty), revision(), temp.resolve("staging"), levelDirectory);

		assertArrayEquals(new int[0], client.missing());
		assertTrue(client.install());
		assertEquals(0L, Files.size(levelDirectory.resolve("stats/player.json")));
	}
}
