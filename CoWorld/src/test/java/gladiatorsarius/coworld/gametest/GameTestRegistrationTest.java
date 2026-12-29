package gladiatorsarius.coworld.gametest;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The build writes the game test mod's entrypoints from the sources: a class that declares a {@code @GameTest} method is
 * registered with the server, a class that implements {@code FabricClientGameTest} with the client, and a class under a
 * support package never. A class that stops being registered never runs, and the {@code gametest} gate stays green
 * without it. That silence is what this test is for, now that no one edits the list by hand.
 *
 * <p>It does not repeat the build's rules. The set of classes that declare a test is read with a predicate of its own,
 * a source that mentions {@code @GameTest} at all, and the one support class that is allowed to be left out is named
 * here, so a class the build drops fails this test instead of agreeing with it. The id text is pinned by the example
 * the docs give, and how many ids there are is checked against the server on every run that uses a selector.
 */
class GameTestRegistrationTest {
	private static final Path SOURCES = Path.of("src", "gametest", "java");
	private static final Path MOD_JSON = Path.of("src", "gametest", "resources", "fabric.mod.json");
	private static final String FILES = System.getProperty("coworld.gametest.files");
	private static final String GOLDEN_ID = "coworld-gametest:block_entity_marks_game_test_a_chest_insert_marks_its_chunk";
	private static final Set<String> SUPPORT_TESTS =
		Set.of("gladiatorsarius.coworld.gametest.support.SupportPackageGameTest");
	private static final Pattern ABSTRACT_CLASS = Pattern.compile(
		"(?m)^\\s*(?:(?:public|protected|private|final|sealed|non-sealed|strictfp)\\s+)*abstract\\s+class\\b");
	private static final Pattern CLIENT_TEST = Pattern.compile("implements\\s+[^{]*\\bFabricClientGameTest\\b");

	@Test
	void everyClassThatDeclaresATestIsRegisteredAndNothingElseIs() throws IOException {
		assertTrue(FILES != null, "the build did not pass -Dcoworld.gametest.files");
		Path generated = Path.of(FILES);
		assertTrue(Files.isDirectory(generated), "the build did not write the game test lists to " + generated);
		List<String> registered = lines(generated.resolve("server.txt"));
		List<String> clientRegistered = lines(generated.resolve("client.txt"));
		List<String> ids = lines(generated.resolve("ids.txt"));

		Set<String> raw = new TreeSet<>();
		Set<String> supportTests = new TreeSet<>();
		List<String> implementing = new ArrayList<>();
		for (Path file : sources()) {
			String name = SOURCES.relativize(file).toString();
			String className = name.substring(0, name.length() - ".java".length()).replace('/', '.');
			String code = code(Files.readAllLines(file));
			boolean declares = code.contains("@GameTest");
			if (className.contains(".support.")) {
				if (declares) supportTests.add(className);
				continue;
			}
			if (declares) {
				raw.add(className);
				assertFalse(ABSTRACT_CLASS.matcher(code).find(),
					className + " declares a game test and is abstract, which the build refuses to register");
			}
			if (CLIENT_TEST.matcher(code).find()) implementing.add(className);
		}

		assertEquals(SUPPORT_TESTS, supportTests,
			"the only test a support package may carry is the fixture this test names; a test there never runs: " + supportTests);
		Set<String> expected = new TreeSet<>(raw);
		expected.removeAll(SUPPORT_TESTS);
		assertEquals(expected, new TreeSet<>(registered),
			"the classes that declare a @GameTest method and the classes the build registers differ");
		assertEquals(expected.size(), registered.size(), "the build registers a class twice: " + registered);

		assertFalse(clientRegistered.isEmpty(), "no client game test found under " + SOURCES.toAbsolutePath());
		assertEquals(new TreeSet<>(implementing), new TreeSet<>(clientRegistered),
			"the classes that implement FabricClientGameTest and the classes the build registers for the client differ");
		assertEquals(implementing.size(), clientRegistered.size(),
			"the build registers a client class twice: " + clientRegistered);
		assertTrue(Collections.disjoint(registered, clientRegistered),
			"a class is registered as both a server and a client game test: " + clientRegistered);

		assertTrue(ids.contains(GOLDEN_ID), "the id the docs name is not in the list, so the id shape changed: " + GOLDEN_ID);
		assertTrue(ids.stream().allMatch(id -> id.startsWith("coworld-gametest:")),
			"an id is outside the game test mod's namespace: " + ids);
		assertEquals(ids.size(), new TreeSet<>(ids).size(), "the build writes an id twice: " + ids);

		String modJson = Files.readString(MOD_JSON);
		assertTrue(modJson.contains("__coworld_gametest_entrypoints__"),
			"the mod json lost the server marker the build fills in");
		assertTrue(modJson.contains("__coworld_client_gametest_entrypoints__"),
			"the mod json lost the client marker the build fills in");
		assertFalse(modJson.contains("gladiatorsarius.coworld.gametest."),
			"the mod json lists classes by hand again; the build writes that list from the sources");
	}

	private static List<Path> sources() throws IOException {
		try (Stream<Path> files = Files.walk(SOURCES)) {
			return files.filter(Files::isRegularFile).filter(file -> file.toString().endsWith(".java")).toList();
		}
	}

	private static List<String> lines(Path file) throws IOException {
		return Files.readAllLines(file).stream().map(String::trim).filter(line -> !line.isEmpty()).toList();
	}

	/** The source without its comments, with the line structure kept, so a comment cannot be read as code. */
	private static String code(List<String> lines) {
		String text = String.join("\n", lines);
		Matcher comment = Pattern.compile("(?s)/\\*.*?\\*/").matcher(text);
		return comment.replaceAll(found -> found.group().replaceAll("[^\\n]", " "))
			.replaceAll("(?m)//.*$", "");
	}
}
