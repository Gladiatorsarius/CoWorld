package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/**
 * Reads execution bytes for one manifest from the explicitly selected roots. Every read re-checks
 * that the path is still inside its root, is not a symlink, and still has the declared length; the
 * last part of a file also re-verifies its hash so a file changed after the manifest aborts the send.
 */
public final class ExecutionSource implements SyncAdmission.PartSource {
	private final SelectedRoots roots;

	public ExecutionSource(SelectedRoots roots) {
		this.roots = roots;
	}

	@Override
	public byte[] read(SyncManifest manifest, int entryIndex, long offset, int length)
		throws IOException, SyncFailure {
		Path file = resolve(manifest, entryIndex);
		long total = lengthOf(manifest, entryIndex);
		if (offset + length > total) {
			throw SyncFailure.protocolViolation("read past the declared length");
		}
		byte[] data = new byte[length];
		try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
			channel.position(offset);
			ByteBuffer buffer = ByteBuffer.wrap(data);
			while (buffer.hasRemaining()) {
				if (channel.read(buffer) < 0) {
					throw SyncFailure.revisionChanged("source file ended early");
				}
			}
		}
		if (offset + length == total) {
			verify(manifest, entryIndex, file);
		}
		return data;
	}

	public Path resolve(SyncManifest manifest, int entryIndex) throws SyncFailure, IOException {
		Path base;
		Path relative;
		if (entryIndex < manifest.manifest().size()) {
			ManifestEntry entry = manifest.manifest().get(entryIndex);
			base = roots.root(entry.rootKind()).base();
			relative = Path.of(entry.path());
		} else if (entryIndex == manifest.manifest().size()) {
			base = roots.runtimeArtifact().getParent();
			relative = Path.of(roots.runtimeArtifact().getFileName().toString());
			if (!relative.getFileName().toString().equals(manifest.runtimeArtifact().name())) {
				throw SyncFailure.unsupported("runtime artifact name does not match the selected artifact");
			}
		} else {
			throw SyncFailure.protocolViolation("entry index out of range");
		}
		Path resolved = base.resolve(relative).normalize();
		if (!resolved.startsWith(base)) {
			throw SyncFailure.protocolViolation("entry path escapes its selected root");
		}
		requireNoSymlinks(base, resolved);
		if (!Files.isRegularFile(resolved, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("selected entry is not a plain file: " + resolved);
		}
		if (Files.size(resolved) != lengthOf(manifest, entryIndex)) {
			throw SyncFailure.revisionChanged("selected entry length changed: " + resolved);
		}
		return resolved;
	}

	private static void requireNoSymlinks(Path base, Path resolved) throws SyncFailure {
		Path current = base;
		if (Files.isSymbolicLink(current)) {
			throw SyncFailure.unsupported("selected root is a symlink");
		}
		for (Path segment : base.relativize(resolved)) {
			current = current.resolve(segment);
			if (Files.isSymbolicLink(current)) {
				throw SyncFailure.unsupported("symlink in selected path: " + current);
			}
		}
	}

	private static long lengthOf(SyncManifest manifest, int entryIndex) {
		if (entryIndex < manifest.manifest().size()) {
			return manifest.manifest().get(entryIndex).storedLength();
		}
		return manifest.runtimeArtifact().storedLength();
	}

	private static void verify(SyncManifest manifest, int entryIndex, Path file)
		throws IOException, SyncFailure {
		byte[] expected = entryIndex < manifest.manifest().size()
			? manifest.manifest().get(entryIndex).sha256()
			: manifest.runtimeArtifact().sha256();
		if (!MessageDigest.isEqual(CachePublisher.digest(file), expected)) {
			throw SyncFailure.revisionChanged("selected entry changed after the manifest: " + file);
		}
	}
}
