package gladiatorsarius.coworld.build;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The one scan of the game test sources. It produces the three lists the build needs: the classes registered with the
 * server, the classes registered with the client, and the test ids.
 *
 * <p>The shape it reads is the shape the sources use: {@code @GameTest} at the start of a line, optional arguments on
 * that line, and the method signature on that line or on the next one. The class rules are read at column 0, so a
 * declaration inside a method body or a string is not taken for the class the file declares, at the cost of an
 * indented nested class, which a game test class never is. The annotation is read unqualified, so
 * {@code @net.minecraft.gametest.framework.GameTest} is not seen. Anything else fails
 * with the class and the line instead of being read the wrong way, so a source that grows a shape the scan does not know is a build error rather
 * than a test that quietly stops running.
 */
public final class GameTestScan {
	/** A class under this package is a helper for tests and never an entrypoint. */
	public static final String SUPPORT_PACKAGE = ".support.";

	private static final Pattern ANNOTATION = Pattern.compile("(?m)^[ \t]*@GameTest\\b");
	private static final Pattern METHOD = Pattern.compile("([A-Za-z_$][A-Za-z0-9_$]*)\\s*\\(");
	private static final Pattern ABSTRACT_CLASS = Pattern.compile(
		"(?m)^(?:(?:public|protected|private|final|sealed|non-sealed|strictfp)\\s+)*abstract\\s+class\\b");
	private static final Pattern EXTENDS = Pattern.compile(
		"(?m)^(?:(?:public|protected|private|final|sealed|non-sealed|strictfp|abstract)\\s+)*class\\s+"
			+ "[A-Za-z0-9_$]+(?:\\s*<[^>]*>)?\\s+extends\\s+([A-Za-z0-9_$.]+)");
	private static final Pattern CLIENT_TEST = Pattern.compile("implements\\s+[^{]*\\bFabricClientGameTest\\b");
	private static final Pattern MANUAL_ONLY = Pattern.compile("manualOnly\\s*=\\s*true");
	private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/");

	private GameTestScan() {
	}

	public record Result(List<String> server, List<String> client, List<String> ids) {
	}

	/** A test a class declares: its name, and the line its {@code @GameTest} sits on. */
	private record Declared(String name, int line) {
	}

	public static Result scan(Path sourceRoot, List<File> sources, String modId) {
		List<File> ordered = new ArrayList<>(sources);
		ordered.sort(Comparator.comparing(File::getPath));
		Map<String, String> codes = new LinkedHashMap<>();
		for (File source : ordered) {
			String className = className(sourceRoot, source);
			if (className.contains(SUPPORT_PACKAGE)) continue;
			codes.put(className, code(read(source)));
		}

		Map<String, List<Declared>> declared = new LinkedHashMap<>();
		Set<String> testClasses = new TreeSet<>();
		for (Map.Entry<String, String> entry : codes.entrySet()) {
			List<Declared> methods = methods(entry.getKey(), entry.getValue());
			declared.put(entry.getKey(), methods);
			if (!methods.isEmpty()) testClasses.add(simpleName(entry.getKey()));
		}

		Set<String> server = new TreeSet<>();
		Set<String> client = new TreeSet<>();
		Set<String> ids = new TreeSet<>();
		Map<String, String> idOwners = new LinkedHashMap<>();
		for (Map.Entry<String, String> entry : codes.entrySet()) {
			String className = entry.getKey();
			String text = entry.getValue();
			List<Declared> methods = declared.get(className);
			if (ABSTRACT_CLASS.matcher(text).find()) {
				if (!methods.isEmpty()) {
					throw new IllegalStateException(className + " is abstract and declares a game test on line "
						+ methods.get(0).line() + ": the server instantiates every entrypoint class,"
						+ " so declare the test in a concrete class");
				}
				continue;
			}
			Matcher parent = EXTENDS.matcher(text);
			if (parent.find() && testClasses.contains(simpleName(parent.group(1)))) {
				throw new IllegalStateException(className + " extends " + parent.group(1) + ", which declares game"
					+ " tests, on line " + lineNumber(text, parent.start()) + ": the scan does not follow inherited"
					+ " @GameTest methods, so declare the test in the class that is registered");
			}
			if (!methods.isEmpty()) server.add(className);
			if (CLIENT_TEST.matcher(text).find()) client.add(className);
			for (Declared method : methods) {
				String id = modId + ":" + camelToSnake(simpleName(className) + "_" + method.name());
				String owner = idOwners.putIfAbsent(id, className);
				if (owner != null) {
					throw new IllegalStateException(className + " and " + owner + " both produce the id " + id
						+ ", and the server runs one test per id, so one of them would never run: give the classes"
						+ " different simple names");
				}
				ids.add(id);
			}
		}
		return new Result(List.copyOf(server), List.copyOf(client), List.copyOf(ids));
	}

