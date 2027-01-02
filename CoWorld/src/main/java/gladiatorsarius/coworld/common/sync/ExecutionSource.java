package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/**
 * Reads execution bytes for one manifest from the explicitly selected roots. Every read re-checks
 * that the path is still inside its root, is not a symlink, and still has the declared length; the
 * last part of a file also re-verifies its hash so a file changed after the manifest aborts the send.
 */
public final class ExecutionSource implements SyncAdmission.PartSource {
	private final SelectedRoots roots;
	private int openIndex = -1;
	private FileChannel openChannel;

	public ExecutionSource(SelectedRoots roots) {
		this.roots = roots;
	}

	/**
	 * Reads one part from a channel opened on the first part of the entry and kept until that entry is
	 * complete. The open channel pins the file, so a path that is replaced mid-transfer keeps sending
	 * the bytes the manifest described; an in-place overwrite is still caught by the hash check.
	 */
	@Override
	public byte[] read(SyncManifest manifest, int entryIndex, long offset, int length)
		throws IOException, SyncFailure {
		long total = lengthOf(manifest, entryIndex);
		if (offset + length > total) {
			throw SyncFailure.protocolViolation("read past the declared length");
		}
		FileChannel channel = channelFor(manifest, entryIndex);
		byte[] data = new byte[length];
		channel.position(offset);
		ByteBuffer buffer = ByteBuffer.wrap(data);
		while (buffer.hasRemaining()) {
			// A blocking channel on a size-checked regular file answers with a positive count or the end of the file,
			// never zero, so the end is the only thing worth asking about.
			if (channel.read(buffer) == -1) {
				throw SyncFailure.revisionChanged("source file ended early");
			}
		}
		if (offset + length == total) {
			verify(manifest, entryIndex, channel);
			closeEntry();
		}
		return data;
	}

	private FileChannel channelFor(SyncManifest manifest, int entryIndex)
		throws IOException, SyncFailure {
		if (openIndex == entryIndex && openChannel != null) {
			return openChannel;
		}
		closeEntry();
		Path file = resolve(manifest, entryIndex);
		openChannel = FileChannel.open(file, StandardOpenOption.READ);
		openIndex = entryIndex;
		return openChannel;
	}

	/** Releases the frozen entry, for example when the session is aborted mid-file. */
	@Override
	public void close() {
		try {
			closeEntry();
		} catch (IOException exception) {
			openChannel = null;
			openIndex = -1;
		}
	}

	private void closeEntry() throws IOException {
		FileChannel channel = openChannel;
		openChannel = null;
		openIndex = -1;
		if (channel != null) {
			channel.close();
		}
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

	private static void verify(SyncManifest manifest, int entryIndex, FileChannel channel)
		throws IOException, SyncFailure {
		byte[] expected = entryIndex < manifest.manifest().size()
			? manifest.manifest().get(entryIndex).sha256()
			: manifest.runtimeArtifact().sha256();
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
		channel.position(0);
		ByteBuffer buffer = ByteBuffer.allocate(64 * 1024);
		int read;
		while ((read = channel.read(buffer)) != -1) {
			if (read == 0) {
				continue;
			}
			buffer.flip();
			digest.update(buffer);
			buffer.clear();
		}
		if (!MessageDigest.isEqual(digest.digest(), expected)) {
			throw SyncFailure.revisionChanged("selected entry changed after the manifest");
		}
	}
}
