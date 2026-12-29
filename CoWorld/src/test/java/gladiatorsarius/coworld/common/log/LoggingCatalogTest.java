package gladiatorsarius.coworld.common.log;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code docs/loggingmessages.md} against the lines the code emits.
 *
 * <p>The catalog is the only place an operator can look up what a line means, and it is written by hand while the code
 * that logs is edited by hand too, so the two drift: a message is reworded, a level is changed, a component is renamed,
 * a line is deleted. This test reads every log call in {@code src/main} and {@code src/client} and the catalog, and
 * fails on a line that is logged but not listed, a row that nothing logs any more, a row in the wrong section for the
 * level it is logged at, and a row that names something other than the module's logger.
 *
 * <p>It repeats the rules {@code docs/logging.md} states and no more: one logger per module (the file's package decides
 * which), the component tag at the start of every component message, the level as the section, and no secret or token
 * in any argument. It reads two shapes of logging:
 * a {@code CoWorldLog} call and a line the sub-server relay builds through {@code log.line}, which carries the
 * {@code [subserver]} tag constant the scan cannot resolve and is therefore read as that tag. Two exemptions are named
 * here rather than inferred: a message that is only {@code {}} is a relay whose text is built elsewhere (the client's
 * two sinks and the child-output relay), and the catalog's {@code {child line}} row documents the child's own output,
 * which the child writes and this code only passes on.
 */
class LoggingCatalogTest {
	private static final List<Path> SOURCES = List.of(Path.of("src", "main", "java"), Path.of("src", "client", "java"));
	private static final Path CATALOG = Path.of("..", "docs", "loggingmessages.md");
	private static final String NORMAL = "Normal";
	private static final String DEBUG = "Debug";
	private static final String WARNINGS = "Warnings and errors (always shown)";
	private static final String SUB_SERVER_TAG = "subserver";
	private static final String RELAY = "{}";
	private static final String CHILD_LINE = "{child line}";
	/** What a log line may never carry, matched case-insensitively in a call's whole argument list. */
	private static final List<String> SECRETS = List.of("token", "secret", "password", "credential", "apikey",
		"api_key", "privatekey", "private_key");

	/** One emitted message: the module's logger, the component tag, the format string and the level it is logged at. */
	private record Emitted(String logger, String tag, String message, String level, String site) {
		String key() {
			return logger + " | " + (tag == null ? "—" : "[" + tag + "]") + " | " + message;
		}
	}

	/** One catalog row: the same three fields and the section it is listed in. */
	private record Row(String logger, String tag, String message, String section, int line) {
		String key() {
			return logger + " | " + (tag == null ? "—" : "[" + tag + "]") + " | " + message;
		}
	}

	@Test
	void everyLineTheCodeEmitsIsListedInTheCatalog() throws IOException {
		Map<String, Emitted> emitted = emitted();
		Map<String, Row> rows = catalog();
		List<String> missing = new ArrayList<>();
		for (Emitted line : emitted.values()) {
			if (!rows.containsKey(line.key())) {
				missing.add(line.key() + "   at " + line.site());
			}
		}
		assertTrue(missing.isEmpty(), "logged but not listed in " + CATALOG + ":\n" + String.join("\n", missing));
	}

	@Test
	void noRowStandsForALineTheCodeNoLongerEmits() throws IOException {
		Map<String, Emitted> emitted = emitted();
		Map<String, Row> rows = catalog();
		List<String> stale = new ArrayList<>();
		for (Row row : rows.values()) {
			if (row.message().equals(CHILD_LINE)) {
				// The child process writes this line itself; the relay is exempt, so the row is allowed to stay.
				continue;
			}
			if (!emitted.containsKey(row.key())) {
				stale.add(row.key() + "   at " + CATALOG + ":" + row.line());
			}
		}
		assertTrue(stale.isEmpty(), "listed in " + CATALOG + " but no longer logged:\n" + String.join("\n", stale));
	}

	@Test
	void everyRowIsInTheSectionOfTheLevelItIsLoggedAt() throws IOException {
		Map<String, Emitted> emitted = emitted();
		Map<String, Row> rows = catalog();
		List<String> wrong = new ArrayList<>();
		for (Row row : rows.values()) {
			Emitted line = emitted.get(row.key());
			if (line == null || row.message().equals(CHILD_LINE)) {
				continue;
			}
			String section = sectionOf(line.level());
			if (!row.section().equals(section)) {
				wrong.add(row.key() + "   logged at " + line.level() + ", so it belongs under " + section
					+ " but is under " + row.section() + "   at " + CATALOG + ":" + row.line());
			}
		}
		assertTrue(wrong.isEmpty(), "listed at the wrong level:\n" + String.join("\n", wrong));
	}

