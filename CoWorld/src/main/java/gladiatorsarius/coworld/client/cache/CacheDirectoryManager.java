package gladiatorsarius.coworld.client.cache;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;

/**
 * The client cache layout: one directory per stable server and world UUID below the game
 * directory's cache root, and the pins that keep a directory in use out of eviction.
 *
 * <p>Every directory name is a canonical UUID spelling, so a cache is selected by identity and
 * never by a hostname, a session or a save name. Creating a directory refuses a symbolic link, a
 * file or any other non-directory at a name it needs, rather than following it.
 */
public final class CacheDirectoryManager {
	/** The cache root inside the game directory. Every server and world directory lives below it. */
	public static final String CACHE_ROOT = "coworld-cache";

	private final Path root;
	private final CachePins pins;

	public CacheDirectoryManager(Path cacheRoot) {
		this(cacheRoot, CachePins.SHARED);
	}

	CacheDirectoryManager(Path cacheRoot, CachePins pins) {
		if (cacheRoot == null || !cacheRoot.isAbsolute()) {
			throw new IllegalArgumentException("cache root must be absolute");
		}
		this.root = cacheRoot.normalize();
		this.pins = pins;
	}

	/** The cache root for one game directory. */
	public static Path rootFor(Path gameDirectory) {
		if (gameDirectory == null || !gameDirectory.isAbsolute()) {
			throw new IllegalArgumentException("game directory must be absolute");
		}
		return gameDirectory.resolve(CACHE_ROOT);
	}

	public Path root() {
		return root;
	}

	/** The directory of one server and world, whether or not it exists yet. */
	public Path directory(UUID serverId, UUID worldId) {
		return directory(root, serverId, worldId);
	}

	public Path directory(SyncIdentity identity) {
		return directory(identity.serverId(), identity.worldId());
	}

	public static Path directory(Path cacheRoot, UUID serverId, UUID worldId) {
		if (cacheRoot == null || serverId == null || worldId == null) {
			throw new IllegalArgumentException("cache directory needs a root and both identities");
		}
		return cacheRoot.resolve(serverId.toString()).resolve(worldId.toString());
	}

	/**
	 * Creates the root, server and world directories if they are absent. An existing name that is
	 * not a plain directory, or a symbolic link anywhere above the root, refuses the cache instead
	 * of writing through it.
	 */
	public Path ensureDirectory(UUID serverId, UUID worldId) throws IOException, SyncFailure {
		requireNoSymlinkAncestors(root);
		Path server = root.resolve(serverId.toString());
		Path world = server.resolve(worldId.toString());
		create(root);
		create(server);
		create(world);
		return world;
	}

	public Path ensureDirectory(SyncIdentity identity) throws IOException, SyncFailure {
		return ensureDirectory(identity.serverId(), identity.worldId());
	}

	/** Pins the directory for a cache user. Pin before creating or writing it. */
	public CachePins.Pin pin(UUID serverId, UUID worldId) {
		return pins.acquire(directory(serverId, worldId));
	}

	public CachePins.Pin pin(SyncIdentity identity) {
		return pin(identity.serverId(), identity.worldId());
	}

	public boolean isPinned(UUID serverId, UUID worldId) {
		return pins.isPinned(directory(serverId, worldId));
	}

	public boolean isPinned(SyncIdentity identity) {
		return isPinned(identity.serverId(), identity.worldId());
	}

	private static void create(Path directory) throws IOException, SyncFailure {
		if (Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
			return;
		}
		if (Files.isSymbolicLink(directory)) {
			throw SyncFailure.unsupported("cache directory is a symbolic link: " + directory);
		}
		if (Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("cache path is not a directory: " + directory);
		}
		try {
			Files.createDirectory(directory);
		} catch (FileAlreadyExistsException raced) {
			// Another writer of this game directory created the name first; the check below decides whether the name
			// it created is usable.
		}
		if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("cache path is not a directory: " + directory);
		}
	}

	/** No component of the cache path may be a symbolic link, including the ancestors above it. */
	private static void requireNoSymlinkAncestors(Path root) throws SyncFailure {
		for (Path current = root; current != null; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) {
				throw SyncFailure.unsupported("cache path component is a symbolic link: " + current);
			}
		}
	}
}
