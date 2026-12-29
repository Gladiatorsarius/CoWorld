package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Installing a staging directory that arrived as a transfer, rather than one captured on this machine. */
class WorldBootstrapInstallFromTransferTest {
	@TempDir
	Path temp;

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

	private Path staging(WorldManifest manifest, WorldManifestEntry... entries) throws Exception {
		Path staging = Files.createDirectories(temp.resolve("staging"));
		for (WorldManifestEntry entry : entries) {
			Path file = WorldBootstrapInstall.destination(staging, entry);
			Files.createDirectories(file.getParent());
			Files.write(file, content("x".repeat((int) entry.storedLength())));
		}
		return staging;
	}

	private static void writeBytes(Path staging, WorldManifestEntry entry, String text) throws Exception {
		Path file = WorldBootstrapInstall.destination(staging, entry);
		Files.createDirectories(file.getParent());
		Files.write(file, content(text));
	}

	@Test
	void aTransferredStagingDirectoryInstallsWhereTheWorldReadsIt() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry player = entry(WorldRoot.PLAYERS, "00000000-0000-0000-0000-000000000001.dat", "player");
		WorldManifestEntry pack = entry(WorldRoot.DATAPACKS, "pack.zip", "pack");
		WorldManifest manifest = manifest(level, player, pack);
		Path staging = Files.createDirectories(temp.resolve("staging"));
		writeBytes(staging, level, "level");
		writeBytes(staging, player, "player");
		writeBytes(staging, pack, "pack");
		Path target = temp.resolve("child").resolve("world");

		var installed = WorldBootstrapInstall.write(manifest, staging, target);

		assertEquals(3, installed.entries());
		assertEquals(15L, installed.bytes());
		assertEquals("level", Files.readString(target.resolve("level.dat")));
		assertEquals("player",
			Files.readString(target.resolve("playerdata/00000000-0000-0000-0000-000000000001.dat")));
		assertEquals("pack", Files.readString(target.resolve("datapacks/pack.zip")));
	}

	@Test
	void aPublishThatFailsLeavesTheDirectoryItWasReplacing() throws Exception {
		// The replace path renames the directory it is replacing aside and deletes it only once the new copy is in
		// place, so a move that cannot finish leaves the world this client had instead of losing both.
		Path child = Files.createDirectories(temp.resolve("child"));
		Path target = Files.createDirectories(child.resolve("world"));
		Files.writeString(target.resolve("level.dat"), "the world this client already had", StandardCharsets.UTF_8);
		Path staged = child.resolve(".coworld-world-test");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldBootstrapInstall.publish(staged, target));

		assertTrue(failure.getMessage().contains("could not be published"), failure.getMessage());
		assertEquals("the world this client already had", Files.readString(target.resolve("level.dat")),
			"a failed publish must leave the directory it was replacing");
		try (Stream<Path> entries = Files.list(child)) {
			assertEquals(1, entries.count(), "a failed publish leaves nothing beside the level directory");
		}
	}

	@Test
	void aLevelDirectoryThatAlreadyHoldsSomethingIsRefused() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifest manifest = manifest(level);
		Path staging = Files.createDirectories(temp.resolve("staging"));
		writeBytes(staging, level, "level");
		Path target = Files.createDirectories(temp.resolve("world"));
		Files.writeString(target.resolve("leftover.dat"), "leftover", StandardCharsets.UTF_8);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> WorldBootstrapInstall.write(manifest, staging, target));
		assertTrue(failure.getMessage().contains("not empty"), failure.getMessage());
	}

	@Test
	void bytesThatDoNotMatchTheManifestAreRefusedAndNothingIsInstalled() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifest manifest = manifest(level);
		Path staging = Files.createDirectories(temp.resolve("staging"));
		writeBytes(staging, level, "LEVEL");
		Path child = Files.createDirectories(temp.resolve("child"));
		Path target = child.resolve("world");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> WorldBootstrapInstall.write(manifest, staging, target));
		assertTrue(failure.getMessage().contains("does not match"), failure.getMessage());
		assertFalse(Files.exists(target), "a failed install leaves no level directory");
		try (Stream<Path> left = Files.list(child)) {
			assertArrayEquals(new String[0], left.map(path -> path.getFileName().toString()).toArray(String[]::new),
				"a failed install leaves no temporary directory behind");
		}
	}

	@Test
	void anEntryMissingFromTheStagingDirectoryIsRefused() throws Exception {
		WorldManifestEntry level = entry(WorldRoot.WORLD, "level.dat", "level");
		WorldManifestEntry pack = entry(WorldRoot.DATAPACKS, "pack.zip", "pack");
		WorldManifest manifest = manifest(level, pack);
		Path staging = Files.createDirectories(temp.resolve("staging"));
		writeBytes(staging, level, "level");
		Path target = temp.resolve("child").resolve("world");

		assertThrows(IOException.class, () -> WorldBootstrapInstall.write(manifest, staging, target));
		assertFalse(Files.exists(target));
	}

	@Test
	void anEmptyEntryIsInstalledAsAnEmptyFile() throws Exception {
		WorldManifestEntry empty = entry(WorldRoot.STATISTICS, "player.json", "");
		WorldManifest manifest = manifest(empty);
		Path staging = Files.createDirectories(temp.resolve("staging"));
		writeBytes(staging, empty, "");
		Path target = temp.resolve("child").resolve("world");

		WorldBootstrapInstall.write(manifest, staging, target);

		assertEquals(0L, Files.size(target.resolve("stats/player.json")));
	}

	@Test
	void theDestinationOfAnEntryIsTheSameForStagingAndInstall() throws Exception {
		WorldManifestEntry pack = entry(WorldRoot.DATAPACKS, "pack.zip", "pack");

		assertEquals(temp.resolve("a/datapacks/pack.zip"),
			WorldBootstrapInstall.destination(temp.resolve("a"), pack));
	}
}
