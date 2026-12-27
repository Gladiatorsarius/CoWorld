package gladiatorsarius.coworld.gametest;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every game test class has to be listed in the gametest module's entrypoints, or the game test server never runs it
 * and the {@code gametest} gate stays green without it. That silence is what this test is for.
 */
class GameTestRegistrationTest {
	private static final Path SOURCES = Path.of("src", "gametest", "java");
	private static final Path MOD_JSON = Path.of("src", "gametest", "resources", "fabric.mod.json");

	@Test
	void everyGameTestClassIsRegisteredWithTheGameTestServer() throws IOException {
		String declared = Files.readString(MOD_JSON);
		List<String> missing = new ArrayList<>();
		List<String> sources;
		try (Stream<Path> files = Files.walk(SOURCES)) {
			sources = files.filter(Files::isRegularFile)
				.map(SOURCES::relativize)
				.map(Path::toString)
				.filter(name -> name.endsWith(".java"))
				.map(name -> name.substring(0, name.length() - ".java".length()).replace('/', '.'))
				.toList();
		}

		assertTrue(!sources.isEmpty(), "no game test sources found under " + SOURCES.toAbsolutePath());
		for (String source : sources) {
			if (!declared.contains(source)) missing.add(source);
		}

		assertTrue(missing.isEmpty(), "these game test classes are not in " + MOD_JSON
			+ ", so the game test server never runs them: " + missing);
	}
}
