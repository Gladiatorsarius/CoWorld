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
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persists the stable installation and world UUIDs before either is advertised. A missing record is
 * created once; an existing record is reused; a corrupt or non-v4 record fails closed and needs a
 * deliberate operator repair instead of silent re-identification. The marker written beside a record
 * names the identity it belongs to, so a record that is gone while its marker remains is repaired to
 * that same identity rather than re-identified.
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

	/** One identity per process and per save, so a second reader cannot identify the same world again. */
	private static final ConcurrentHashMap<String, SyncIdentity> SHARED = new ConcurrentHashMap<>();

	/**
	 * The identity this process uses for one installation and one world save.
	 *
	 * <p>More than one place reads the identity: the admission that owns a session's sync, and the manifest built for a
	 * client that joins. Each of those reads used to load or create its own, and a world directory that is created or
	 * recreated while the server runs then holds two identities in one process: the manifest carried the one minted
	 * before the directory was recreated and the admission the one minted after it, so the client was told the world it
	 * had just been given was another world's and replaced everything it held (run 52887795903: the manifest named
	 * 019a16bc, the admission 7baf65d8, for one save). The identity is minted once per process and per save, and every
	 * reader in that process is given that one.
	 *
	 * <p>The record is written back when the process already knows the identity and the file is gone, so a directory
	 * that lost its record while the server was running still leaves the identity behind for the next process instead of
	 * making the world look new on every restart.
	 */
	public static SyncIdentity shared(Path installDir, Path worldDir) throws IOException, SyncFailure {
		Objects.requireNonNull(installDir, "install directory");
		Objects.requireNonNull(worldDir, "world directory");
		String key = installDir.toAbsolutePath().normalize() + "\u0000" + worldDir.toAbsolutePath().normalize();
		SyncIdentity known = SHARED.get(key);
		if (known != null) {
			return keep(installDir, worldDir, known);
		}
		Object lock = LOCKS.computeIfAbsent("shared:" + key, ignored -> new Object());
		synchronized (lock) {
			known = SHARED.get(key);
			if (known == null) {
				known = new IdentityStore(installDir, worldDir).loadOrCreate();
				SHARED.put(key, known);
			}
			return keep(installDir, worldDir, known);
		}
	}

	/**
	 * Write a record this process already holds an identity for when its file is gone.
	 *
	 * <p>Only an absent file is written, and only with an identity this process minted or read here: a record that is
	 * there is never overwritten, so a world that was deliberately given another identity is not pulled back.
	 */
	private static SyncIdentity keep(Path installDir, Path worldDir, SyncIdentity identity) {
		keepOne(installDir, INSTALL_FILE, identity.serverId());
		keepOne(worldDir, WORLD_FILE, identity.worldId());
		return identity;
	}

	private static void keepOne(Path dir, String name, UUID identity) {
		Path target = dir.resolve(name);
		try {
			Files.createDirectories(dir);
			if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
				writeDurably(target, identity.toString());
			}
			Path marker = dir.resolve(INITIALIZED_PREFIX + name);
			if (!Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
				writeDurably(marker, identity.toString());
			}
		} catch (IOException unwritable) {
			// A record that cannot be written leaves the identity in this process only, which is what it already had:
			// the next reader here still gets the same identity, and the next process re-reads the file.
		}
	}

	public Path installRecord() {
		return installDir.resolve(INSTALL_FILE);
	}

	public Path worldRecord() {
		return worldDir.resolve(WORLD_FILE);
	}

	/**
	 * What this directory's identity records look like, for the line that has to explain a world that was identified
	 * twice. A world that keeps its identity keeps its record: a record that is there is named by its write time, and a
	 * record and its marker both absent is a directory that has nothing to repair from and will be given a new
	 * identity. {@code level} is the world's own level file, so a directory that was recreated shows as an absent
	 * record beside a level file that was written after the session that used it.
	 */
	public static String describe(Path dir) {
		return "record=" + presence(dir.resolve(WORLD_FILE))
			+ " marker=" + presence(dir.resolve(INITIALIZED_PREFIX + WORLD_FILE))
			+ " level=" + presence(dir.resolve("level.dat"));
	}

	private static String presence(Path file) {
		try {
			if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) return "absent";
			return "written@" + Files.getLastModifiedTime(file).toMillis();
		} catch (IOException unreadable) {
			return "unreadable";
		}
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
			return repair(target, marker, name);
		}
		UUID created = UUID.randomUUID();
		Path temporary = Files.createTempFile(dir, name, ".tmp");
		UUID identity = created;
		try {
			writeDurably(temporary, created.toString());
			identity = moveRecord(temporary, target, name, created);
		} finally {
			Files.deleteIfExists(temporary);
		}
		// The marker names the identity it was written for: a copy that carries the marker without the record, or a
		// record deleted after it was written, can then be repaired to the same identity instead of minting a second
		// one that every client would read as a different world. A record another writer already put there is left
		// alone, marker included.
		if (identity.equals(created)) {
			writeDurably(marker, created.toString());
		}
		return identity;
	}

	/**
	 * Writes the record again for an identity whose marker is still there.
	 *
	 * <p>The record was initialized on this directory and its marker says which identity it was, so this is the
	 * deliberate repair {@code docs/sync.md} asks for and not a re-identification: a fresh UUID would make the same
	 * world look like another one to every client that cached it. A marker from before it carried the identity cannot
	 * repair anything and still fails closed, because nothing there says which identity the record had.
	 */
	private static UUID repair(Path target, Path marker, String name) throws SyncFailure {
		UUID identity;
		try {
			identity = UUID.fromString(Files.readString(marker, StandardCharsets.UTF_8).trim());
		} catch (IOException | IllegalArgumentException unreadable) {
			throw SyncFailure.unsupported("identity record is missing after initialization: " + name, unreadable);
		}
		if (identity.version() != 4) {
			throw SyncFailure.unsupported("identity record is missing after initialization: " + name);
		}
		try {
			writeDurably(target, identity.toString());
		} catch (IOException unwritable) {
			throw SyncFailure.unsupported("identity record could not be repaired: " + name, unwritable);
		}
		return identity;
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
			forceToDisk(channel);
		}
	}

	/**
	 * The identity this writer ends up with: its own when the move landed, the other writer's when it did not. Losing
	 * the move needs a file to appear between createTempFile and move, which no test can arrange without a hook here.
	 */
	private static UUID moveRecord(Path temporary, Path target, String name, UUID created)
		throws IOException, SyncFailure {
		try {
			Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
		} catch (FileAlreadyExistsException exception) {
			return read(target, name);
		}
		return created;
	}

	/**
	 * Crash durability: the content is written either way, and a power loss between the write and the flush is not
	 * something a test in this process can observe, by construction.
	 */
	private static FileChannel forceToDisk(FileChannel channel) throws IOException {
		channel.force(true);
		return channel;
	}
}