	/** The source without its comments, with the line structure kept: a comment cannot be read as code. */
	private static String code(String text) {
		Matcher comment = COMMENT.matcher(text);
		return comment.replaceAll(found -> found.group().replaceAll("[^\\n]", " "))
			.replaceAll("(?m)//.*$", "");
	}

	/** The tests a class declares, in source order. */
	private static List<Declared> methods(String className, String code) {
		List<Declared> methods = new ArrayList<>();
		Matcher annotation = ANNOTATION.matcher(code);
		while (annotation.find()) {
			int lineEnd = code.indexOf('\n', annotation.end());
			if (lineEnd < 0) lineEnd = code.length();
			String line = code.substring(annotation.start(), lineEnd);
			int cursor = skipSpace(line, annotation.end() - annotation.start());
			if (cursor < line.length() && line.charAt(cursor) == '(') {
				int close = matchingParen(line, cursor);
				if (close < 0) {
					throw new IllegalStateException(className + ": the @GameTest arguments must close on the same line"
						+ " as the annotation, on line " + lineNumber(code, annotation.start()));
				}
				String args = line.substring(cursor, close + 1);
				if (MANUAL_ONLY.matcher(args).find()) {
					throw new IllegalStateException(className + ": manualOnly = true is not supported, because the build"
						+ " writes an id for every @GameTest method and the server leaves a manual test out of a selection,"
						+ " on line " + lineNumber(code, annotation.start())
						+ ": drop the argument or teach the scan to skip it");
				}
				cursor = close + 1;
			}
			int afterArgs = skipSpace(line, cursor);
			if (afterArgs < line.length() && line.charAt(afterArgs) == '@') {
				throw new IllegalStateException(className + ": an annotation between @GameTest and its method is not"
					+ " supported, on line " + lineNumber(code, annotation.start()) + ": " + line.substring(afterArgs).trim());
			}
			String method = methodName(line.substring(cursor));
			if (method == null) {
				int next = nextCodeLine(code, lineEnd);
				String nextLine = next < 0 ? "" : code.substring(next, lineEnd(code, next));
				if (nextLine.trim().startsWith("@")) {
					throw new IllegalStateException(className + ": an annotation between @GameTest and its method is not"
						+ " supported, on line " + lineNumber(code, next) + ": " + nextLine.trim());
				}
				method = methodName(nextLine);
			}
			if (method == null) {
				throw new IllegalStateException(className + ": no method signature after @GameTest on line "
					+ lineNumber(code, annotation.start()) + "; put the signature on the annotation's line or the next one");
			}
			methods.add(new Declared(method, lineNumber(code, annotation.start())));
		}
		return methods;
	}

	/** Where the next line with code on it starts, or -1 when there is none. */
	private static int nextCodeLine(String code, int from) {
		int index = from;
		while (index < code.length()) {
			int end = lineEnd(code, index);
			if (!code.substring(index, end).isBlank()) return index;
			index = end + 1;
		}
		return -1;
	}

	private static int lineEnd(String code, int from) {
		int end = code.indexOf('\n', from);
		return end < 0 ? code.length() : end;
	}

	private static String methodName(String text) {
		Matcher method = METHOD.matcher(text);
		return method.find() ? method.group(1) : null;
	}

	private static int skipSpace(String text, int from) {
		int index = from;
		while (index < text.length() && Character.isWhitespace(text.charAt(index))) index++;
		return index;
	}

	private static int matchingParen(String text, int open) {
		int depth = 0;
		for (int i = open; i < text.length(); i++) {
			char character = text.charAt(i);
			if (character == '(') {
				depth++;
			} else if (character == ')') {
				depth--;
				if (depth == 0) return i;
			}
		}
		return -1;
	}

	private static int lineNumber(String text, int offset) {
		int line = 1;
		for (int i = 0; i < offset && i < text.length(); i++) {
			if (text.charAt(i) == '\n') line++;
		}
		return line;
	}

	private static String className(Path root, File source) {
		String relative = root.relativize(source.toPath()).toString().replace(File.separatorChar, '/');
		return relative.substring(0, relative.length() - ".java".length()).replace('/', '.');
	}

	private static String simpleName(String className) {
		return className.substring(className.lastIndexOf('.') + 1);
	}

	/** The id the server derives from an entrypoint class and a method, in the mod's namespace. */
	private static String camelToSnake(String input) {
		return input.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
	}

	private static String read(File file) {
		try {
			return Files.readString(file.toPath(), StandardCharsets.UTF_8);
		} catch (IOException error) {
			throw new UncheckedIOException("cannot read " + file, error);
		}
	}
}
