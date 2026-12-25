package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

/** Private, verified byte snapshot for one offer. It is never loaded or executed. */
public final class FrozenExecutionSource implements SyncAdmission.PartSource, AutoCloseable {
	private static final int BUFFER_BYTES = 64 * 1024;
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
			if (Files.getFileStore(temp).getUsableSpace() < starts[entries + 1]) {
				throw SyncFailure.writeFailure("not enough server storage to freeze the revision", null);
			}
			snapshot = FileChannel.open(temp, StandardOpenOption.READ, StandardOpenOption.WRITE,
				StandardOpenOption.DELETE_ON_CLOSE, LinkOption.NOFOLLOW_LINKS);
			ExecutionSource resolver = new ExecutionSource(roots);
			ByteBuffer buffer = ByteBuffer.allocate(BUFFER_BYTES);
			for (int index = 0; index <= entries; index++) {
				byte[] expected = index == entries ? manifest.runtimeArtifact().sha256()
					: manifest.manifest().get(index).sha256();
				copyVerified(resolver.resolve(manifest, index), snapshot, buffer,
					starts[index + 1] - starts[index], expected);
			}
			captured = true;
			return new FrozenExecutionSource(manifest, snapshot, starts);
		} finally {
			if (snapshot == null) {
				Files.deleteIfExists(temp);
			} else if (!captured) {
				snapshot.close();
			}
		}
	}

	private static void copyVerified(Path input, FileChannel output, ByteBuffer buffer,
									 long length, byte[] expected) throws IOException, SyncFailure {
		MessageDigest digest = ManifestBuilder.digest();
		try (FileChannel source = FileChannel.open(input, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
			long remaining = length;
			while (remaining > 0) {
				buffer.clear().limit((int) Math.min(buffer.capacity(), remaining));
				int read = source.read(buffer);
				if (read < 0) {
					throw SyncFailure.revisionChanged("source shrank during revision capture");
				}
				remaining -= read;
				buffer.flip();
				digest.update(buffer.asReadOnlyBuffer());
				while (buffer.hasRemaining()) {
					output.write(buffer);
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
			if (file.read(data, starts[index] + offset + data.position()) < 0) {
				throw SyncFailure.revisionChanged("frozen revision ended early");
			}
		}
		return data.array();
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
