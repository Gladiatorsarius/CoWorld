package gladiatorsarius.coworld.common.sync;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One index per cache root, owned by the serialized cache worker. The worker supplies the same
 * allowance used by the other cache writers, seeded with the root's stored bytes.
 */
public final class CacheUseIndex {
	public static final String FILE = ".use-index";
	static final String PENDING = ".use-index.pending";
	private static final int FORMAT = 0x43575531; // CWU1
	private static final long HEADER_BYTES = Integer.BYTES + Long.BYTES + Integer.BYTES;
	private static final long ENTRY_BYTES = 5L * Long.BYTES; // two UUIDs and a use counter
	private static final Object INITIALIZATIONS = new Object();

	private final Path root;
	private final SpaceProbe space;
	private final AtomicMove move;
	private boolean writeFailed;

	public CacheUseIndex(Path root) {
		this(root, path -> Files.getFileStore(path).getUsableSpace(), Files::move);
	}

	CacheUseIndex(Path root, SpaceProbe space, AtomicMove move) {
		if (!root.isAbsolute()) throw new IllegalArgumentException("cache root must be absolute");
		this.root = root.normalize();
		this.space = Objects.requireNonNull(space);
		this.move = Objects.requireNonNull(move);
	}

	/** Only for a caller-verified first setup, never recovery. Use the cache worker's shared allowance. */
	public synchronized void initialize(SyncAllowance allowance) throws IOException, SyncFailure {
		// Atomic moves may replace a target on some providers, so serialize the absence
		// check and first publish even if two in-process callers construct an index.
		synchronized (INITIALIZATIONS) {
			checkRoot();
			checkPublication();
			Path file = root.resolve(FILE);
			if (!Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
				throw new FileAlreadyExistsException(file.toString());
			}
			publish(new State(0, Map.of()), allowance, 0);
		}
	}

	/**
	 * Use the cache worker's shared allowance, with the existing index included in committed bytes.
	 * The caller must not treat an open, use, or release as recorded if this fails.
	 */
	public synchronized long recordUse(SyncIdentity identity, SyncAllowance allowance) throws IOException, SyncFailure {
		Objects.requireNonNull(identity);
		State state = read();
		if (state.counter() == Long.MAX_VALUE) throw new IOException("cache use counter exhausted");
		long next = state.counter() + 1;
		long oldBytes = state.encodedBytes(); // read() validated the exact encoding and end of file.
		state.uses().put(identity, next);
		publish(new State(next, state.uses()), allowance, oldBytes);
		return next;
	}

	private void publish(State state, SyncAllowance allowance, long oldBytes) throws IOException, SyncFailure {
		Path pending = root.resolve(PENDING);
		Path file = root.resolve(FILE);
		long bytes = state.encodedBytes();
		allowance.reserveReplacement(bytes, oldBytes);
		try {
			if (space.usableBytes(root) < bytes) {
				throw SyncFailure.insufficientAllowance("filesystem does not have space for the cache use index");
			}
		} catch (IOException | SyncFailure | RuntimeException exception) {
			allowance.release(bytes); // No write was attempted.
			throw exception;
		}

		// Once a write is attempted, an exception leaves both the files and their charges alone.
		writeFailed = true;
		try (var channel = FileChannel.open(pending, StandardOpenOption.CREATE_NEW,
			StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
			write(channel, state);
		}
		if (oldBytes == 0) {
			move.publish(pending, file, StandardCopyOption.ATOMIC_MOVE);
		} else {
			move.publish(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		}
		allowance.commitReplacement(bytes, oldBytes);
		writeFailed = false;
	}

	/** Absent identity in a valid index means never used; an unavailable index never means empty. */
	public synchronized Map<SyncIdentity, Long> readUses() throws IOException {
		return read().uses();
	}

	public Path directory(SyncIdentity identity) {
		return root.resolve(identity.serverId().toString()).resolve(identity.worldId().toString());
	}

	private State read() throws IOException {
		checkRoot();
		checkPublication();
		Path file = root.resolve(FILE);
		if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("cache use index is missing or not a regular file");
		}
		try (var input = new DataInputStream(new BufferedInputStream(Files.newInputStream(file,
			LinkOption.NOFOLLOW_LINKS)))) {
			return decode(input);
		} catch (IllegalArgumentException exception) {
			throw new IOException("invalid cache use identity", exception);
		}
	}

	/** Read the index and publication state relative to the caller's verified cache root. */
	synchronized Map<SyncIdentity, Long> readUses(SecureDirectoryStream<Path> directory) throws IOException {
		if (writeFailed) throw new IOException("cache use index needs repair after a failed write");
		var fileSystem = root.getFileSystem();
		try {
			attributes(directory, fileSystem.getPath(PENDING));
			throw new IOException("cache use index has an unresolved publication");
		} catch (NoSuchFileException absent) {
			// Only a missing pending entry permits reading the committed index.
		}
		Path file = fileSystem.getPath(FILE);
		if (!attributes(directory, file).isRegularFile()) {
			throw new IOException("cache use index is missing or not a regular file");
		}
		try (var channel = directory.newByteChannel(file,
				java.util.Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS));
			 var input = new DataInputStream(new BufferedInputStream(Channels.newInputStream(channel)))) {
			return decode(input).uses();
		} catch (IllegalArgumentException exception) {
			throw new IOException("invalid cache use identity", exception);
		}
	}

