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
 * The build writes the game test mod's entrypoints and the test ids from the sources: a class that declares a
 * {@code @GameTest} method is registered with the server, a class that implements {@code FabricClientGameTest} with the
 * client, a class under a support package never, and an id is the entrypoint class and method in snake case. A class
 * that declares a test and is not registered never runs, and the {@code gametest} gate stays green without it. That
 * silence is what this test is for, now that no one edits the list by hand.
 */
class GameTestRegistrationTest {
	private static final Path SOURCES = Path.of("src", "gametest", "java");
	private static final Path MOD_JSON = Path.of("src", "gametest", "resources", "fabric.mod.json");
	private static final String FILES = System.getProperty("coworld.gametest.files");

	@Test
	void everyClassThatDeclaresATestIsRegisteredAndNothingElseIs() throws IOException {
		assertTrue(FILES != null, "the build did not pass -Dcoworld.gametest.files");
		Path generated = Path.of(FILES);
		assertTrue(Files.isDirectory(generated), "the build did not write the game test lists to " + generated);
		List<String> registered = lines(generated.resolve("server.txt"));
		List<String> clientRegistered = lines(generated.resolve("client.txt"));
		List<String> ids = lines(generated.resolve("ids.txt"));

		List<String> declaring = new ArrayList<>();
		List<String> implementing = new ArrayList<>();
		List<String> helpers = new ArrayList<>();
		int methodCount = 0;
		for (Path file : sources()) {
			String name = SOURCES.relativize(file).toString();
			String className = name.substring(0, name.length() - ".java".length()).replace('/', '.');
			List<String> lines = Files.readAllLines(file);
			if (className.contains(".support.")) {
				helpers.add(className);
				continue;
			}
			int methods = declaredTests(lines);
			if (methods > 0) declaring.add(className);
			methodCount += methods;
			if (implementsClientTest(lines)) implementing.add(className);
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
		assertEquals(methodCount, ids.size(),
			"the build wrote " + ids.size() + " ids for " + methodCount + " @GameTest methods");
		assertEquals(ids.size(), new TreeSet<>(ids).size(), "the build writes an id twice: " + ids);
		assertTrue(ids.stream().allMatch(id -> id.startsWith("coworld-gametest:")),
			"an id is outside the game test mod's namespace: " + ids);
		assertFalse(Files.readString(MOD_JSON).contains("gladiatorsarius.coworld.gametest."),
			"the mod json lists classes by hand again; the build writes that list from the sources");
		assertTrue(Files.readString(MOD_JSON).contains("__coworld_gametest_entrypoints__"),
			"the mod json lost the marker the build fills in");
	}

	private static List<Path> sources() throws IOException {
		try (Stream<Path> files = Files.walk(SOURCES)) {
			return files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".java")).toList();
		}
	}

	private static List<String> lines(Path file) throws IOException {
		return Files.readAllLines(file).stream().map(String::trim).filter(line -> !line.isEmpty()).toList();
	}

	/**
	 * A test method carries the annotation on its own line, and the annotation may wrap over several. A method the
	 * annotation marks {@code manualOnly} is one the server leaves out of a selection, so the build writes no id for
	 * it and this count skips it too.
	 */
	private static int declaredTests(List<String> lines) {
		int count = 0;
		for (int i = 0; i < lines.size(); i++) {
			if (!lines.get(i).trim().startsWith("@GameTest")) continue;
			StringBuilder annotation = new StringBuilder(lines.get(i));
			int open = occurrences(annotation, '(');
			int close = occurrences(annotation, ')');
			int end = i;
			while (open > close && end + 1 < lines.size()) {
				end++;
				annotation.append(' ').append(lines.get(end));
				open += occurrences(lines.get(end), '(');
				close += occurrences(lines.get(end), ')');
			}
			if (!annotation.toString().matches("(?s).*manualOnly\\s*=\\s*true.*")) count++;
			i = end;
		}
		return count;
	}

	private static int occurrences(CharSequence text, char character) {
		int total = 0;
		for (int i = 0; i < text.length(); i++) {
			if (text.charAt(i) == character) total++;
		}
		return total;
	}

	/** The client game tests are entrypoints by interface, not by annotation. */
	private static boolean implementsClientTest(List<String> lines) {
		for (String line : lines) {
			if (line.contains("implements") && line.contains("FabricClientGameTest")) return true;
		}
		return false;
	}
}
