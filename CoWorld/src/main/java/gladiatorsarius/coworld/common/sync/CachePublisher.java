package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;

/**
 * Publishes one complete, verified execution revision inside an isolated cache directory. Partial
 * revisions stay in staging and are never visible as a usable revision.
 */
public final class CachePublisher {
	public static final String STAGING = ".staging";
	public static final String REVISIONS = "revisions";
	public static final String RUNTIME = "runtime";

	private final Path cacheRoot;

	public CachePublisher(Path cacheRoot) throws IOException {
		if (cacheRoot == null || !cacheRoot.isAbsolute()) {
			throw new IllegalArgumentException("cache root must be absolute");
		}
		this.cacheRoot = cacheRoot.normalize();
		Files.createDirectories(stagingRoot());
		Files.createDirectories(revisionsRoot());
	}

	public Path cacheRoot() {
		return cacheRoot;
	}

	public Path stagingRoot() {
		return cacheRoot.resolve(STAGING);
	}

	public Path revisionsRoot() {
		return cacheRoot.resolve(REVISIONS);
	}

	public Path revisionPath(byte[] revisionId) {
		return revisionsRoot().resolve(HexFormat.of().formatHex(revisionId));
	}

	public Path stagingPath(byte[] revisionId) {
		return stagingRoot().resolve(HexFormat.of().formatHex(revisionId));
	}

	public Path beginRevision(byte[] revisionId) throws IOException, SyncFailure {
		Path staging = stagingPath(revisionId);
		if (Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) {
			deleteTree(staging);
		}
		Files.createDirectories(staging);
		return staging;
	}

	public Path entryPath(byte[] revisionId, ManifestEntry entry) throws SyncFailure {
		Path staging = stagingPath(revisionId);
		Path resolved = staging.resolve(ExecutionRoot.name(entry.rootKind()));
		for (String segment : entry.path().split("/")) {
			resolved = resolved.resolve(segment);
		}
		return requireInside(staging, resolved);
	}

	public Path artifactPath(byte[] revisionId, RuntimeArtifact artifact) throws SyncFailure {
		Path staging = stagingPath(revisionId);
		return requireInside(staging, staging.resolve(RUNTIME).resolve(artifact.name()));
	}

	public Path publish(byte[] revisionId, List<ManifestEntry> manifest, RuntimeArtifact artifact)
		throws IOException, SyncFailure {
		Path staging = stagingPath(revisionId);
		Path target = revisionPath(revisionId);
		if (!Files.isDirectory(staging, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.protocolViolation("no staging revision to publish");
		}
		verifyEntryFiles(staging, revisionId, manifest, artifact);
		verifyNoExtras(staging, revisionId, manifest, artifact);
		Files.createDirectories(revisionsRoot());
		if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
			deleteTree(staging);
			return target;
		}
		try {
			Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException exception) {
			throw SyncFailure.writeFailure("cache does not support atomic revision publish", exception);
		}
		return target;
	}

	public void discard(byte[] revisionId) throws IOException {
		Path staging = stagingPath(revisionId);
		if (Files.exists(staging, LinkOption.NOFOLLOW_LINKS)) {
			deleteTree(staging);
		}
	}

	private static Path requireInside(Path root, Path candidate) throws SyncFailure {
		Path normalized = candidate.normalize();
		if (!normalized.startsWith(root)) {
			throw SyncFailure.protocolViolation("entry path escapes the cache revision");
		}
		return normalized;
	}

	private void verifyEntryFiles(Path staging, byte[] revisionId, List<ManifestEntry> manifest,
										 RuntimeArtifact artifact) throws IOException, SyncFailure {
		for (ManifestEntry entry : manifest) {
			Path path = entryPath(revisionId, entry);
			verifyFile(path, entry.storedLength(), entry.sha256());
		}
		verifyFile(artifactPath(revisionId, artifact), artifact.storedLength(), artifact.sha256());
	}

	private static void verifyFile(Path path, long length, byte[] hash) throws IOException, SyncFailure {
		if (Files.isSymbolicLink(path) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.protocolViolation("missing staged file");
		}
		if (Files.size(path) != length) {
			throw SyncFailure.hashMismatch("staged file length mismatch");
		}
		if (!MessageDigest.isEqual(digest(path), hash)) {
			throw SyncFailure.hashMismatch("staged file hash mismatch");
		}
	}

	private void verifyNoExtras(Path staging, byte[] revisionId, List<ManifestEntry> manifest,
									   RuntimeArtifact artifact) throws IOException, SyncFailure {
		Set<String> expected = new HashSet<>();
		for (ManifestEntry entry : manifest) {
			expected.add(relative(staging, entryPath(revisionId, entry)));
		}
		expected.add(relative(staging, artifactPath(revisionId, artifact)));
		List<String> found = new ArrayList<>();
		Files.walkFileTree(staging, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				if (attributes.isRegularFile()) {
					found.add(relative(staging, file));
				}
				return FileVisitResult.CONTINUE;
			}
		});
		if (found.size() != expected.size() || !expected.containsAll(found)) {
			throw SyncFailure.protocolViolation("staged revision has unexpected files");
		}
	}

	private static String relative(Path root, Path file) {
		return root.relativize(file).toString().replace('\\', '/');
	}

	static byte[] digest(Path file) throws IOException {
		MessageDigest digest = ManifestBuilder.digest();
		byte[] buffer = new byte[8192];
		try (InputStream input = Files.newInputStream(file)) {
			int read;
			while ((read = input.read(buffer)) > 0) {
				digest.update(buffer, 0, read);
			}
		}
		return digest.digest();
	}

	private static void deleteTree(Path root) throws IOException {
		Files.walkFileTree(root, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				Files.deleteIfExists(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult postVisitDirectory(Path dir, IOException exception) throws IOException {
				if (exception != null) throw exception;
				Files.deleteIfExists(dir);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
