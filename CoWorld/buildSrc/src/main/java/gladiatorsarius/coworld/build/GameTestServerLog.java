package gladiatorsarius.coworld.build;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The one line the game test server writes about what it is going to run: {@code Will run tests matching <selector>
 * (<count> tests)}. The count is compared with the selector model's, so a filter that reached the server as something
 * else, or that ran nothing, cannot pass as a green run.
 */
public final class GameTestServerLog {
	private static final Pattern REPORTED = Pattern.compile("Will run tests matching (.*) \\((\\d+) tests?\\)");

	private GameTestServerLog() {
	}

	public record Report(String selector, int count, String line) {
	}

	public static Report reported(File log, String selector) {
		if (!log.isFile()) {
			throw new IllegalStateException("the game test server wrote no log at " + log + ", so -PgameTestFilter="
				+ selector + " is unverified");
		}
		try {
			return reported(Files.readAllLines(log.toPath(), StandardCharsets.UTF_8), selector);
		} catch (IOException error) {
			throw new UncheckedIOException("cannot read " + log, error);
		}
	}

	public static Report reported(List<String> lines, String selector) {
		Optional<String> line = lines.stream().filter(candidate -> candidate.contains("Will run tests matching")).findFirst();
		if (line.isEmpty()) {
			throw new IllegalStateException("the game test server never reported which tests it would run, so"
				+ " -PgameTestFilter=" + selector + " is unverified");
		}
		Matcher reported = REPORTED.matcher(line.get());
		if (!reported.find()) {
			throw new IllegalStateException("the server log line carries no selector and test count: " + line.get().trim());
		}
		return new Report(reported.group(1), Integer.parseInt(reported.group(2)), line.get().trim());
	}
}
