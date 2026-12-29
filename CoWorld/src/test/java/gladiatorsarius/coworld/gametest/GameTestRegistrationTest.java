package gladiatorsarius.coworld.gametest;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The build writes the game test mod's entrypoints from the sources: a class that declares a
 * {@code @GameTest} method is registered with the server, a class that implements
 * {@code FabricClientGameTest} with the client, and nothing from a support package at all. A class that
 * declares a test and is not registered never runs, and the {@code gametest} gate stays green without
 * it. That silence is what this test is for, now that no one edits the list by hand.
 */
class GameTestRegistrationTest {
	private static final Path SOURCES = Path.of("src", "gametest", "java");
	private static final Path MOD_JSON = Path.of("src", "gametest", "resources", "fabric.mod.json");
	private static final String GENERATED = System.getProperty("coworld.gametest.entrypoints");

	@Test
	void everyClassThatDeclaresATestIsRegisteredAndNothingElseIs() throws IOException {
		assertTrue(GENERATED != null, "the build did not pass -Dcoworld.gametest.entrypoints");
		Path generated = Path.of(GENERATED);
		assertTrue(Files.isDirectory(generated), "the build did not write the entrypoint lists to " + generated);
		List<String> registered = entrypoints(generated.resolve("server.txt"));
		List<String> clientRegistered = entrypoints(generated.resolve("client.txt"));

		List<String> declaring = new ArrayList<>();
		List<String> implementing = new ArrayList<>();
		List<String> helpers = new ArrayList<>();
		for (Path file : sources()) {
			String name = SOURCES.relativize(file).toString();
			String className = name.substring(0, name.length() - ".java".length()).replace('/', '.');
			List<String> lines = Files.readAllLines(file);
			if (className.contains(".support.")) {
				helpers.add(className);
			} else {
				if (declaresTest(lines)) declaring.add(className);
				if (implementsClientTest(lines)) implementing.add(className);
			}
		}

		assertFalse(declaring.isEmpty(), "no game test class found under " + SOURCES.toAbsolutePath());
		assertEquals(new TreeSet<>(declaring), new TreeSet<>(registered),
			"the classes that declare a @GameTest method and the classes the build registers differ");
		assertEquals(declaring.size(), new TreeSet<>(registered).size(),
			"the build registers a class twice: " + registered);
		assertEquals(new TreeSet<>(implementing), new TreeSet<>(clientRegistered),
			"the classes that implement FabricClientGameTest and the classes the build registers for the client differ");
		assertTrue(Collections.disjoint(helpers, registered),
			"a support helper is registered as a game test entrypoint: " + helpers);
		assertFalse(Files.readString(MOD_JSON).contains("gladiatorsarius.coworld.gametest."),
			"the mod json lists classes by hand again; the build writes that list from the sources");
	}

	private static List<String> sources() throws IOException {
		try (Stream<Path> files = Files.walk(SOURCES)) {
			return files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".java")).toList();
		}
	}

	private static List<String> entrypoints(Path file) throws IOException {
		return Files.readAllLines(file).stream().map(String::trim).filter(line -> !line.isEmpty()).toList();
	}

	/** A test method carries the annotation on its own line, so a line that starts with it declares one. */
	private static boolean declaresTest(List<String> lines) {
		for (String line : lines) {
			if (line.trim().startsWith("@GameTest")) return true;
		}
		return false;
	}

	/** The client game tests are entrypoints by interface, not by annotation. */
	private static boolean implementsClientTest(List<String> lines) {
		for (String line : lines) {
			if (line.contains("implements") && line.contains("FabricClientGameTest")) return true;
		}
		return false;
	}
}
