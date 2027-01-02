package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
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
import java.util.function.BooleanSupplier;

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
	/** The compatibility record a cache directory keeps, and its interrupted publication. */
	public static final String RECORD = "cache-metadata";
	public static final String RECORD_PENDING = "cache-metadata.pending";

	private final Path cacheRoot;

	public CachePublisher(Path cacheRoot) throws IOException {
		if (cacheRoot == null || !cacheRoot.isAbsolute()) {
			throw new IllegalArgumentException("cache root must be absolute");
		}
		this.cacheRoot = cacheRoot.normalize();
		// The staging and revisions roots sit under the cache root, so their own ancestor walks cover it and every
		// component above it; a check of the root alone would refuse nothing they do not already refuse.
		requireNoSymlinkAncestors(stagingRoot());
		requireNoSymlinkAncestors(revisionsRoot());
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
		return entryPathUnder(stagingPath(revisionId), entry);
	}

	public Path artifactPath(byte[] revisionId, RuntimeArtifact artifact) throws SyncFailure {
		return artifactPathUnder(stagingPath(revisionId), artifact);
	}

	static Path entryPathUnder(Path base, ManifestEntry entry) throws SyncFailure {
		Path resolved = base.resolve(ExecutionRoot.name(entry.rootKind()));
		for (String segment : entry.path().split("/")) {
			resolved = resolved.resolve(segment);
		}
		return requireInside(base, resolved);
	}

	static Path artifactPathUnder(Path base, RuntimeArtifact artifact) throws SyncFailure {
		return requireInside(base, base.resolve(RUNTIME).resolve(artifact.name()));
	}

	/**
	 * Rechecks an exact published revision against the new offer, including unexpected files. Used by
	 * the sync receipt and by the sub-server launch, which must never start from unverified bytes.
	 */
	public boolean verifyPublished(byte[] revisionId, List<ManifestEntry> manifest, RuntimeArtifact artifact)
		throws IOException, SyncFailure {
		Path target = revisionPath(revisionId);
		if (Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) {
			return false;
		}
		requireNoSymlinkAncestors(target);
		if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.writeFailure("published revision path is not a directory", null);
		}
		verifyEntryFiles(target, manifest, artifact);
		verifyNoExtras(target, manifest, artifact);
		return true;
	}

	public Path publish(byte[] revisionId, List<ManifestEntry> manifest, RuntimeArtifact artifact)
		throws IOException, SyncFailure {
		return publishIf(revisionId, manifest, artifact, () -> true);
	}

	/** Returns null if the caller retired the verified staging before the publication point. */
	Path publishIf(byte[] revisionId, List<ManifestEntry> manifest, RuntimeArtifact artifact,
				   BooleanSupplier claimPublication) throws IOException, SyncFailure {
		Path staging = stagingPath(revisionId);
		Path target = revisionPath(revisionId);
		if (!Files.isDirectory(staging, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.protocolViolation("no staging revision to publish");
		}
		verifyEntryFiles(staging, manifest, artifact);
		verifyNoExtras(staging, manifest, artifact);
		Files.createDirectories(revisionsRoot());
		if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
			if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
				throw SyncFailure.writeFailure("published revision path is not a directory", null);
			}
			verifyEntryFiles(target, manifest, artifact);
			verifyNoExtras(target, manifest, artifact);
			if (!claimPublication.getAsBoolean()) {
				return null;
			}
			deleteTree(staging);
			return target;
		}
		if (!claimPublication.getAsBoolean()) {
			return null;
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

	/** No component of the cache path may be a symbolic link, including the ancestors above it. */
	private static void requireNoSymlinkAncestors(Path root) throws IOException {
		for (Path current = root; current != null; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) {
				throw new IOException("cache path component is a symbolic link: " + current);
			}
		}
	}

	private static Path requireInside(Path root, Path candidate) throws SyncFailure {
		Path normalized = candidate.normalize();
		if (!normalized.startsWith(root)) {
			throw SyncFailure.protocolViolation("entry path escapes the cache revision");
		}
		Path current = root;
		for (Path segment : root.relativize(normalized)) {
			current = current.resolve(segment);
			if (Files.isSymbolicLink(current)) {
				throw SyncFailure.protocolViolation("symlink in the cache revision path");
			}
		}
		return normalized;
	}

	private static void verifyEntryFiles(Path base, List<ManifestEntry> manifest,
										RuntimeArtifact artifact) throws IOException, SyncFailure {
		for (ManifestEntry entry : manifest) {
			verifyFile(entryPathUnder(base, entry), entry.storedLength(), entry.sha256());
		}
		verifyFile(artifactPathUnder(base, artifact), artifact.storedLength(), artifact.sha256());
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

	private static void verifyNoExtras(Path base, List<ManifestEntry> manifest,
									   RuntimeArtifact artifact) throws IOException, SyncFailure {
		Set<String> expected = new HashSet<>();
		for (ManifestEntry entry : manifest) {
			expected.add(relative(base, entryPathUnder(base, entry)));
		}
		expected.add(relative(base, artifactPathUnder(base, artifact)));
		List<String> found = new ArrayList<>();
		Files.walkFileTree(base, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				found.add(relative(base, file));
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
			// A blocking read on a regular file answers with a positive count or the end of the file, never zero.
			while ((read = input.read(buffer)) != -1) {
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
