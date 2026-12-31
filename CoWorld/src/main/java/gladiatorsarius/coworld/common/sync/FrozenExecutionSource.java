package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/** Private, verified byte snapshot for one offer. It is never loaded or executed. */
public final class FrozenExecutionSource implements SyncAdmission.PartSource, AutoCloseable {
	private static final int BUFFER_BYTES = 64 * 1024;
	/**
	 * How many files are copied at once. A revision is hundreds of megabytes and every entry is written at its own
	 * offset, so the copies do not depend on each other; the freeze sits on the join path, ahead of the manifest the
	 * session waits for.
	 *
	 * <p>The pool below is process-wide, one for every freeze this server ever runs, not one per session: the threads
	 * are daemons and idle threads cost nothing, so a session that ends never leaves a pool behind and a second join
	 * does not start a second set of them.
	 */
	private static final int COPY_THREADS = Math.clamp(Runtime.getRuntime().availableProcessors(), 1, 4);
	private static final ExecutorService COPY_POOL = Executors.newFixedThreadPool(COPY_THREADS, task -> {
		Thread thread = new Thread(task, "coworld-frozen-copy");
		thread.setDaemon(true);
		return thread;
	});
	private final SyncManifest manifest;
	private final FileChannel file;
	private final long[] starts;

	private FrozenExecutionSource(SyncManifest manifest, FileChannel file, long[] starts) {
		this.manifest = manifest;
		this.file = file;
		this.starts = starts;
	}

	/** Verifies the bytes copied to one temporary file before the offer can be sent. */
	public static FrozenExecutionSource capture(SelectedRoots roots, SyncManifest manifest)
		throws IOException, SyncFailure {
		int entries = manifest.manifest().size();
		long[] starts = new long[entries + 2];
		for (int index = 0; index <= entries; index++) {
			long length = index == entries ? manifest.runtimeArtifact().storedLength()
				: manifest.manifest().get(index).storedLength();
			starts[index + 1] = Math.addExact(starts[index], length);
		}
		Path temp = Files.createTempFile("coworld-execution-", ".snapshot");
		FileChannel snapshot = null;
		boolean captured = false;
		try {
			if (!hasRoom(Files.getFileStore(temp).getUsableSpace(), snapshotBytes(starts, entries))) {
				throw SyncFailure.writeFailure("not enough server storage to freeze the revision", null);
			}
			snapshot = FileChannel.open(temp, StandardOpenOption.READ, StandardOpenOption.WRITE,
				StandardOpenOption.DELETE_ON_CLOSE, LinkOption.NOFOLLOW_LINKS);
			copyAll(manifest, roots, snapshot, starts);
			captured = true;
			return new FrozenExecutionSource(manifest, snapshot, starts);
		} finally {
			release(snapshot, temp, captured);
		}
	}

	/**
	 * Copies and verifies every entry at its own offset, on the copy pool. Each entry's bytes are read, hashed and
	 * written at that entry's position in the frozen file, so the copies need no order between them. The first failure
	 * fails the whole capture, and every task is collected before the channel is handed over, so nothing is still
	 * writing when the caller starts reading.
	 */
	private static void copyAll(SyncManifest manifest, SelectedRoots roots, FileChannel snapshot, long[] starts)
		throws IOException, SyncFailure {
		int entries = manifest.manifest().size();
		ExecutionSource resolver = new ExecutionSource(roots);
		List<Future<?>> copies = copySlots(entries);
		for (int index = 0; index <= entries; index++) {
			Path input = resolver.resolve(manifest, index);
			long offset = starts[index];
			long length = starts[index + 1] - offset;
			byte[] expected = index == entries ? manifest.runtimeArtifact().sha256()
				: manifest.manifest().get(index).sha256();
			copies.add(COPY_POOL.submit(() -> {
				copyVerified(input, snapshot, offset, length, expected);
				return null;
			}));
		}
		Throwable failure = null;
		for (Future<?> copy : copies) {
			try {
				copy.get();
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
				failure = interrupted;
			} catch (ExecutionException failed) {
				if (failure == null) failure = failed.getCause();
			}
		}
		if (failure instanceof SyncFailure syncFailure) throw syncFailure;
		if (failure instanceof IOException ioFailure) throw ioFailure;
		if (failure != null) throw new IllegalStateException("frozen revision copy failed", failure);
	}

	/** The whole snapshot's size: the last entry's start, plus its own length. */
	private static long snapshotBytes(long[] starts, int entries) {
		return starts[entries + 1];
	}

	/** Lets go of the temporary file: deleted when no channel was opened, closed when the capture did not finish. */
	private static void release(FileChannel snapshot, Path temp, boolean captured) throws IOException {
		if (snapshot == null) {
			Files.deleteIfExists(temp);
		} else if (!captured) {
			snapshot.close();
		}
	}

	/** Whether the server has room for a snapshot of this many bytes. */
	private static boolean hasRoom(long usable, long needed) {
		return usable >= needed;
	}

	/** The list of copy tasks, one per manifest entry and one for the runtime artifact. */
	private static List<Future<?>> copySlots(int entries) {
		return new ArrayList<>(entries + 1);
	}

	/** Whether a channel read has run out of bytes. */
	private static boolean ended(int read) {
		return read < 0;
	}

	private static void copyVerified(Path input, FileChannel output, long offset, long length, byte[] expected)
		throws IOException, SyncFailure {
		MessageDigest digest = ManifestBuilder.digest();
		ByteBuffer buffer = ByteBuffer.allocate(BUFFER_BYTES);
		try (FileChannel source = FileChannel.open(input, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
			long remaining = length;
			long position = offset;
			while (remaining > 0) {
				buffer.clear().limit((int) Math.min(buffer.capacity(), remaining));
				int read = source.read(buffer);
				if (ended(read)) {
					throw SyncFailure.revisionChanged("source shrank during revision capture");
				}
				remaining -= read;
				buffer.flip();
				digest.update(buffer.asReadOnlyBuffer());
				while (buffer.hasRemaining()) {
					position += output.write(buffer, position);
				}
			}
			if (source.size() != length || !MessageDigest.isEqual(digest.digest(), expected)) {
				throw SyncFailure.revisionChanged("source no longer matches the captured manifest");
			}
		}
	}

	@Override
	public byte[] read(SyncManifest offered, int index, long offset, int length)
		throws IOException, SyncFailure {
		if (offered != manifest || index < 0 || index >= starts.length - 1 || length < 1
			|| offset < 0 || offset > starts[index + 1] - starts[index] - length) {
			throw SyncFailure.protocolViolation("read outside the frozen revision");
		}
		ByteBuffer data = ByteBuffer.allocate(length);
		while (data.hasRemaining()) {
			if (ended(file.read(data, positionOf(index, offset, data.position())))) {
				throw SyncFailure.revisionChanged("frozen revision ended early");
			}
		}
		return data.array();
	}

	/** Where one read starts: the entry's own start, plus the offset into it, plus what this call has already read. */
	private long positionOf(int index, long offset, int within) {
		return starts[index] + offset + within;
	}

	@Override
	public void close() {
		try {
			file.close();
		} catch (IOException ignored) {
			// The channel is closed even if the underlying filesystem reports a close error.
		}
	}
}