	@Test
	void noMessageIsListedTwice() throws IOException {
		// Read here rather than through catalog(), which refuses a duplicate by itself: this test has to fail on the
		// document, not on the helper.
		Map<String, Integer> firstLine = new LinkedHashMap<>();
		List<String> duplicates = new ArrayList<>();
		int lineNumber = 0;
		for (String line : Files.readAllLines(CATALOG, StandardCharsets.UTF_8)) {
			lineNumber++;
			String trimmed = line.trim();
			if (!trimmed.startsWith("|")) {
				continue;
			}
			String[] cells = trimmed.split("\\|", -1);
			if (cells.length < 4) {
				continue;
			}
			String logger = unquote(cells[1]);
			if (logger.equals("Logger") || logger.startsWith("---")) {
				continue;
			}
			String key = logger + " | " + unquote(cells[2]) + " | " + normalise(unquote(cells[3]));
			Integer first = firstLine.putIfAbsent(key, lineNumber);
			if (first != null) {
				duplicates.add(key + "   at " + CATALOG + ":" + first + " and " + lineNumber);
			}
		}
		assertTrue(duplicates.isEmpty(), "listed more than once:\n" + String.join("\n", duplicates));
		assertTrue(!firstLine.isEmpty(), "the catalog holds no rows");
	}

	@Test
	void theLoggerAModuleUsesIsTheOneItsPackageNames() throws IOException {
		// A server class that imports the client's logger writes its lines under the client module, which is both a
		// wrong catalog row and a line that appears in a place the server's own log level does not reach.
		List<String> wrong = new ArrayList<>();
		for (Path root : SOURCES) {
			for (Path file : javaFiles(root)) {
				String source = Files.readString(file, StandardCharsets.UTF_8);
				if (!source.contains("CoWorldLog.") || file.getFileName().toString().equals("CoWorldLog.java")) {
					continue;
				}
				String logger = loggerOf(root.relativize(file).toString().replace('\\', '/'));
				String expected = "import gladiatorsarius.coworld." + module(logger) + ".log.CoWorldLog;";
				if (!source.contains(expected)) {
					wrong.add(file + " logs through another module's CoWorldLog, expected " + expected);
				}
			}
		}
		assertTrue(wrong.isEmpty(), "a class logs through a logger its package does not own:\n" + String.join("\n", wrong));
	}

	/** The package segment that owns a module's logger: {@code CoWorldServer} is {@code server}. */
	private static String module(String logger) {
		return switch (logger) {
			case "CoWorldServer" -> "server";
			case "CoWorldClient" -> "client";
			default -> "common";
		};
	}

	@Test
	void onlyTheModuleLoadingLinesCarryNoComponentTag() throws IOException {
		// The tag is how an operator filters one component's lines out of a busy log, so every message a component
		// writes starts with it. The one line that carries none is the loading line, which docs/logging.md says is
		// identified by its logger instead.
		Set<String> untagged = new TreeSet<>();
		for (Emitted line : emitted().values()) {
			if (line.tag() == null) {
				untagged.add(line.logger() + " | " + line.message());
			}
		}
		Set<String> expected = new TreeSet<>(Set.of("CoWorldCommon | Common loading",
			"CoWorldClient | Client loading", "CoWorldServer | Server loading"));
		assertEquals(expected, untagged, "a log line carries no component tag, so it cannot be filtered by component");
	}

	@Test
	void noLogCallNamesASecret() throws IOException {
		// A token, a password or a key in a log line is a leak the operator cannot take back, so the argument list of
		// every call is read whole, not only its format string.
		List<String> leaks = new ArrayList<>();
		for (Path root : SOURCES) {
			for (Path file : javaFiles(root)) {
				String source = Files.readString(file, StandardCharsets.UTF_8);
				for (String pattern : new String[] {"CoWorldLog\\.(info|debug|warn|error)\\s*\\(", "\\blog\\.line\\s*\\(",
						"\\bpump\\.offer\\s*\\("}) {
					java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(pattern).matcher(source);
					while (matcher.find()) {
						String call = source.substring(matcher.start(), endOfCall(source, matcher.end() - 1));
						String lower = call.toLowerCase(java.util.Locale.ROOT);
						for (String secret : SECRETS) {
							if (lower.contains(secret)) {
								leaks.add(file + ":" + lineOf(source, matcher.start()) + " names " + secret + ": " + call);
							}
						}
					}
				}
			}
		}
		assertTrue(leaks.isEmpty(), "a log call carries something that looks like a secret:\n" + String.join("\n", leaks));
	}

