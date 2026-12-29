package gladiatorsarius.coworld.gametest;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The build writes the game test mod's entrypoints and the test ids from the sources: a class that declares a
 * {@code @GameTest} method is registered with the server, a class that implements {@code FabricClientGameTest} with the
 * client, a class under a support package or an abstract class never, and an id is the entrypoint class and method in
 * snake case. A class that declares a test and is not registered never runs, and the {@code gametest} gate stays green
 * without it. That silence is what this test is for, now that no one edits the list by hand.
 *
 * <p>The rules here are written on the source text rather than line by line, and the abstract rule is anchored on the
 * declaration, so this test cross-checks the build instead of repeating it: a build rule that reads a comment, or a
 * line on its own, disagrees here.
 */
class GameTestRegistrationTest {
	private static final Path SOURCES = Path.of("src", "gametest", "java");
	private static final Path MOD_JSON = Path.of("src", "gametest", "resources", "fabric.mod.json");
	private static final String FILES = System.getProperty("coworld.gametest.files");
	private static final Pattern TEST_ANNOTATION = Pattern.compile("(?m)^[ \t]*@GameTest\\b");
	private static final Pattern METHOD = Pattern.compile("([A-Za-z_$][A-Za-z0-9_$]*)\\s*\\(");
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

		List<String> declaring = new ArrayList<>();
		List<String> implementing = new ArrayList<>();
		List<String> helpers = new ArrayList<>();
		Set<String> derivedIds = new TreeSet<>();
		for (Path file : sources()) {
			String name = SOURCES.relativize(file).toString();
			String className = name.substring(0, name.length() - ".java".length()).replace('/', '.');
			String code = code(Files.readAllLines(file));
			if (className.contains(".support.")) {
				helpers.add(className);
				continue;
			}
			if (ABSTRACT_CLASS.matcher(code).find()) continue;
			List<DeclaredTest> methods = declaredTests(code);
			if (!methods.isEmpty()) declaring.add(className);
			String simple = className.substring(className.lastIndexOf('.') + 1);
			for (DeclaredTest method : methods) {
				if (!method.manualOnly()) derivedIds.add("coworld-gametest:" + camelToSnake(simple + "_" + method.name()));
			}
			if (CLIENT_TEST.matcher(code).find()) implementing.add(className);
		}

		assertFalse(declaring.isEmpty(), "no game test class found under " + SOURCES.toAbsolutePath());
		assertEquals(new TreeSet<>(declaring), new TreeSet<>(registered),
			"the classes that declare a @GameTest method and the classes the build registers differ");
		assertEquals(declaring.size(), registered.size(), "the build registers a class twice: " + registered);
		assertFalse(clientRegistered.isEmpty(), "no client game test found under " + SOURCES.toAbsolutePath());
		assertEquals(new TreeSet<>(implementing), new TreeSet<>(clientRegistered),
			"the classes that implement FabricClientGameTest and the classes the build registers for the client differ");
		assertEquals(implementing.size(), clientRegistered.size(),
			"the build registers a client class twice: " + clientRegistered);
		assertTrue(Collections.disjoint(helpers, registered),
			"a support helper is registered as a game test entrypoint: " + helpers);
		assertTrue(Collections.disjoint(registered, clientRegistered),
			"a class is registered as both a server and a client game test: " + clientRegistered);
		assertEquals(derivedIds, new TreeSet<>(ids), "the ids the sources imply and the ids the build wrote differ");
		assertEquals(ids.size(), derivedIds.size(), "the build writes an id twice: " + ids);
		assertTrue(ids.stream().allMatch(id -> id.startsWith("coworld-gametest:")),
			"an id is outside the game test mod's namespace: " + ids);

		String modJson = Files.readString(MOD_JSON);
		assertTrue(modJson.contains("__coworld_gametest_entrypoints__"),
			"the mod json lost the server marker the build fills in");
		assertTrue(modJson.contains("__coworld_client_gametest_entrypoints__"),
			"the mod json lost the client marker the build fills in");
		assertFalse(modJson.matches("(?s).*\\[\\s*\\].*"), "the mod json holds an empty entrypoint list");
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

	/**
	 * The tests the source declares: one entry per {@code @GameTest}, with the method name and whether the annotation
	 * marks it {@code manualOnly}. The annotation may carry arguments over several lines, another annotation may follow
	 * it, and the signature may start on a later line or on the annotation's own line.
	 */
	private static List<DeclaredTest> declaredTests(String code) {
		List<DeclaredTest> tests = new ArrayList<>();
		Matcher annotation = TEST_ANNOTATION.matcher(code);
		while (annotation.find()) {
			int cursor = annotation.end();
			String args = "";
			int open = skipSpace(code, cursor);
			if (open < code.length() && code.charAt(open) == '(') {
				int close = matchingParen(code, open);
				if (close < 0) break;
				args = code.substring(open, close + 1);
				cursor = close + 1;
			}
			while (true) {
				int next = skipSpace(code, cursor);
				if (next >= code.length() || code.charAt(next) != '@') break;
				int name = next + 1;
				while (name < code.length() && (Character.isLetterOrDigit(code.charAt(name))
					|| code.charAt(name) == '_' || code.charAt(name) == '.' || code.charAt(name) == '$')) name++;
				int after = skipSpace(code, name);
				if (after < code.length() && code.charAt(after) == '(') {
					int close = matchingParen(code, after);
					if (close < 0) break;
					cursor = close + 1;
				} else {
					cursor = name;
				}
			}
			Matcher method = METHOD.matcher(code);
			method.region(cursor, code.length());
			if (method.find()) {
				tests.add(new DeclaredTest(method.group(1), args.matches("(?s).*manualOnly\\s*=\\s*true.*")));
			}
		}
		return tests;
	}

	private static int skipSpace(String code, int from) {
		int index = from;
		while (index < code.length() && Character.isWhitespace(code.charAt(index))) index++;
		return index;
	}

	private static int matchingParen(String code, int open) {
		int depth = 0;
		for (int i = open; i < code.length(); i++) {
			char character = code.charAt(i);
			if (character == '(') {
				depth++;
			} else if (character == ')') {
				depth--;
				if (depth == 0) return i;
			}
		}
		return -1;
	}

	/** The id the server derives from an entrypoint class and a method, in the mod's namespace. */
	private static String camelToSnake(String input) {
		return input.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
	}

	private record DeclaredTest(String name, boolean manualOnly) {
	}
}
