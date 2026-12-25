package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/**
 * Chooses the runtime artifact the manifest will describe. A candidate counts only when it is a plain
 * file, is readable as a jar, and its manifest version matches the runtime the loader reported. One
 * match is required: no match or several matches refuse admission instead of guessing.
 */
public final class RuntimeArtifactSelection {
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
			if (declaresVersion(candidate, expectedVersion)) {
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

	private static boolean declaresVersion(Path candidate, String expectedVersion) {
		try (JarFile jar = new JarFile(candidate.toFile())) {
			Manifest manifest = jar.getManifest();
			if (manifest == null) {
				return false;
			}
			Attributes attributes = manifest.getMainAttributes();
			String implementation = attributes.getValue(Attributes.Name.IMPLEMENTATION_VERSION);
			if (expectedVersion.equals(implementation)) {
				return true;
			}
			String specification = attributes.getValue(Attributes.Name.SPECIFICATION_VERSION);
			return expectedVersion.equals(specification);
		} catch (IOException exception) {
			return false;
		}
	}
}