	private static BasicFileAttributes attributes(SecureDirectoryStream<Path> directory, Path name) throws IOException {
		var view = directory.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
		if (view == null) throw new IOException("cache use index attributes are unsupported");
		return view.readAttributes();
	}

	private static State decode(DataInputStream input) throws IOException {
		if (input.readInt() != FORMAT) throw invalid();
		long counter = input.readLong();
		int count = input.readInt();
		if (count < 0 || counter < count) throw invalid();
		var uses = new HashMap<SyncIdentity, Long>();
		var counters = new HashSet<Long>();
		long largest = 0;
		for (int i = 0; i < count; i++) {
			var identity = new SyncIdentity(readUuid(input), readUuid(input));
			long use = input.readLong();
			if (use <= 0 || use > counter || uses.put(identity, use) != null || !counters.add(use)) {
				throw invalid();
			}
			largest = Math.max(largest, use);
		}
		if (largest != counter || input.read() != -1) throw invalid();
		return new State(counter, uses);
	}

	private void checkRoot() throws IOException {
		for (Path component = root; component != null; component = component.getParent()) {
			if (!Files.isDirectory(component, LinkOption.NOFOLLOW_LINKS)) {
				throw new IOException("cache root component is missing or not a directory");
			}
		}
	}

	/** A leftover publication may be newer than the last committed state. Never rank the old state. */
	private void checkPublication() throws IOException {
		if (writeFailed) throw new IOException("cache use index needs repair after a failed write");
		if (!Files.notExists(root.resolve(PENDING), LinkOption.NOFOLLOW_LINKS)) {
			throw new IOException("cache use index has an unresolved publication");
		}
	}

	private static IOException invalid() {
		return new IOException("invalid cache use index");
	}

	private static void write(FileChannel channel, State state) throws IOException {
		// Flushing drains the buffer before the caller closes the channel.
		var output = new DataOutputStream(new BufferedOutputStream(Channels.newOutputStream(channel)));
		output.writeInt(FORMAT);
		output.writeLong(state.counter());
		output.writeInt(state.uses().size());
		for (var entry : state.uses().entrySet()) {
			writeUuid(output, entry.getKey().serverId());
			writeUuid(output, entry.getKey().worldId());
			output.writeLong(entry.getValue());
		}
		output.flush();
		forceToDisk(channel);
	}

	/**
	 * Crash durability: the bytes are written either way, and a power loss between the flush and the device flush is
	 * not something a test in this process can observe, by construction.
	 */
	private static FileChannel forceToDisk(FileChannel channel) throws IOException {
		channel.force(true);
		return channel;
	}

	private static UUID readUuid(DataInputStream input) throws IOException {
		return new UUID(input.readLong(), input.readLong());
	}

	private static void writeUuid(DataOutputStream output, UUID value) throws IOException {
		output.writeLong(value.getMostSignificantBits());
		output.writeLong(value.getLeastSignificantBits());
	}

	@FunctionalInterface
	interface SpaceProbe {
		long usableBytes(Path path) throws IOException;
	}

	@FunctionalInterface
	interface AtomicMove {
		void publish(Path source, Path target, StandardCopyOption... options) throws IOException;
	}

	private record State(long counter, Map<SyncIdentity, Long> uses) {
		long encodedBytes() {
			return HEADER_BYTES + ENTRY_BYTES * uses.size();
		}
	}
}
