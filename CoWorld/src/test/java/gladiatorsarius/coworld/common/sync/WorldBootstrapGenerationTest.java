package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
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

	/**
	 * The exact value, not just a difference: every field of the fold is part of it, so a field that stops being folded
	 * or a fold that changes shape moves this number. The write times are pinned, so the value is stable.
	 */
	@Test
	void aSaveWithSelectedAndWholeRootsFoldsToItsKnownGeneration() throws Exception {
		Path save = Files.createDirectories(temp.resolve("known"));
		Path players = Files.createDirectories(save.resolve("players"));
		Path data = Files.createDirectories(save.resolve("data"));
		Files.writeString(save.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Files.writeString(players.resolve("player.dat"), "player", StandardCharsets.UTF_8);
		Files.writeString(data.resolve("raids.dat"), "raids", StandardCharsets.UTF_8);
		long time = 1_700_000_000_000L;
		for (Path file : new Path[]{save.resolve("level.dat"), players.resolve("player.dat"),
				data.resolve("raids.dat")}) {
			Files.setLastModifiedTime(file, java.nio.file.attribute.FileTime.fromMillis(time));
		}

		assertEquals(3502518259117383084L, new WorldBootstrapGeneration(WorldRoots.forSave(save)).completed());
	}

	/** An optional root that is not there is folded as absent, so a save that grows one moves its generation. */
	@Test
	void anAbsentOptionalRootFoldsToItsKnownGeneration() throws Exception {
		Path save = Files.createDirectories(temp.resolve("absent"));
		Files.createDirectories(save.resolve("players"));
		Files.writeString(save.resolve("level.dat"), "level", StandardCharsets.UTF_8);
		Files.writeString(save.resolve("players/player.dat"), "player", StandardCharsets.UTF_8);
		long time = 1_700_000_000_000L;
		Files.setLastModifiedTime(save.resolve("level.dat"), java.nio.file.attribute.FileTime.fromMillis(time));
		Files.setLastModifiedTime(save.resolve("players/player.dat"), java.nio.file.attribute.FileTime.fromMillis(time));
		var roots = new java.util.ArrayList<WorldRoot>(WorldRoots.forSave(save).roots());
		roots.replaceAll(root -> root.rootKind() == WorldRoot.STATISTICS
			? WorldRoot.whole(WorldRoot.STATISTICS, save.resolve("no-stats"), false) : root);

		assertEquals(4704764531942939992L, new WorldBootstrapGeneration(new WorldRoots(roots)).completed());
	}

	@Test
	void refusesToWorkWithoutRoots() {
		assertThrows(NullPointerException.class, () -> new WorldBootstrapGeneration(null));
	}
}
