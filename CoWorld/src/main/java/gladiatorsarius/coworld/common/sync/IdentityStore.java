package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persists the stable installation and world UUIDs before either is advertised. A missing record is
 * created once; an existing record is reused; a corrupt or non-v4 record fails closed and needs a
 * deliberate operator repair instead of silent re-identification.
 */
public final class IdentityStore {
	public static final String INSTALL_FILE = "server-id";
	public static final String WORLD_FILE = "world-id";
	private static final String INITIALIZED_PREFIX = "initialized-";

	private static final ConcurrentHashMap<String, Object> LOCKS = new ConcurrentHashMap<>();

	private final Path installDir;
	private final Path worldDir;

	public IdentityStore(Path installDir, Path worldDir) {
		this.installDir = installDir;
		this.worldDir = worldDir;
	}

	public SyncIdentity loadOrCreate() throws IOException, SyncFailure {
		UUID serverId = loadOrCreate(installDir, INSTALL_FILE);
		UUID worldId = loadOrCreate(worldDir, WORLD_FILE);
		return new SyncIdentity(serverId, worldId);
	}

	public Path installRecord() {
		return installDir.resolve(INSTALL_FILE);
	}

	public Path worldRecord() {
		return worldDir.resolve(WORLD_FILE);
	}

	private static UUID loadOrCreate(Path dir, String name) throws IOException, SyncFailure {
		Files.createDirectories(dir);
		Path target = dir.resolve(name);
		Object lock = LOCKS.computeIfAbsent(target.toAbsolutePath().toString(), key -> new Object());
		synchronized (lock) {
			return loadOrCreateLocked(dir, target, name);
		}
	}

	private static UUID loadOrCreateLocked(Path dir, Path target, String name)
		throws IOException, SyncFailure {
		Path marker = dir.resolve(INITIALIZED_PREFIX + name);
		if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
			UUID existing = read(target, name);
			if (!Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
				writeDurably(marker, "initialized");
			}
			return existing;
		}
		if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("identity record is missing after initialization: " + name);
		}
		UUID created = UUID.randomUUID();
		Path temporary = Files.createTempFile(dir, name, ".tmp");
		try {
			writeDurably(temporary, created.toString());
			try {
				Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
			} catch (FileAlreadyExistsException exception) {
				return read(target, name);
			}
		} finally {
			Files.deleteIfExists(temporary);
		}
		writeDurably(marker, "initialized");
		return created;
	}

	private static UUID read(Path target, String name) throws IOException, SyncFailure {
		if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("identity record is not a regular file: " + name);
		}
		String text;
		try {
			text = Files.readString(target, StandardCharsets.UTF_8).trim();
		} catch (IOException exception) {
			throw SyncFailure.unsupported("identity record is unreadable: " + name, exception);
		}
		try {
			UUID value = UUID.fromString(text);
			if (value.version() != 4) {
				throw SyncFailure.unsupported("identity record is not a version 4 UUID: " + name);
			}
			return value;
		} catch (IllegalArgumentException exception) {
			throw SyncFailure.unsupported("identity record is corrupt: " + name, exception);
		}
	}

	private static void writeDurably(Path file, String content) throws IOException {
		byte[] bytes = (content + "\n").getBytes(StandardCharsets.UTF_8);
		try (FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE,
			StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
			ByteBuffer buffer = ByteBuffer.wrap(bytes);
			while (buffer.hasRemaining()) {
				channel.write(buffer);
			}
			channel.force(true);
		}
	}
}
