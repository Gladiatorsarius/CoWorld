package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldBootstrapGenerationTest {
	@TempDir
	Path temp;

	private Path save() throws IOException {
		Path save = Files.createDirectories(temp.resolve("save"));
		Files.writeString(save.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Path players = Files.createDirectories(save.resolve("players"));
		Files.writeString(players.resolve("player.dat"), "player", StandardCharsets.UTF_8);
		return save;
	}

	@Test
	void aGenerationIsTheFoldOfTheDigestOverNamesSizesAndTimes() throws Exception {
		Path save = save();
		FileTime fixed = FileTime.fromMillis(1_700_000_000_000L);
		Files.setLastModifiedTime(save.resolve("level.dat"), fixed);
		Files.setLastModifiedTime(save.resolve("players").resolve("player.dat"), fixed);

		// Names, sizes and times are the whole input, so a fixed save has one generation forever: this is the value a
		// staging compares against, and it must not drift with a change to the fold.
		assertEquals(4704764531942939992L, new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed());
	}

	@Test
	void theSameSaveReportsTheSameGeneration() throws Exception {
		Path save = save();

		long first = new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed();
		long second = new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed();

		assertEquals(first, second);
	}

	/**
	 * The staging reads a negative generation as a save in progress. Half of all digests are negative as a signed
	 * long, so a generation that is not folded into the non-negative half would refuse roughly half of all launches.
	 */
	@Test
	void aCompletedGenerationIsNeverNegative() throws Exception {
		for (int attempt = 0; attempt < 64; attempt++) {
			Path save = Files.createDirectories(temp.resolve("save" + attempt));
			Files.createDirectories(save.resolve("players"));
			Files.writeString(save.resolve("level.dat"), "level" + attempt, StandardCharsets.UTF_8);
			Files.writeString(save.resolve("players/player.dat"), "player" + attempt, StandardCharsets.UTF_8);

			assertTrue(new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed() >= 0,
				"a completed generation was negative");
		}
	}

	@Test
	void aChangedFileMovesTheGeneration() throws Exception {
		Path save = save();
		var generation = new WorldBootstrapGeneration(WorldRoots.forSave(save));
		long before = generation.completed();

		Files.writeString(save.resolve("players/player.dat"), "another player", StandardCharsets.UTF_8);

		assertNotEquals(before, generation.completed());
	}

	@Test
	void aRemovedFileMovesTheGeneration() throws Exception {
		Path save = save();
		var generation = new WorldBootstrapGeneration(WorldRoots.forSave(save));
		long before = generation.completed();

		Files.delete(save.resolve("players/player.dat"));

		assertNotEquals(before, generation.completed());
	}

	@Test
	void aSaveThatIsNoLongerASaveIsAnError() throws Exception {
		Path save = save();
		var generation = new WorldBootstrapGeneration(WorldRoots.forSave(save));
		Files.delete(save.resolve("level.dat"));

		assertThrows(IOException.class, generation::completed);
	}

	/**
	 * The fields fold with their own lengths, so two saves whose fields would concatenate to the same bytes still
	 * report different generations. `players/a1` of two bytes and `players/a` of twelve is exactly that pair.
	 */
	@Test
	void twoSavesThatWouldConcatenateTheSameWayStillDiffer() throws Exception {
		long time = 1_700_000_000_000L;
		Path first = Files.createDirectories(temp.resolve("first"));
		Files.createDirectories(first.resolve("players"));
		Files.writeString(first.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Files.writeString(first.resolve("players/a1"), "xy", StandardCharsets.UTF_8);
		Path second = Files.createDirectories(temp.resolve("second"));
		Files.createDirectories(second.resolve("players"));
		Files.writeString(second.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Files.writeString(second.resolve("players/a"), "xyzwxyzwxyzw", StandardCharsets.UTF_8);
		for (Path file : new Path[]{first.resolve("level.dat"), first.resolve("players/a1"),
				second.resolve("level.dat"), second.resolve("players/a")}) {
			Files.setLastModifiedTime(file, java.nio.file.attribute.FileTime.fromMillis(time));
		}

		assertNotEquals(new WorldBootstrapGeneration(WorldRoots.forSave(first)).completed(),
			new WorldBootstrapGeneration(WorldRoots.forSave(second)).completed());
	}

	/** The generation a digest of nothing folds to: what a save that records no facts at all would report. */
	private static long nothingGeneration() throws Exception {
		byte[] hash = MessageDigest.getInstance("SHA-256").digest();
		long generation = 0;
		for (int index = 0; index < Long.BYTES; index++) {
			generation = (generation << 8) | (hash[index] & 0xffL);
		}
		return generation & Long.MAX_VALUE;
	}

	/** Every root kind the save layout names, all under one parent, so a test can make any of them absent. */
	private static WorldRoots roots(Path parent, String worldSelection) {
		WorldRoot world = worldSelection == null
			? WorldRoot.whole(WorldRoot.WORLD, parent.resolve("world"), true)
			: WorldRoot.entries(WorldRoot.WORLD, parent.resolve("world"), List.of(worldSelection), true);
		return new WorldRoots(List.of(world,
			WorldRoot.whole(WorldRoot.DATAPACKS, parent.resolve("datapacks"), true),
			WorldRoot.whole(WorldRoot.PLAYERS, parent.resolve("players"), true),
			WorldRoot.whole(WorldRoot.ADVANCEMENTS, parent.resolve("advancements"), true),
			WorldRoot.whole(WorldRoot.STATISTICS, parent.resolve("stats"), true)));
	}

	@Test
	void anAbsentRootIsAFactOfItsOwn() throws Exception {
		var absent = roots(temp.resolve("gone"), null);

		assertNotEquals(nothingGeneration(), new WorldBootstrapGeneration(absent).completed(),
			"a root that is not there is recorded, so it cannot look like a save with nothing to say");
	}

	@Test
	void anEmptyPresentRootIsNotTheSameFactAsNoRoot() throws Exception {
		Path parent = Files.createDirectories(temp.resolve("here"));
		for (String name : new String[] {"world", "datapacks", "players", "advancements", "stats"}) {
			Files.createDirectories(parent.resolve(name));
		}

		assertNotEquals(nothingGeneration(), new WorldBootstrapGeneration(roots(parent, null)).completed(),
			"a root that exists and holds nothing still exists");
	}

	@Test
	void aSelectedDirectoryIsWalkedToItsFiles() throws Exception {
		Path first = temp.resolve("first");
		Files.writeString(Files.createDirectories(first.resolve("world/region")).resolve("r.0.0.mca"), "chunks",
			StandardCharsets.UTF_8);
		Path second = temp.resolve("second");
		Files.createDirectories(second.resolve("world/region"));

		assertNotEquals(new WorldBootstrapGeneration(roots(first, "region")).completed(),
			new WorldBootstrapGeneration(roots(second, "region")).completed(),
			"a selected directory contributes the files inside it");
	}

	@Test
	void aRenameOfTheSameLengthMovesTheGeneration() throws Exception {
		long time = 1_700_000_000_000L;
		Path save = Files.createDirectories(temp.resolve("save"));
		Files.createDirectories(save.resolve("players"));
		Files.writeString(save.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Path player = save.resolve("players/a1");
		Files.writeString(player, "xy", StandardCharsets.UTF_8);
		Files.setLastModifiedTime(save.resolve("level.dat"), FileTime.fromMillis(time));
		Files.setLastModifiedTime(player, FileTime.fromMillis(time));
		long before = new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed();

		Files.move(player, save.resolve("players/b2"));
		Files.setLastModifiedTime(save.resolve("players/b2"), FileTime.fromMillis(time));

		assertNotEquals(before, new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed(),
			"the entry's own name is part of what it records");
	}

	@Test
	void theModificationTimeOfAnEntryMovesTheGeneration() throws Exception {
		long time = 1_700_000_000_000L;
		Path save = Files.createDirectories(temp.resolve("save"));
		Files.createDirectories(save.resolve("players"));
		Path level = save.resolve("level.dat");
		Files.writeString(level, "level", StandardCharsets.UTF_8);
		Files.writeString(save.resolve("players/player.dat"), "player", StandardCharsets.UTF_8);
		Files.setLastModifiedTime(level, FileTime.fromMillis(time));
		Files.setLastModifiedTime(save.resolve("players/player.dat"), FileTime.fromMillis(time));
		long before = new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed();

		Files.setLastModifiedTime(level, FileTime.fromMillis(time + 1000L));

		assertNotEquals(before, new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed(),
			"two saves whose files differ only by when they were written are different saves");
	}

	@Test
	void theLengthOfAnEntryMovesTheGenerationOnItsOwn() throws Exception {
		long time = 1_700_000_000_000L;
		Path save = Files.createDirectories(temp.resolve("save"));
		Files.createDirectories(save.resolve("players"));
		Path level = save.resolve("level.dat");
		Files.writeString(level, "level", StandardCharsets.UTF_8);
		Files.writeString(save.resolve("players/player.dat"), "player", StandardCharsets.UTF_8);
		Files.setLastModifiedTime(level, FileTime.fromMillis(time));
		Files.setLastModifiedTime(save.resolve("players/player.dat"), FileTime.fromMillis(time));
		long before = new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed();

		Files.writeString(level, "level!", StandardCharsets.UTF_8);
		Files.setLastModifiedTime(level, FileTime.fromMillis(time));

		assertNotEquals(before, new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed(),
			"the recorded length is part of the fold even when nothing else changed");
	}

	@Test
	void refusesToWorkWithoutRoots() {
		assertThrows(NullPointerException.class, () -> new WorldBootstrapGeneration(null));
	}
}
