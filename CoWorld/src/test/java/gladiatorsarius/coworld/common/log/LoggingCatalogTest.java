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
 * which), the component tag at the start of the message, and the level as the section. It reads two shapes of logging:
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
		// The parse refuses a second row for one message, so reading the catalog is the check.
		assertTrue(!catalog().isEmpty(), "the catalog holds no rows");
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
