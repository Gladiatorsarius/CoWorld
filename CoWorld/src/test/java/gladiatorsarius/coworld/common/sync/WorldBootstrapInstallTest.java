package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import gladiatorsarius.coworld.common.protocol.SyncPackets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldBootstrapInstallTest {
	private static final SyncIdentity IDENTITY = new SyncIdentity(
		UUID.fromString("c3333333-3333-4333-8333-333333333333"),
		UUID.fromString("d4444444-4444-4444-8444-444444444444"));
	private static final long LIMIT = 1_000_000L;

	@TempDir
	Path temp;

	private Path save() throws IOException {
		Path save = Files.createDirectories(temp.resolve("save"));
		Files.writeString(save.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Path data = Files.createDirectories(save.resolve("data"));
		Files.writeString(data.resolve("raids.dat"), "raids", StandardCharsets.UTF_8);
		Path players = Files.createDirectories(save.resolve("players"));
		Files.writeString(players.resolve("player.dat"), "player", StandardCharsets.UTF_8);
		Path datapacks = Files.createDirectories(save.resolve("datapacks"));
		Files.writeString(datapacks.resolve("pack.zip"), "pack", StandardCharsets.UTF_8);
		Path advancements = Files.createDirectories(save.resolve("advancements"));
		Files.writeString(advancements.resolve("player.json"), "advancement", StandardCharsets.UTF_8);
		Path stats = Files.createDirectories(save.resolve("stats"));
		Files.writeString(stats.resolve("player.json"), "stats", StandardCharsets.UTF_8);
		return save;
	}

	private WorldBootstrapStaging capture(Path save) throws IOException, SyncFailure {
		return WorldBootstrapStaging.capture(WorldRoots.forSave(save), IDENTITY, () -> 7L,
			Files.createDirectories(temp.resolve("store")), LIMIT);
	}

	@Test
	void writesEveryStagedFileIntoTheLevelDirectory() throws Exception {
		Path level = temp.resolve("child").resolve("world-test");
		try (WorldBootstrapStaging staging = capture(save())) {
			var installed = WorldBootstrapInstall.write(staging, level);

			assertEquals(staging.manifest().entryCount(), installed.entries());
			assertEquals("level", Files.readString(level.resolve("level.dat")));
			assertEquals("raids", Files.readString(level.resolve("data/raids.dat")));
			assertEquals("player", Files.readString(level.resolve("playerdata/player.dat")));
			assertEquals("pack", Files.readString(level.resolve("datapacks/pack.zip")));
			assertEquals("advancement", Files.readString(level.resolve("advancements/player.json")));
			assertEquals("stats", Files.readString(level.resolve("stats/player.json")));
		}
	}

	@Test
	void leavesNoTemporaryDirectoryBehind() throws Exception {
		Path child = Files.createDirectories(temp.resolve("child"));
		Path level = child.resolve("world-test");
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldBootstrapInstall.write(staging, level);
		}

		try (Stream<Path> entries = Files.list(child)) {
			assertEquals(1, entries.count(), "only the level directory is published");
		}
	}

	@Test
	void refusesALevelDirectoryThatAlreadyHoldsSomething() throws Exception {
		Path level = Files.createDirectories(temp.resolve("child").resolve("world-test"));
		Files.writeString(level.resolve("level.dat"), "generated", StandardCharsets.UTF_8);
		try (WorldBootstrapStaging staging = capture(save())) {
			var refused = assertThrows(SyncFailure.class, () -> WorldBootstrapInstall.write(staging, level));

			assertEquals("generated", Files.readString(level.resolve("level.dat")));
			assertTrue(refused.getMessage().contains("not empty"));
		}
	}

	@Test
	void refusesALevelDirectoryThatIsAFile() throws Exception {
		Path child = Files.createDirectories(temp.resolve("child"));
		Path level = child.resolve("world-test");
		Files.writeString(level, "not a directory", StandardCharsets.UTF_8);
		try (WorldBootstrapStaging staging = capture(save())) {
			assertThrows(SyncFailure.class, () -> WorldBootstrapInstall.write(staging, level));
		}
	}

	@Test
	void aFailedCopyPublishesNothing() throws Exception {
		Path child = Files.createDirectories(temp.resolve("child"));
		Path level = child.resolve("world-test");
		WorldBootstrapStaging staging = capture(save());
		staging.close();

		assertThrows(IOException.class, () -> WorldBootstrapInstall.write(staging, level));

		assertFalse(Files.exists(level));
		try (Stream<Path> entries = Files.list(child)) {
			assertEquals(0, entries.count(), "a failed install leaves no directory");
		}
	}

	@Test
	void anEmptyExistingDirectoryIsAccepted() throws Exception {
		Path level = Files.createDirectories(temp.resolve("child").resolve("world-test"));
		try (WorldBootstrapStaging staging = capture(save())) {
			assertEquals(staging.manifest().entryCount(), WorldBootstrapInstall.write(staging, level).entries());
		}
	}

	@Test
	void eachKindGoesWhereAVanillaServerReadsIt() throws Exception {
		Path level = temp.resolve("world-test").toAbsolutePath();

		assertEquals(level.resolve("level.dat"),
			WorldBootstrapInstall.destination(level, new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 0,
				new byte[32])));
		assertEquals(level.resolve("datapacks/pack.zip"),
			WorldBootstrapInstall.destination(level, new WorldManifestEntry(WorldRoot.DATAPACKS, "pack.zip", 0,
				new byte[32])));
		assertEquals(level.resolve("playerdata/player.dat"),
			WorldBootstrapInstall.destination(level, new WorldManifestEntry(WorldRoot.PLAYERS, "player.dat", 0,
				new byte[32])));
		assertEquals(level.resolve("advancements/player.json"),
			WorldBootstrapInstall.destination(level, new WorldManifestEntry(WorldRoot.ADVANCEMENTS, "player.json", 0,
				new byte[32])));
		assertEquals(level.resolve("stats/player.json"),
			WorldBootstrapInstall.destination(level, new WorldManifestEntry(WorldRoot.STATISTICS, "player.json", 0,
				new byte[32])));
	}

	/**
	 * A staging directory holding the save's bytes at the paths a manifest names, which is what a transfer's staged copy
	 * is: the install verifies every entry against its recorded hash, so the bytes have to be the captured ones.
	 */
	private Path staged() throws IOException {
		Path save = save();
		Path stage = Files.createDirectories(temp.resolve("stage"));
		copy(save.resolve("level.dat"), stage.resolve("level.dat"));
		copy(save.resolve("data/raids.dat"), stage.resolve("data/raids.dat"));
		copy(save.resolve("players/player.dat"), stage.resolve("playerdata/player.dat"));
		copy(save.resolve("datapacks/pack.zip"), stage.resolve("datapacks/pack.zip"));
		copy(save.resolve("advancements/player.json"), stage.resolve("advancements/player.json"));
		copy(save.resolve("stats/player.json"), stage.resolve("stats/player.json"));
		return stage;
	}

	private static void copy(Path from, Path to) throws IOException {
		Files.createDirectories(to.getParent());
		Files.copy(from, to);
	}

	@Test
	void aReplaceKeepsTheChunkStateOfTheSameWorldWhenAsked() throws Exception {
		Path level = temp.resolve("child").resolve("world-test");
		Path region = Files.createDirectories(level.resolve("region"));
		Files.writeString(region.resolve("r.0.0.mca"), "chunks", StandardCharsets.UTF_8);
		Path entities = Files.createDirectories(level.resolve("entities"));
		Files.writeString(entities.resolve("r.0.0.mca"), "entities", StandardCharsets.UTF_8);
		Files.writeString(level.resolve("session.lock"), "lock", StandardCharsets.UTF_8);

		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldBootstrapInstall.replace(staging.manifest(), staged, level, true);

			assertEquals("chunks", Files.readString(level.resolve("region/r.0.0.mca")),
				"the region files are the chunks a rejoin reuses, and a replace that drops them leaves nothing to reuse");
			assertEquals("entities", Files.readString(level.resolve("entities/r.0.0.mca")));
			assertFalse(Files.exists(level.resolve("session.lock")),
				"a session lock names a process that is over, and the child writes its own");
			assertEquals("level", Files.readString(level.resolve("level.dat")),
				"the entries this revision does select are the new copy's, not the old one's");
		}
	}

	@Test
	void aReplaceWithoutTheFlagDropsWhatTheDirectoryHeld() throws Exception {
		Path level = temp.resolve("child").resolve("world-test");
		Path region = Files.createDirectories(level.resolve("region"));
		Files.writeString(region.resolve("r.0.0.mca"), "chunks", StandardCharsets.UTF_8);

		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldBootstrapInstall.replace(staging.manifest(), staged, level);

			assertFalse(Files.exists(level.resolve("region/r.0.0.mca")),
				"a directory nothing vouches for as this world is replaced whole");
		}
	}

	@Test
	void refusesToWorkWithoutItsInputs() throws Exception {
		assertThrows(NullPointerException.class, () -> WorldBootstrapInstall.write(null, temp.resolve("x")));
		assertThrows(NullPointerException.class, () -> WorldBootstrapInstall.write(null, null));
		try (WorldBootstrapStaging staging = capture(save())) {
			assertThrows(NullPointerException.class, () -> WorldBootstrapInstall.write(staging, null));
			assertThrows(NullPointerException.class, () -> WorldBootstrapInstall.destination(null,
				new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 0, new byte[32])));
			assertThrows(NullPointerException.class,
				() -> WorldBootstrapInstall.destination(temp, null));
		}
	}

	/** Only the entries that did not travel are written, and the held one has to be there at its recorded length. */
	@Test
	void completesALevelDirectoryFromTheEntriesThatDidNotTravel() throws Exception {
		Path level = Files.createDirectories(temp.resolve("child").resolve("world-test"));
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldManifest manifest = staging.manifest();
			WorldManifestEntry held = manifest.entries().get(0);
			Path heldFile = WorldBootstrapInstall.destination(level, held);
			Files.createDirectories(heldFile.getParent());
			Files.copy(WorldBootstrapInstall.destination(staged, held), heldFile);

			var installed = WorldBootstrapInstall.complete(manifest, staged, level, new int[]{0});

			assertEquals(manifest.entryCount() - 1, installed.entries());
			assertEquals("level", Files.readString(level.resolve("level.dat")));
		}
	}

	/** A held entry that is gone, or is no longer the length the manifest records, is a revision change. */
	@Test
	void refusesAHeldEntryThatIsGoneOrNoLongerItsRecordedLength() throws Exception {
		Path level = Files.createDirectories(temp.resolve("child").resolve("world-test"));
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldManifest manifest = staging.manifest();
			WorldManifestEntry held = manifest.entries().get(0);

			SyncFailure gone = assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.complete(manifest, staged, level, new int[]{0}));
			assertEquals(SyncPackets.REJECT_REVISION_CHANGED, gone.reason());

			Path heldFile = WorldBootstrapInstall.destination(level, held);
			Files.createDirectories(heldFile.getParent());
			Files.writeString(heldFile, "x");
			SyncFailure shortened = assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.complete(manifest, staged, level, new int[]{0}));
			assertEquals(SyncPackets.REJECT_REVISION_CHANGED, shortened.reason());
		}
	}

	/** Held indices arrive in one ascending run, and one that is out of order or out of range is refused. */
	@Test
	void refusesHeldIndicesThatAreOutOfOrderOrOutOfRange() throws Exception {
		Path level = Files.createDirectories(temp.resolve("child").resolve("world-test"));
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldManifest manifest = staging.manifest();

			assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.complete(manifest, staged, level, new int[]{1, 0}));
			assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.complete(manifest, staged, level, new int[]{-1}));
			assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.complete(manifest, staged, level, new int[]{manifest.entryCount()}));
		}
	}

	@Test
	void aHeldEntryNamedTwiceIsRefused() throws Exception {
		Path level = Files.createDirectories(temp.resolve("child").resolve("world-test"));
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldManifestEntry held = staging.manifest().entries().get(0);
			Path heldFile = WorldBootstrapInstall.destination(level, held);
			Files.createDirectories(heldFile.getParent());
			Files.copy(WorldBootstrapInstall.destination(staged, held), heldFile);

			assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.complete(staging.manifest(), staged, level, new int[] {0, 0}),
				"the held run names each entry once, and a repeat is a protocol violation");
		}
	}

	@Test
	void aReplaceLeavesNoPreviousCopyBesideTheWorld() throws Exception {
		Path level = temp.resolve("child").resolve("world-test");
		Path region = Files.createDirectories(level.resolve("region"));
		Files.writeString(region.resolve("r.0.0.mca"), "chunks", StandardCharsets.UTF_8);
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			WorldBootstrapInstall.replace(staging.manifest(), staged, level);

			try (Stream<Path> siblings = Files.list(level.getParent())) {
				assertTrue(siblings.noneMatch(path -> path.getFileName().toString().startsWith(".coworld-previous-")),
					"the copy the replace moved aside is deleted once the new world is published");
			}
		}
	}

	@Test
	void aReplaceOfALevelDirectoryThatIsAFileIsRefused() throws Exception {
		Path level = temp.resolve("child").resolve("world-test");
		Files.createDirectories(level.getParent());
		Files.writeString(level, "not a directory", StandardCharsets.UTF_8);
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			SyncFailure failure = assertThrows(SyncFailure.class,
				() -> WorldBootstrapInstall.replace(staging.manifest(), staged, level));

			assertTrue(failure.getMessage().contains("not a plain directory"), failure.getMessage());
		}
	}

	@Test
	void aReplaceReportsTheWorldItInstalled() throws Exception {
		Path level = temp.resolve("child").resolve("world-test");
		Path staged = staged();
		try (WorldBootstrapStaging staging = capture(save())) {
			var installed = WorldBootstrapInstall.replace(staging.manifest(), staged, level);

			assertNotNull(installed);
			assertEquals(staging.manifest().entryCount(), installed.entries());
		}
	}
}
