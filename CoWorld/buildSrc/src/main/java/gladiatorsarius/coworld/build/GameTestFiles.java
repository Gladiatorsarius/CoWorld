package gladiatorsarius.coworld.build;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** The three lists the scan writes, and the one way to read them back. */
public final class GameTestFiles {
	public static final String SERVER = "server.txt";
	public static final String CLIENT = "client.txt";
	public static final String IDS = "ids.txt";

	private GameTestFiles() {
	}

	/** The lines of a generated list, without the blank ones. */
	public static List<String> read(File directory, String name) {
		return read(new File(directory, name));
	}

	/** The lines of a file, without the blank ones. */
	public static List<String> read(File file) {
		try {
			List<String> lines = new ArrayList<>();
			for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
				if (!line.isBlank()) lines.add(line.trim());
			}
			return lines;
		} catch (IOException error) {
			throw new UncheckedIOException("cannot read " + file, error);
		}
	}
}
