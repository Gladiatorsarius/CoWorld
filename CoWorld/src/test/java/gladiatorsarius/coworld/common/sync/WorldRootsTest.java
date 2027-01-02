package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldRootsTest {
	@TempDir
	Path temp;

	@Test
	void forSaveSelectsTheDocumentedLayout() throws Exception {
		Path save = save();

		WorldRoots roots = WorldRoots.forSave(save);

		assertEquals(List.of(WorldRoot.WORLD, WorldRoot.DATAPACKS, WorldRoot.PLAYERS,
			WorldRoot.ADVANCEMENTS, WorldRoot.STATISTICS), kinds(roots));
		assertEquals(save, roots.root(WorldRoot.WORLD).base());
		assertEquals(List.of("level.dat", "data"), roots.root(WorldRoot.WORLD).selectedEntries());
		assertEquals(save.resolve("datapacks"), roots.root(WorldRoot.DATAPACKS).base());
		assertEquals(save.resolve("players"), roots.root(WorldRoot.PLAYERS).base());
		assertEquals(save.resolve("advancements"), roots.root(WorldRoot.ADVANCEMENTS).base());
		assertEquals(save.resolve("stats"), roots.root(WorldRoot.STATISTICS).base());
		assertTrue(roots.root(WorldRoot.PLAYERS).required());
	}

	@Test
	void forSaveUsesThePlayerdataSpelling() throws Exception {
		Path save = Files.createDirectories(temp.resolve("world"));
		Files.writeString(save.resolve("level.dat"), "level");
		Files.createDirectories(save.resolve("playerdata"));

		WorldRoots roots = WorldRoots.forSave(save);

		assertEquals(save.resolve("playerdata"), roots.root(WorldRoot.PLAYERS).base());
		assertEquals(List.of("level.dat"), roots.root(WorldRoot.WORLD).selectedEntries());
	}

	@Test
	void forSaveRejectsAmbiguousPlayerDataLayout() throws Exception {
		Path save = save();
		Files.createDirectories(save.resolve("playerdata"));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldRoots.forSave(save));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void forSaveRejectsMissingPlayerData() throws Exception {
		Path save = Files.createDirectories(temp.resolve("world"));
		Files.writeString(save.resolve("level.dat"), "level");

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldRoots.forSave(save));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void forSaveRejectsMissingLevelData() throws Exception {
		Path save = Files.createDirectories(temp.resolve("world"));
		Files.createDirectories(save.resolve("players"));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldRoots.forSave(save));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void forSaveRejectsSymlinkedRoot() throws Exception {
		Path save = save();
		Path outside = Files.createDirectories(temp.resolve("outside"));
		Files.delete(save.resolve("datapacks"));
		Files.createSymbolicLink(save.resolve("datapacks"), outside);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> WorldRoots.forSave(save));

		assertEquals(SyncPackets.REJECT_UNSUPPORTED, failure.reason());
	}

	@Test
	void sortsRootsByKind() throws Exception {
		Path save = save();

		WorldRoots roots = new WorldRoots(List.of(
			WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("stats"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), true),
			WorldRoot.entries(WorldRoot.WORLD, save, List.of("level.dat"), true),
			WorldRoot.whole(WorldRoot.DATAPACKS, save.resolve("datapacks"), true)));

		assertEquals(List.of(WorldRoot.WORLD, WorldRoot.DATAPACKS, WorldRoot.PLAYERS,
			WorldRoot.ADVANCEMENTS, WorldRoot.STATISTICS), kinds(roots));
	}

	@Test
	void rejectsAMissingWorldRoot() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class, () -> new WorldRoots(List.of(
			WorldRoot.entries(WorldRoot.WORLD, save, List.of("level.dat"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), true),
			WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("stats"), true))));
	}


	@Test
	void rejectsAMissingLastWorldRootKind() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class, () -> new WorldRoots(List.of(
			WorldRoot.entries(WorldRoot.WORLD, save, List.of("level.dat"), true),
			WorldRoot.whole(WorldRoot.DATAPACKS, save.resolve("datapacks"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), true))),
			"the statistics root is required like every other kind");
	}

	@Test
	void forSaveRefusesAWorldSaveThatIsAFile() throws Exception {
		Path file = temp.resolve("world-file");
		Files.writeString(file, "not a directory");

		var refusal = assertThrows(SyncFailure.class, () -> WorldRoots.forSave(file));
		assertEquals("world save is not a plain directory: " + file,
			refusal.getMessage(), "a save that is a file is refused before its level.dat is looked for");
	}

	@Test
	void forSaveRefusesAPlayerDataDirectoryThatIsAFile() throws Exception {
		Path save = save();
		Files.delete(save.resolve("players"));
		Files.writeString(save.resolve("players"), "not a directory");

		var refusal = assertThrows(SyncFailure.class, () -> WorldRoots.forSave(save));
		assertEquals("player data is not a plain directory: " + save.resolve("players"),
			refusal.getMessage(), "a player data file is refused as a directory");
	}

	@Test
	void rejectsADuplicateWorldRoot() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class, () -> new WorldRoots(List.of(
			WorldRoot.entries(WorldRoot.WORLD, save, List.of("level.dat"), true),
			WorldRoot.whole(WorldRoot.DATAPACKS, save.resolve("datapacks"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players-again"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), true),
			WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("stats"), true))));
	}

	@Test
	void rejectsANestedWholeRoot() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class, () -> new WorldRoots(List.of(
			WorldRoot.whole(WorldRoot.WORLD, save, true),
			WorldRoot.whole(WorldRoot.DATAPACKS, save.resolve("datapacks"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), true),
			WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("stats"), true))));
	}

	@Test
	void rejectsASelectionThatCoversAnotherRoot() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class, () -> new WorldRoots(List.of(
			WorldRoot.entries(WorldRoot.WORLD, save, List.of("level.dat", "players"), true),
			WorldRoot.whole(WorldRoot.DATAPACKS, save.resolve("datapacks"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, save.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, save.resolve("advancements"), true),
			WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("stats"), true))));
	}

	@Test
	void rejectsAnEmptyNamedSelection() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class,
			() -> WorldRoot.entries(WorldRoot.WORLD, save, List.of(), true));
	}

	@Test
	void rejectsAnUnknownRootLookup() throws Exception {
		WorldRoots roots = WorldRoots.forSave(save());

		assertThrows(IllegalArgumentException.class, () -> roots.root(4));
	}

	@Test
	void rejectsANonAbsoluteBase() {
		assertThrows(IllegalArgumentException.class,
			() -> WorldRoot.whole(WorldRoot.PLAYERS, Path.of("players"), true));
	}

	@Test
	void rejectsAnUnsafeSelectionEntry() throws Exception {
		Path save = save();

		assertThrows(IllegalArgumentException.class,
			() -> WorldRoot.entries(WorldRoot.WORLD, save, List.of(".."), true));
	}

	private Path save() throws IOException {
		Path save = Files.createDirectories(temp.resolve("world"));
		Files.writeString(save.resolve("level.dat"), "level");
		Files.createDirectories(save.resolve("data"));
		Files.createDirectories(save.resolve("datapacks"));
		Files.createDirectories(save.resolve("players"));
		Files.createDirectories(save.resolve("advancements"));
		Files.createDirectories(save.resolve("stats"));
		return save;
	}

	private static List<Integer> kinds(WorldRoots roots) {
		return roots.roots().stream().map(WorldRoot::rootKind).toList();
	}
}
