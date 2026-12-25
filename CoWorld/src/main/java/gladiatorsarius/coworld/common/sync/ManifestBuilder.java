package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;

/**
 * Builds one bounded, canonical execution manifest from explicit roots. Symlinks, special files,
 * path collisions and files that change during hashing fail closed; nothing is silently dropped.
 */
public final class ManifestBuilder {
	private static final int BUFFER = 8192;
	private static final Comparator<ManifestEntry> ORDER = (left, right) -> {
		int root = Integer.compare(left.rootKind(), right.rootKind());
		if (root != 0) return root;
		return Arrays.compareUnsigned(left.path().getBytes(StandardCharsets.UTF_8),
			right.path().getBytes(StandardCharsets.UTF_8));
	};

	private record Stamp(long size, long modified) {
	}

	public ExecutionSnapshot build(SelectedRoots roots) throws IOException, SyncFailure {
		return build(roots, () -> { });
	}

	ExecutionSnapshot build(SelectedRoots roots, Runnable afterHashing) throws IOException, SyncFailure {
		List<ManifestEntry> entries = new ArrayList<>();
		Map<String, String> aliases = new HashMap<>();
		Map<Path, Stamp> stamps = new HashMap<>();
		try {
			for (ExecutionRoot root : roots.roots()) {
				collect(root, entries, aliases, stamps);
				checkEncodedSize(entries);
			}
		} catch (UnsupportedEntryException exception) {
			throw SyncFailure.unsupported(exception.getMessage(), exception.getCause());
		} catch (ChangedDuringBuildException exception) {
			throw SyncFailure.revisionChanged(exception.getMessage());
		}
		RuntimeArtifact artifact = artifact(roots.runtimeArtifact(), aliases, stamps);
		entries.sort(ORDER);
		long total = artifact.storedLength();
		for (ManifestEntry entry : entries) {
			total = Math.addExact(total, entry.storedLength());
		}
		checkEncodedSize(entries);
		afterHashing.run();
		verifyUnchanged(stamps);
		return new ExecutionSnapshot(entries, artifact, total);
	}

	private static void collect(ExecutionRoot root, List<ManifestEntry> entries,
								Map<String, String> aliases, Map<Path, Stamp> stamps)
		throws IOException, SyncFailure {
		Path base = root.base();
		if (Files.isSymbolicLink(base) || !Files.isDirectory(base, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("selected root is not a plain directory: " + base);
		}
		Files.walkFileTree(base, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				if (attributes.isSymbolicLink()) {
					throw new UnsupportedEntryException("symbolic link in selected root: " + file);
				}
				if (!attributes.isRegularFile()) {
					throw new UnsupportedEntryException("special file in selected root: " + file);
				}
				String path = base.relativize(file).toString().replace('\\', '/');
				CoWorldPackets.validateManifestPath(path);
				String key = root.rootKind() + ":" + CoWorldPackets.platformAliasKey(path);
				if (aliases.putIfAbsent(key, path) != null) {
					throw new UnsupportedEntryException("duplicate or platform-colliding path: " + path);
				}
				byte[] hash = hash(file, attributes.size());
				entries.add(new ManifestEntry(root.rootKind(), path, attributes.size(), hash));
				stamps.put(file, new Stamp(attributes.size(), attributes.lastModifiedTime().toMillis()));
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(Path file, IOException exception) throws IOException {
				throw new UnsupportedEntryException("unreadable entry in selected root: " + file, exception);
			}
		});
	}

	private static RuntimeArtifact artifact(Path file, Map<String, String> aliases, Map<Path, Stamp> stamps)
		throws IOException, SyncFailure {
		if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("runtime artifact is not a plain file: " + file);
		}
		BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class,
			LinkOption.NOFOLLOW_LINKS);
		String name = file.getFileName().toString();
		if (aliases.putIfAbsent("runtime:" + CoWorldPackets.platformAliasKey(name), name) != null) {
			throw SyncFailure.unsupported("runtime artifact name collides: " + name);
		}
		byte[] hash = hash(file, attributes.size());
		stamps.put(file, new Stamp(attributes.size(), attributes.lastModifiedTime().toMillis()));
		return new RuntimeArtifact(name, attributes.size(), hash);
	}

	private static byte[] hash(Path file, long expectedSize) throws IOException {
		MessageDigest digest = digest();
		long counted = 0;
		byte[] buffer = new byte[BUFFER];
		try (InputStream input = Files.newInputStream(file)) {
			int read;
			while ((read = input.read(buffer)) > 0) {
				digest.update(buffer, 0, read);
				counted += read;
			}
		}
		if (counted != expectedSize) {
			throw new ChangedDuringBuildException("file changed while hashing: " + file);
		}
		return digest.digest();
	}

	static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	static void checkEncodedSize(List<ManifestEntry> entries) throws SyncFailure {
		if (entries.size() > CoWorldPackets.MAX_MANIFEST_ENTRIES) {
			throw SyncFailure.unsupported("manifest has too many entries");
		}
		long encoded = 0;
		for (ManifestEntry entry : entries) {
			encoded += 1L + 4L + entry.path().getBytes(StandardCharsets.UTF_8).length + 8L + 32L;
			if (encoded > gladiatorsarius.coworld.common.protocol.SyncPackets.SYNC_MANIFEST_LIMIT) {
				throw SyncFailure.unsupported("manifest exceeds the sync manifest limit");
			}
		}
	}

	private static void verifyUnchanged(Map<Path, Stamp> stamps) throws IOException, SyncFailure {
		for (Map.Entry<Path, Stamp> entry : stamps.entrySet()) {
			BasicFileAttributes attributes = Files.readAttributes(entry.getKey(), BasicFileAttributes.class,
				LinkOption.NOFOLLOW_LINKS);
			Stamp stamp = entry.getValue();
			if (!attributes.isRegularFile() || attributes.size() != stamp.size()
				|| attributes.lastModifiedTime().toMillis() != stamp.modified()) {
				throw SyncFailure.revisionChanged("file changed during manifest build: " + entry.getKey());
			}
		}
	}

	private static final class ChangedDuringBuildException extends RuntimeException {
		private ChangedDuringBuildException(String message) {
			super(message);
		}
	}

	/** Signals an entry that must fail the build closed, mapped to the unsupported wire reason. */
	private static final class UnsupportedEntryException extends RuntimeException {
		private UnsupportedEntryException(String message) {
			super(message);
		}

		private UnsupportedEntryException(String message, Throwable cause) {
			super(message, cause);
		}
	}
}