	/** The end of a call: the parenthesis that closes the one it starts at, with string literals stepped over. */
	private static int endOfCall(String source, int openParen) {
		int depth = 0;
		int index = openParen;
		while (index < source.length()) {
			char current = source.charAt(index);
			if (current == '"') {
				int end = endOfLiteral(source, index);
				if (end < 0) {
					return source.length();
				}
				index = end + 1;
				continue;
			}
			if (current == '(') {
				depth++;
			} else if (current == ')') {
				depth--;
				if (depth == 0) {
					return index + 1;
				}
			}
			index++;
		}
		return source.length();
	}

	/** The section a level belongs in: a warning or an error is always shown, an info line is normal. */
	private static String sectionOf(String level) {
		return switch (level) {
			case "info" -> NORMAL;
			case "warn", "error" -> WARNINGS;
			default -> DEBUG;
		};
	}

	private static int rank(String level) {
		return switch (level) {
			case "error" -> 3;
			case "warn" -> 2;
			case "info" -> 1;
			default -> 0;
		};
	}

	/** Every emitted message, keyed by the row it needs, at the highest level any of its sites logs it. */
	private static Map<String, Emitted> emitted() throws IOException {
		Map<String, Emitted> lines = new LinkedHashMap<>();
		for (Path root : SOURCES) {
			for (Path file : javaFiles(root)) {
				String source = Files.readString(file, StandardCharsets.UTF_8);
				String logger = loggerOf(root.relativize(file).toString().replace('\\', '/'));
				collect(lines, source, file, "CoWorldLog\\.(info|debug|warn|error)\\s*\\(", logger, false);
				collect(lines, source, file, "\\blog\\.line\\s*\\(", logger, true);
				collect(lines, source, file, "\\bpump\\.offer\\s*\\(", logger, true);
			}
		}
		return lines;
	}

	private static void collect(Map<String, Emitted> lines, String source, Path file, String pattern, String logger,
			boolean relayed) {
		java.util.regex.Matcher matcher = java.util.regex.Pattern.compile(pattern).matcher(source);
		while (matcher.find()) {
			String level = relayed ? "debug" : matcher.group(1);
			Template template = template(source, matcher.end(), relayed);
			if (template == null || template.message().equals(RELAY)) {
				// A message that is only a placeholder is a relay: the text is built where it is passed in.
				continue;
			}
			// Every relayed line goes out through the sub-server process's own sink, which prefixes its tag.
			String tag = relayed ? SUB_SERVER_TAG : template.tag();
			String site = file + ":" + lineOf(source, matcher.start());
			Emitted line = new Emitted(logger, tag, template.message(), level, site);
			Emitted seen = lines.get(line.key());
			if (seen == null) {
				lines.put(line.key(), line);
			} else if (rank(level) > rank(seen.level())) {
				// A message logged at two levels belongs to the loudest one: that is the one always shown.
				lines.put(line.key(), new Emitted(logger, tag, template.message(), level, seen.site()));
			}
		}
	}

	/** The module logger a file logs through, from the package it lives in. */
	private static String loggerOf(String path) {
		if (path.contains("/server/")) {
			return "CoWorldServer";
		}
		if (path.contains("/client/")) {
			return "CoWorldClient";
		}
		return "CoWorldCommon";
	}

	private record Template(String tag, String message) {
	}

