package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.WorldManifestEntry;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import gladiatorsarius.coworld.common.sync.WorldRoots;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPartSourceTest {
	@TempDir
	Path temp;

	private static WorldManifestEntry entry(int rootKind, String path) throws Exception {
		byte[] hash = MessageDigest.getInstance("SHA-256").digest(path.getBytes(StandardCharsets.UTF_8));
		return new WorldManifestEntry(rootKind, path, 0L, hash);
	}

	private Path save() throws IOException {
		Path save = Files.createDirectories(temp.resolve("save"));
		Files.writeString(save.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Path datapacks = Files.createDirectories(save.resolve("datapacks"));
		Files.writeString(datapacks.resolve("pack.zip"), "pack", StandardCharsets.UTF_8);
		Path players = Files.createDirectories(save.resolve("players"));
		Files.writeString(players.resolve("player.dat"), "player", StandardCharsets.UTF_8);
		Files.createDirectories(save.resolve("advancements"));
		Files.createDirectories(save.resolve("stats"));
		return save;
	}

	private WorldRoots roots(Path save) throws SyncFailure {
		return WorldRoots.forSave(save);
	}

	@Test
	void aWorldRootEntryResolvesToTheSaveItself() throws Exception {
		Path save = save();

		Path file = WorldPartSource.file(roots(save), entry(WorldRoot.WORLD, "level.dat"));

		assertEquals(save.resolve("level.dat"), file);
	}

	@Test
	void aDatapackEntryResolvesUnderItsOwnRoot() throws Exception {
		Path save = save();

		Path file = WorldPartSource.file(roots(save), entry(WorldRoot.DATAPACKS, "pack.zip"));

		assertEquals(save.resolve("datapacks/pack.zip"), file);
	}

	@Test
	void theSourceReadsTheEntrysBytes() throws Exception {
		Path save = save();

		byte[] data = WorldPartSource.of(roots(save)).open(entry(WorldRoot.WORLD, "level.dat")).readAllBytes();

		assertArrayEquals("level".getBytes(StandardCharsets.UTF_8), data);
	}

	@Test
	void aLinkIsRefusedRatherThanFollowed() throws Exception {
		Path save = save();
		WorldRoots roots = roots(save);
		Path real = temp.resolve("outside.dat");
		Files.writeString(real, "outside", StandardCharsets.UTF_8);
		Files.delete(save.resolve("level.dat"));
		Files.createSymbolicLink(save.resolve("level.dat"), real);

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> WorldPartSource.file(roots, entry(WorldRoot.WORLD, "level.dat")));
		assertTrue(failure.getMessage().contains("is a link"), failure.getMessage());
	}

	@Test
	void aFileThatIsGoneIsAReadFailureForTheCaller() throws Exception {
		Path save = save();
		WorldRoots roots = roots(save);
		Files.delete(save.resolve("level.dat"));

		assertThrows(IOException.class, () -> WorldPartSource.of(roots).open(entry(WorldRoot.WORLD, "level.dat")));
	}
}
