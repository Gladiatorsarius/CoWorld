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
import java.util.Arrays;
import java.util.Objects;

/**
 * Receives the parts of one world manifest revision into a staging directory, and knows what is still missing.
 *
 * <p>Every part is written at its offset in the entry it names, so parts may arrive in order and a resumed transfer
 * continues where it stopped. A part for another revision, an index the manifest does not have, an offset that is not
 * where that entry's bytes currently end, or bytes that would overrun the entry's recorded length are refused rather
 * than written: a staging directory that has been written out of order is worse than one that has to be asked for
 * again. An entry is complete when its recorded bytes are all there, and an empty entry is complete from the start
 * because a part never carries zero bytes.
 *
 * <p>{@link #verify()} is what makes the received bytes trustworthy: every entry is read back and checked against the
 * manifest's length and SHA-256, so a corrupted or substituted part is a failure at the entry, not a world that starts
 * with the wrong data. Nothing here installs the staging into a level directory, starts a world, or marks anything
 * staged; that is the caller's step, and it may only happen after {@code verify} has passed.
 *
 * <p>Writing is plain file I/O: the caller schedules it off the tick path.
 */
public final class WorldTransferReceiver implements AutoCloseable {
	private static final int BUFFER_BYTES = 64 * 1024;

	private final WorldManifest manifest;
	private final byte[] revisionId;
	private final Path directory;
	private final long[] received;
	private boolean closed;

	/**
	 * Open a staging directory for one manifest revision.
	 *
	 * @param directory a directory that does not exist yet or is empty; it is created here
	 */
	public WorldTransferReceiver(WorldManifest manifest, byte[] revisionId, Path directory)
		throws IOException, SyncFailure {
		this.manifest = Objects.requireNonNull(manifest, "manifest");
		Objects.requireNonNull(revisionId, "revision");
		Objects.requireNonNull(directory, "directory");
		if (revisionId.length != 32) throw new IllegalArgumentException("invalid world revision");
		this.revisionId = revisionId.clone();
		this.directory = directory.toAbsolutePath().normalize();
		Files.createDirectories(this.directory);
		try (var existing = Files.list(this.directory)) {
			if (existing.findAny().isPresent()) {
				throw new IOException("world staging directory is not empty: " + this.directory);
			}
		}
		this.received = new long[manifest.entryCount()];
		// An empty entry has no bytes to receive, so it is created here and complete from the start.
		for (int index = 0; index < manifest.entryCount(); index++) {
			WorldManifestEntry entry = manifest.entries().get(index);
			if (entry.storedLength() != 0) continue;
			Path destination = WorldBootstrapInstall.destination(this.directory, entry);
			Path parent = destination.getParent();
			if (parent != null) Files.createDirectories(parent);
			Files.createFile(destination);
		}
	}

	public WorldManifest manifest() {
		return manifest;
	}

	public byte[] revisionId() {
		return revisionId.clone();
	}

	public Path directory() {
		return directory;
	}

	/**
	 * Write one part at its offset in the entry it names.
	 *
	 * @throws SyncFailure when the part does not belong where it says it does
	 */
	public void accept(int entryIndex, long offset, byte[] data) throws IOException, SyncFailure {
		ensureOpen();
		Objects.requireNonNull(data, "part data");
		if (entryIndex < 0 || entryIndex >= manifest.entryCount()) {
			throw SyncFailure.unsupported("world part names entry " + entryIndex + " of " + manifest.entryCount());
		}
		WorldManifestEntry entry = manifest.entries().get(entryIndex);
		if (offset != received[entryIndex]) {
			throw SyncFailure.unsupported("world part for " + entry.path() + " starts at " + offset
				+ " but the entry has " + received[entryIndex] + " bytes");
		}
		if (data.length == 0) {
			throw SyncFailure.unsupported("world part for " + entry.path() + " carries no bytes");
		}
		if (offset + data.length > entry.storedLength()) {
			throw SyncFailure.unsupported("world part for " + entry.path() + " overruns its recorded length");
		}
		Path destination = WorldBootstrapInstall.destination(directory, entry);
		Path parent = destination.getParent();
		if (parent != null) Files.createDirectories(parent);
		try (FileChannel channel = FileChannel.open(destination, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
			ByteBuffer buffer = ByteBuffer.wrap(data);
			long position = offset;
			while (buffer.hasRemaining()) {
				position += channel.write(buffer, position);
			}
		}
		received[entryIndex] += data.length;
	}

	/** The entry indexes whose recorded bytes are not all here yet, ascending. */
	public int[] missing() {
		int[] missing = new int[manifest.entryCount()];
		int count = 0;
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (received[index] < manifest.entries().get(index).storedLength()) {
				missing[count++] = index;
			}
		}
		return Arrays.copyOf(missing, count);
	}

	/** Whether every entry of the manifest has all of its recorded bytes. */
	public boolean complete() {
		return missing().length == 0;
	}

	/**
	 * Check every received entry against the manifest's length and SHA-256.
	 *
	 * @throws SyncFailure naming the first entry that does not match, or one that never arrived in full
	 */
	public void verify() throws IOException, SyncFailure {
		ensureOpen();
		int[] missing = missing();
		if (missing.length > 0) {
			throw SyncFailure.unsupported("world staging is missing " + missing.length + " entries, first "
				+ manifest.entries().get(missing[0]).path());
		}
		for (int index = 0; index < manifest.entryCount(); index++) {
			WorldManifestEntry entry = manifest.entries().get(index);
			Path file = WorldBootstrapInstall.destination(directory, entry);
			if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
				throw SyncFailure.unsupported("world staging lost " + entry.path());
			}
			if (Files.size(file) != entry.storedLength()) {
				throw SyncFailure.unsupported("world staging entry " + entry.path() + " is "
					+ Files.size(file) + " bytes, not " + entry.storedLength());
			}
			if (!Arrays.equals(sha256(file), entry.sha256())) {
				throw SyncFailure.hashMismatch("world staging entry " + entry.path() + " does not match its hash");
			}
		}
	}

	@Override
	public void close() {
		closed = true;
	}

	private void ensureOpen() throws SyncFailure {
		if (closed) throw SyncFailure.unsupported("world staging is closed");
	}

	private static byte[] sha256(Path file) throws IOException {
		MessageDigest digest;
		try {
			digest = MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException impossible) {
			throw new IllegalStateException("SHA-256 is required", impossible);
		}
		byte[] buffer = new byte[BUFFER_BYTES];
		try (var in = Files.newInputStream(file)) {
			int read;
			while ((read = in.read(buffer)) > 0) {
				digest.update(buffer, 0, read);
			}
		}
		return digest.digest();
	}
}
