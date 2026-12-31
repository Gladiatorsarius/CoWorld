package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Chooses the runtime artifact the manifest will describe. A candidate counts only when it is a plain
 * file, has the server entry point, and its embedded version ID matches the runtime the loader reported. One
 * match is required: no match or several matches refuse admission instead of guessing.
 */
public final class RuntimeArtifactSelection {
	private static final int VERSION_METADATA_LIMIT = 4096;

	private RuntimeArtifactSelection() {
	}

	public static Path select(List<Path> candidates, String expectedVersion) throws SyncFailure {
		if (candidates == null || expectedVersion == null || expectedVersion.isBlank()) {
			throw SyncFailure.unsupported("runtime artifact metadata is unavailable");
		}
		List<Path> matches = new ArrayList<>();
		for (Path candidate : candidates) {
			if (candidate == null || !Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) {
				continue;
			}
			if (declaresVersionLive(candidate, expectedVersion)) {
				matches.add(candidate);
			}
		}
		if (matches.isEmpty()) {
			throw SyncFailure.unsupported("no runtime artifact declares version " + expectedVersion);
		}
		if (matches.size() > 1) {
			throw SyncFailure.unsupported("several runtime artifacts declare version " + expectedVersion);
		}
		return matches.getFirst();
	}

	private static boolean declaresVersionLive(Path candidate, String expectedVersion) {
		try (JarFile jar = new JarFile(candidate.toFile(), false)) {
			var metadata = jar.getJarEntry("version.json");
			if (metadata == null || jar.getJarEntry("net/minecraft/server/Main.class") == null) {
				return false;
			}
			try (InputStream input = jar.getInputStream(metadata)) {
				byte[] data = input.readNBytes(VERSION_METADATA_LIMIT + 1);
				if (data.length > VERSION_METADATA_LIMIT) {
					return false;
				}
				JsonElement parsed = JsonParser.parseString(new String(data, StandardCharsets.UTF_8));
				JsonElement id = parsed.isJsonObject() ? parsed.getAsJsonObject().get("id") : null;
				return id != null && id.isJsonPrimitive() && id.getAsJsonPrimitive().isString()
					&& expectedVersion.equals(id.getAsString());
			}
		} catch (IOException | JsonParseException | UnsupportedOperationException exception) {
			return false;
		}
	}
}
