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

	/** Whether every recorded byte of one entry is here, so no part of it is still owed. */
	public boolean holds(int index) {
		return index >= 0 && index < manifest.entryCount()
			&& received[index] >= manifest.entries().get(index).storedLength();
	}

	/**
	 * How many of one entry's recorded bytes are here.
	 *
	 * <p>This is what a repeated have-list names for an entry that is only part way here, and it is where the next
	 * answer starts: an entry larger than one answer's budget is cut inside the entry, and the byte count is the resume.
	 */
	public long received(int index) {
		return index < 0 || index >= manifest.entryCount() ? 0L : received[index];
	}

	/** The entry indexes whose recorded bytes are not all here yet, ascending. */
	public int[] missing() {
		int[] missing = new int[manifest.entryCount()];
		int count = 0;
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (!holds(index)) {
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
		verify(new int[0]);
	}

	/**
	 * The same check, for a transfer that reuses entries the client already holds.
	 *
	 * <p>A held entry is not in this staging directory: its bytes never travelled, because the client answered the
	 * manifest with its hash. Those entries are skipped here and are written where they already are, in the level
	 * directory the install completes, so the staging only accounts for what it received.
	 *
	 * @param held ascending entry indexes the client already holds unchanged, as its have-list carries them
	 * @throws SyncFailure naming the first entry that does not match, or one that never arrived in full
	 */
	public void verify(int[] held) throws IOException, SyncFailure {
		ensureOpen();
		boolean[] reuse = reuse(held);
		int missing = 0;
		int firstMissing = -1;
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (reuse[index] || holds(index)) continue;
			missing++;
			if (firstMissing < 0) firstMissing = index;
		}
		if (missing > 0) {
			throw SyncFailure.unsupported("world staging is missing " + missing + " entries, first "
				+ manifest.entries().get(firstMissing).path());
		}
		for (int index = 0; index < manifest.entryCount(); index++) {
			if (reuse[index]) continue;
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

	/** The held entries as a lookup, refusing an answer that could not have come from this manifest. */
	private boolean[] reuse(int[] held) throws SyncFailure {
		Objects.requireNonNull(held, "held entries");
		boolean[] reuse = new boolean[manifest.entryCount()];
		int previous = -1;
		for (int index : held) {
			if (index < 0 || index >= manifest.entryCount() || index <= previous) {
				throw SyncFailure.protocolViolation("invalid held world entry index");
			}
			reuse[index] = true;
			previous = index;
		}
		return reuse;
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