	/**
	 * The format string a call starts with: its leading string literals with one placeholder for each value between
	 * them, split into the component tag and the rest. A call whose first argument is not a literal has no template.
	 */
	private static Template template(String source, int start, boolean relayed) {
		List<String> parts = new ArrayList<>();
		int index = start;
		boolean literal = false;
		while (index < source.length()) {
			index = skipSpace(source, index);
			if (index >= source.length()) {
				break;
			}
			if (source.charAt(index) == '"') {
				int end = endOfLiteral(source, index);
				if (end < 0) {
					return null;
				}
				parts.add(source.substring(index + 1, end).replace("\\\"", "\"").replace("\\\\", "\\"));
				literal = true;
				index = end + 1;
			} else {
				int end = endOfValue(source, index);
				if (!parts.isEmpty() && parts.get(parts.size() - 1).equals("{}")) {
					// Two values in a row are one placeholder, so a concatenation of values reads as one hole.
					index = end;
				} else {
					parts.add("{}");
					index = end;
				}
			}
			index = skipSpace(source, index);
			if (index < source.length() && source.charAt(index) == '+') {
				index++;
				continue;
			}
			break;
		}
		if (!literal) {
			return null;
		}
		StringBuilder text = new StringBuilder();
		for (String part : parts) {
			text.append(part);
		}
		String message = normalise(text.toString());
		String tag = null;
		if (message.startsWith("[") && message.indexOf(']') > 1) {
			int close = message.indexOf(']');
			tag = message.substring(1, close);
			message = message.substring(close + 1).trim();
		}
		if (relayed && message.startsWith("{} ")) {
			// The sub-server relay passes its tag constant first, which the scan cannot resolve.
			message = message.substring(3);
		}
		return new Template(tag, normalise(message));
	}

	private static int endOfLiteral(String source, int start) {
		int index = start + 1;
		while (index < source.length()) {
			char current = source.charAt(index);
			if (current == '\\') {
				index += 2;
				continue;
			}
			if (current == '"') {
				return index;
			}
			index++;
		}
		return -1;
	}

	/** The end of one argument expression: the next top-level plus or the closing parenthesis of the call. */
	private static int endOfValue(String source, int start) {
		int index = start;
		int depth = 0;
		while (index < source.length()) {
			char current = source.charAt(index);
			if (current == '(' || current == '[' || current == '{') {
				depth++;
			} else if (current == ')' || current == ']' || current == '}') {
				if (depth == 0) {
					return index;
				}
				depth--;
			} else if (current == '+' && depth == 0) {
				return index;
			}
			index++;
		}
		return index;
	}

	private static int skipSpace(String source, int index) {
		while (index < source.length() && Character.isWhitespace(source.charAt(index))) {
			index++;
		}
		return index;
	}

	private static int lineOf(String source, int offset) {
		int line = 1;
		for (int index = 0; index < offset && index < source.length(); index++) {
			if (source.charAt(index) == '\n') {
				line++;
			}
		}
		return line;
	}

	private static String normalise(String text) {
		return text.trim().replaceAll("\\s+", " ");
	}

	/** Every catalog row, keyed the same way an emitted line is, from the three sections of the document. */
	private static Map<String, Row> catalog() throws IOException {
		Map<String, Row> rows = new TreeMap<>();
		String section = null;
		int lineNumber = 0;
		for (String line : Files.readAllLines(CATALOG, StandardCharsets.UTF_8)) {
			lineNumber++;
			String trimmed = line.trim();
			if (trimmed.startsWith("## ")) {
				section = trimmed.substring(3).trim();
				continue;
			}
			if (!trimmed.startsWith("|")) {
				continue;
			}
			String[] cells = trimmed.split("\\|", -1);
			if (cells.length < 4) {
				continue;
			}
			String logger = unquote(cells[1]);
			String tag = unquote(cells[2]);
			String message = unquote(cells[3]);
			if (logger.equals("Logger") || logger.startsWith("---")) {
				continue;
			}
			assertTrue(section != null, "a row sits outside every section: " + CATALOG + ":" + lineNumber);
			Row row = new Row(logger, tag.equals("—") ? null : stripBrackets(tag), normalise(message), section, lineNumber);
			Row duplicate = rows.put(row.key(), row);
			if (duplicate != null) {
				throw new AssertionError("two rows for one message: " + row.key() + "   at " + CATALOG + ":"
					+ duplicate.line() + " and " + lineNumber);
			}
		}
		assertTrue(!rows.isEmpty(), "the catalog holds no rows: " + CATALOG.toAbsolutePath());
		return rows;
	}

	private static String stripBrackets(String tag) {
		return tag.startsWith("[") && tag.endsWith("]") ? tag.substring(1, tag.length() - 1) : tag;
	}

	private static String unquote(String cell) {
		String text = cell.trim();
		if (text.startsWith("`") && text.endsWith("`") && text.length() >= 2) {
			text = text.substring(1, text.length() - 1);
		}
		return text.trim();
	}

	private static Set<Path> javaFiles(Path root) throws IOException {
		Set<Path> files = new TreeSet<>();
		try (Stream<Path> walk = Files.walk(root)) {
			walk.filter(path -> path.toString().endsWith(".java")).forEach(files::add);
		}
		return files;
	}
}
