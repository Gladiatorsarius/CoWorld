package gladiatorsarius.coworld.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GameTestEntrypointsTest {
	private static final String SERVER_MARKER = "\"__coworld_gametest_entrypoints__\"";
	private static final String CLIENT_MARKER = "\"__coworld_client_gametest_entrypoints__\"";

	@TempDir
	Path directory;

	@Test
	void bothMarkersAreFilledFromTheLists() throws IOException {
		write(GameTestFiles.SERVER, List.of("demo.OneGameTest", "demo.TwoGameTest"));
		write(GameTestFiles.CLIENT, List.of("demo.ClientGameTest"));
		GameTestEntrypoints filter = new GameTestEntrypoints(directory.toFile(), SERVER_MARKER, CLIENT_MARKER);

		assertEquals("    \"fabric-gametest\": [\"demo.OneGameTest\", \"demo.TwoGameTest\"],",
			filter.transform("    \"fabric-gametest\": [" + SERVER_MARKER + "],"));
		assertEquals("    \"fabric-client-gametest\": [\"demo.ClientGameTest\"]",
			filter.transform("    \"fabric-client-gametest\": [" + CLIENT_MARKER + "]"));
	}

	@Test
	void anEmptyListGivesAnEmptyArray() throws IOException {
		write(GameTestFiles.SERVER, List.of());
		write(GameTestFiles.CLIENT, List.of());
		GameTestEntrypoints filter = new GameTestEntrypoints(directory.toFile(), SERVER_MARKER, CLIENT_MARKER);

		assertEquals("    \"fabric-gametest\": [],",
			filter.transform("    \"fabric-gametest\": [" + SERVER_MARKER + "],"));
	}

	@Test
	void aMarkerThatSurvivesThrows() throws IOException {
		write(GameTestFiles.SERVER, List.of("demo.OneGameTest"));
		write(GameTestFiles.CLIENT, List.of("demo.ClientGameTest"));
		GameTestEntrypoints filter = new GameTestEntrypoints(directory.toFile(), SERVER_MARKER, CLIENT_MARKER);

		assertThrows(IllegalStateException.class,
			() -> filter.transform("    \"fabric-gametest\": [\"__coworld_something_else__\"]"));
	}

	@Test
	void aMissingListThrows() {
		GameTestEntrypoints filter = new GameTestEntrypoints(directory.toFile(), SERVER_MARKER, CLIENT_MARKER);

		assertThrows(UncheckedIOException.class,
			() -> filter.transform("    \"fabric-gametest\": [" + SERVER_MARKER + "],"));
	}

	private void write(String name, List<String> lines) throws IOException {
		Files.writeString(directory.resolve(name), String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
	}
}
