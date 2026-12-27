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
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** One index per cache root, owned by the serialized cache worker. */
final class CacheUseIndex {
	static final String FILE = ".use-index";
	static final String PENDING = ".use-index.pending";
	private static final int FORMAT = 0x43575531; // CWU1
	private static final Object INITIALIZATIONS = new Object();

	private final Path root;
	private boolean writeFailed;

	CacheUseIndex(Path root) {
		if (!root.isAbsolute()) throw new IllegalArgumentException("cache root must be absolute");
		this.root = root.normalize();
	}

	/** Only for a caller-verified first setup. Never use this to recover a missing index. */
	synchronized void initialize() throws IOException {
		// Atomic moves may replace a target on some providers, so serialize the absence
		// check and first publish even if two in-process callers construct an index.
		synchronized (INITIALIZATIONS) {
			checkRoot();
			checkPublication();
			Path file = root.resolve(FILE);
			if (!Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
				throw new FileAlreadyExistsException(file.toString());
			}
			publish(new State(0, Map.of()), false);
		}
	}

	/** The caller must not treat an open, use, or release as recorded if this fails. */
	synchronized long recordUse(SyncIdentity identity) throws IOException {
		Objects.requireNonNull(identity);
		State state = read();
		if (state.counter() == Long.MAX_VALUE) throw new IOException("cache use counter exhausted");
		long next = state.counter() + 1;
		state.uses().put(identity, next);
		publish(new State(next, state.uses()), true);
		return next;
	}

	private void publish(State state, boolean replace) throws IOException {
		Path pending = root.resolve(PENDING);
		Path file = root.resolve(FILE);
		try {
			try (var channel = FileChannel.open(pending, StandardOpenOption.CREATE_NEW,
				StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
				write(channel, state);
			}
			if (replace) {
				Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} else {
				Files.move(pending, file, StandardCopyOption.ATOMIC_MOVE);
			}
		} catch (IOException exception) {
			writeFailed = true;
			throw exception;
		}
	}

	/** Absent identity in a valid index means never used; an unavailable index never means empty. */
	synchronized Map<SyncIdentity, Long> readUses() throws IOException {
		return read().uses();
	}

	Path directory(SyncIdentity identity) {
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
		} catch (IllegalArgumentException exception) {
			throw new IOException("invalid cache use identity", exception);
		}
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
		channel.force(true);
	}

	private static UUID readUuid(DataInputStream input) throws IOException {
		return new UUID(input.readLong(), input.readLong());
	}

	private static void writeUuid(DataOutputStream output, UUID value) throws IOException {
		output.writeLong(value.getMostSignificantBits());
		output.writeLong(value.getLeastSignificantBits());
	}

	private record State(long counter, Map<SyncIdentity, Long> uses) { }
}
