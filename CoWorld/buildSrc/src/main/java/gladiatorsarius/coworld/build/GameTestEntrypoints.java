package gladiatorsarius.coworld.build;

import org.gradle.api.Transformer;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fills the two entrypoint markers in the gametest mod's {@code fabric.mod.json} from the generated lists, and fails
 * when a marker survives: a json that still carries one registers a class literally named after the marker, and the
 * mod would boot with an entrypoint that does not exist.
 *
 * <p>The replacement strings are read once and kept, because the filter is called for every line of the file.
 */
public final class GameTestEntrypoints implements Transformer<String, String> {
	private static final String MARKER_PREFIX = "__coworld_";

	private final File directory;
	private final String serverMarker;
	private final String clientMarker;
	private final Map<String, String> replacements = new HashMap<>();

	public GameTestEntrypoints(File directory, String serverMarker, String clientMarker) {
		this.directory = directory;
		this.serverMarker = serverMarker;
		this.clientMarker = clientMarker;
	}

	@Override
	public String transform(String line) {
		String replaced = line.replace(serverMarker, entries(GameTestFiles.SERVER))
			.replace(clientMarker, entries(GameTestFiles.CLIENT));
		if (replaced.contains(MARKER_PREFIX)) {
			throw new IllegalStateException("a game test entrypoint marker survived the build: " + replaced.trim());
		}
		return replaced;
	}

	private String entries(String name) {
		String cached = replacements.get(name);
		if (cached == null) {
			cached = quoted(name);
			replacements.put(name, cached);
		}
		return cached;
	}

	private String quoted(String name) {
		List<String> classes = GameTestFiles.read(directory, name);
		StringBuilder quoted = new StringBuilder();
		for (String className : classes) {
			if (quoted.length() > 0) quoted.append(", ");
			quoted.append('"').append(className).append('"');
		}
		return quoted.toString();
	}
}
