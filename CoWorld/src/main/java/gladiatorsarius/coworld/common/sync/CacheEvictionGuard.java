package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributeView;
import java.util.Objects;
import java.util.Optional;

/** Admission only. This helper neither deletes cache data nor reports reclaimed space. */
public final class CacheEvictionGuard {
	private final Path root;
	private final CacheUseIndex uses;
	private final CachePins pins;
	private final CacheEvictionOrder order;

	/** The index and pin registry must be the same instances used by the serialized cache worker. */
	public CacheEvictionGuard(Path root, CacheUseIndex uses, CachePins pins) {
		if (!root.isAbsolute() || !root.equals(root.normalize()) || root.getParent() == null) {
			throw new IllegalArgumentException("cache root must be a normalized absolute directory below the filesystem root");
		}
		this.root = root;
		this.uses = uses;
		this.pins = pins;
		this.order = new CacheEvictionOrder(uses, pins);
	}

	/** Selects an attempt, not permission to act. The caller must close a returned candidate. */
	Optional<Candidate> selectOldest() throws IOException {
		var selected = new Candidate(this);
		try {
			selected.root = CacheEvictionInventory.openRoot(root);
			selected.identity = oldest(selected.root);
			if (selected.identity == null) {
				selected.close();
				return Optional.empty();
			}
			selected.serverName = root.getFileSystem().getPath(selected.identity.serverId().toString());
			selected.worldName = root.getFileSystem().getPath(selected.identity.worldId().toString());
			selected.server = open(selected.root, selected.serverName);
			selected.world = open(selected.server, selected.worldName);
			selected.keys = new Keys(key(selected.root), key(selected.server), key(selected.world));
			return Optional.of(selected);
		} catch (IOException | RuntimeException | Error failure) {
			try (selected) {
				throw failure;
			}
		}
	}

	/**
	 * Re-ranks and admits the exact candidate at most once. False means no operation ran; a selected
	 * server or world name that is no longer there is a stale identity and also returns false, while
	 * any other I/O failure, including a missing configured root, propagates and does not imply
	 * reclaim. The trusted operation must be short, synchronous and handle-relative. The name checks
	 * are point-in-time; the borrowed handle cannot be redirected by a later rename. The operation
	 * must not retain or close that handle, re-enter the guard, index or pin registry, or wait for
	 * work on the cache worker.
	 */
	boolean runIfCurrent(Candidate selected, Operation operation) throws IOException {
		Objects.requireNonNull(operation);
		// One answer for every refusal, so no return site of its own can be mutated into a second verdict.
		boolean admitted = selected.owner == this;
		// Same order as CacheEvictionOrder. Keep both monitors held through the operation.
		synchronized (uses) {
			synchronized (pins) {
				admitted = admitted && !selected.closed && !selected.attempted;
				if (admitted) {
					selected.attempted = true;
					try (var scan = CacheEvictionInventory.openRoot(root)) {
						admitted = selected.keys.root().equals(key(scan)) && selected.identity.equals(oldest(scan));
					}
					// Check the configured root name again after ranking; the scan stayed bound to its handle.
					try (var current = CacheEvictionInventory.openRoot(root)) {
						// Bind the root, then the server name under it, before trusting the borrowed server handle:
						// a replaced server directory must refuse without asking the old handle for a world.
						admitted = admitted && selected.keys.root().equals(key(current))
							&& stillNamed(current, selected.serverName, selected.keys.server())
							// Only then ask the held server handle for the world. A removed or renamed world is a
							// stale identity like any other replacement, not a read fault.
							&& stillNamed(selected.server, selected.worldName, selected.keys.world());
						// A later rename cannot redirect this borrowed handle to a replacement directory.
						if (admitted) operation.run(selected.world);
					}
				}
			}
		}
		return admitted;
	}

	private SyncIdentity oldest(SecureDirectoryStream<Path> directory) throws IOException {
		var inventory = CacheEvictionInventory.read(directory);
		if (inventory.isEmpty()) return null;
		var sample = inventory.getFirst();
		Path samplePath = root.resolve(sample.serverId().toString()).resolve(sample.worldId().toString());
		if (!samplePath.equals(uses.directory(sample))) {
			throw new IOException("eviction guard and cache use index have different roots");
		}
		var ranked = order.candidates(inventory, directory);
		return ranked.isEmpty() ? null : ranked.getFirst();
	}

	private static SecureDirectoryStream<Path> open(SecureDirectoryStream<Path> parent, Path name) throws IOException {
		return parent.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS);
	}

	private static Object key(SecureDirectoryStream<Path> directory) throws IOException {
		return directoryKey(directory.getFileAttributeView(BasicFileAttributeView.class));
	}

	/**
	 * True only while {@code name} under {@code parent} is still the directory identified by {@code key}.
	 * A name that is no longer there is a stale identity, so it refuses instead of failing; every other
	 * read failure propagates, so a fault can never be read as an admission or as a plain refusal.
	 */
	static boolean stillNamed(SecureDirectoryStream<Path> parent, Path name, Object key) throws IOException {
		try {
			return key.equals(directoryKey(parent.getFileAttributeView(name, BasicFileAttributeView.class,
				LinkOption.NOFOLLOW_LINKS)));
		} catch (NoSuchFileException absent) {
			return false;
		}
	}

	private static Object directoryKey(BasicFileAttributeView view) throws IOException {
		if (view == null) throw new IOException("cache directory attributes are unsupported");
		var attributes = view.readAttributes();
		Object key = attributes.fileKey();
		if (!attributes.isDirectory() || key == null) throw new IOException("cache directory has no usable identity");
		return key;
	}

	private record Keys(Object root, Object server, Object world) { }

	@FunctionalInterface
	interface Operation {
		void run(SecureDirectoryStream<Path> world) throws IOException;
	}

	/** Retains the selected directory objects until the caller closes the candidate. */
	static final class Candidate implements AutoCloseable {
		private final CacheEvictionGuard owner;
		private SecureDirectoryStream<Path> root;
		private SecureDirectoryStream<Path> server;
		private SecureDirectoryStream<Path> world;
		private SyncIdentity identity;
		private Path serverName;
		private Path worldName;
		private Keys keys;
		private boolean attempted;
		private boolean closed;

		private Candidate(CacheEvictionGuard owner) {
			this.owner = owner;
		}

		/** The identity this selection was ranked for; the admission still rechecks both names. */
		SyncIdentity identity() {
			return identity;
		}

		@Override
		public void close() throws IOException {
			synchronized (owner.uses) {
				if (closed) return;
				closed = true;
				try (var rootHandle = root; var serverHandle = server; var worldHandle = world) {
					// Close all handles in reverse order, including after a partial selection.
				}
			}
		}
	}
}
