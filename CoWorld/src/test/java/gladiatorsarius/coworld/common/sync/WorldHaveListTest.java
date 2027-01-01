package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldHaveListTest {
	@TempDir
	Path temp;

	private static byte[] sha256(String content) throws Exception {
		return MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
	}

	private static WorldManifestEntry entry(int rootKind, String path, String content) throws Exception {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		return new WorldManifestEntry(rootKind, path, bytes.length, sha256(content));
	}

	private static WorldManifest manifest(WorldManifestEntry... entries) {
		long total = Arrays.stream(entries).mapToLong(WorldManifestEntry::storedLength).sum();
		return new WorldManifest(List.of(entries), List.of(), total);
	}

	private void write(Path level, String relative, String content) throws IOException {
		Path file = level.resolve(relative);
		Files.createDirectories(file.getParent());
		Files.writeString(file, content, StandardCharsets.UTF_8);
	}

	@Test
	void aLevelDirectoryHoldingEveryEntryHoldsTheWholeManifest() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		write(level, "level.dat", "level");
		write(level, "playerdata/00000000-0000-0000-0000-000000000001.dat", "player");
		write(level, "datapacks/pack.zip", "pack");

		WorldManifest manifest = manifest(
			entry(WorldRoot.WORLD, "level.dat", "level"),
			entry(WorldRoot.PLAYERS, "00000000-0000-0000-0000-000000000001.dat", "player"),
			entry(WorldRoot.DATAPACKS, "pack.zip", "pack"));

		assertArrayEquals(new int[] {0, 1, 2}, WorldHaveList.compute(manifest, level));
	}

	@Test
	void aMissingEntryIsAskedForAgain() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		write(level, "level.dat", "level");
		write(level, "datapacks/pack.zip", "pack");

		WorldManifest manifest = manifest(
			entry(WorldRoot.WORLD, "level.dat", "level"),
			entry(WorldRoot.PLAYERS, "player.dat", "player"),
			entry(WorldRoot.DATAPACKS, "pack.zip", "pack"));

		assertArrayEquals(new int[] {0, 2}, WorldHaveList.compute(manifest, level));
	}

	@Test
	void aChangedFileOfTheSameLengthIsNotHeld() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		write(level, "level.dat", "LEVELLEVEL");

		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", "levellevel"));

		assertArrayEquals(new int[0], WorldHaveList.compute(manifest, level),
			"a file of the recorded length whose bytes changed must be transferred again");
	}

	@Test
	void aChangedFileOfADifferentLengthIsNotHeld() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		write(level, "level.dat", "level and more");

		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", "level"));

		assertArrayEquals(new int[0], WorldHaveList.compute(manifest, level));
	}

	@Test
	void aDirectoryWithNothingOfTheManifestHoldsNothing() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));

		assertArrayEquals(new int[0], WorldHaveList.compute(manifest(entry(WorldRoot.WORLD, "level.dat", "level")), level));
	}

	@Test
	void aLevelDirectoryThatDoesNotExistHoldsNothing() throws Exception {
		Path level = temp.resolve("world");

		assertArrayEquals(new int[0], WorldHaveList.compute(manifest(entry(WorldRoot.WORLD, "level.dat", "level")), level));
	}

	@Test
	void aDirectoryWhereAFileBelongsIsNotHeld() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		Files.createDirectories(level.resolve("level.dat"));

		assertArrayEquals(new int[0],
			WorldHaveList.compute(manifest(entry(WorldRoot.WORLD, "level.dat", "level")), level));
	}

	@Test
	void aLinkWhereAFileBelongsIsNotHeld() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		Path real = temp.resolve("elsewhere.dat");
		Files.writeString(real, "level", StandardCharsets.UTF_8);
		Files.createSymbolicLink(level.resolve("level.dat"), real);

		WorldManifestEntry entry = entry(WorldRoot.WORLD, "level.dat", "level");

		assertFalse(WorldHaveList.holds(entry, level), "a link is not a file the manifest can reuse");
		assertArrayEquals(new int[0], WorldHaveList.compute(manifest(entry), level));
	}

	@Test
	void oneHeldEntryIsReportedOnItsOwn() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		write(level, "stats/player.json", "stats");

		WorldManifestEntry held = entry(WorldRoot.STATISTICS, "player.json", "stats");

		assertTrue(WorldHaveList.holds(held, level));
		assertFalse(WorldHaveList.holds(entry(WorldRoot.STATISTICS, "other.json", "stats"), level));
	}

	@Test
	void theAnswerIsAscendingAndNamesNoEntryTwice() throws Exception {
		Path level = Files.createDirectories(temp.resolve("world"));
		List<WorldManifestEntry> entries = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			String name = "data/file-" + i + ".dat";
			entries.add(entry(WorldRoot.WORLD, name, "content-" + i));
			if (i % 3 == 0) {
				write(level, name, "content-" + i);
			}
		}
		WorldManifest manifest = new WorldManifest(List.copyOf(entries), List.of(), 0L);

		int[] held = WorldHaveList.compute(manifest, level);

		assertArrayEquals(new int[] {0, 3, 6, 9}, held);
	}

	@Test
	void anEntryTheClientCannotReadIsNotHeld() throws Exception {
		Assumptions.assumeFalse("root".equals(System.getProperty("user.name")),
			"root reads a file with no permissions, so this refusal cannot be reached");
		Path level = Files.createDirectories(temp.resolve("world"));
		write(level, "level.dat", "level");
		Files.setPosixFilePermissions(level.resolve("level.dat"), PosixFilePermissions.fromString("---------"));

		assertFalse(WorldHaveList.holds(entry(WorldRoot.WORLD, "level.dat", "level"), level));
	}
}
