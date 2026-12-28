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
		var generation = new WorldBootstrapGeneration(WorldRoots.forSave(save));

		assertEquals(generation.completed(), generation.completed());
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

	@Test
	void refusesToWorkWithoutRoots() {
		assertThrows(NullPointerException.class, () -> new WorldBootstrapGeneration(null));
	}
}
