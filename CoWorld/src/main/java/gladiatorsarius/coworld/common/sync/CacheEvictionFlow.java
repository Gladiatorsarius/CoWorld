package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Deletes admitted whole cache directories and settles only the bytes the allowance ledger counts.
 *
 * <p>One instance belongs to the serialized cache worker and takes the same root, use index and pin
 * registry the guard was built for. Every file deletion runs inside one
 * {@link CacheEvictionGuard#runIfCurrent} admission on the borrowed world handle, so a replaced
 * directory is refused instead of followed. The empty world and server directories are removed
 * afterwards, by name, so a pin can be acquired in that window.
 *
 * <p>A byte is credited only after its delete call returned, only when it sits in a store
 * {@link CacheUsage} counts, and never beyond what the ledger already counts. Run this only after
 * abandoned staging with no active writer has been swept: staging bytes are counted, so evicting
 * whole caches first would delete caches that a sweep would have spared.
 */
public final class CacheEvictionFlow {
	private final Path root;
	private final CacheEvictionGuard guard;
	private final SyncAllowance allowance;
	private final CachePins pins;

	public CacheEvictionFlow(Path root, CacheEvictionGuard guard, SyncAllowance allowance, CachePins pins) {
		if (!root.isAbsolute() || !root.equals(root.normalize()) || root.getParent() == null) {
			throw new IllegalArgumentException(
				"cache root must be a normalized absolute directory below the filesystem root");
		}
		this.root = root;
		this.guard = Objects.requireNonNull(guard);
		this.allowance = Objects.requireNonNull(allowance);
		this.pins = Objects.requireNonNull(pins);
	}

	/**
	 * Evicts whole inactive cache directories, oldest first, until the ledger covers
	 * {@code requiredBytes}. The pass ends as soon as nothing is evictable or one candidate makes no
	 * progress, so an admitted directory that cannot be removed cannot spin this call. The caller
	 * pins every directory it is still using and decides whether the remaining data can fit.
	 */
	public Result evictFor(long requiredBytes) throws IOException {
		if (requiredBytes < 0) throw new IllegalArgumentException("negative required bytes");
		long reclaimed = 0;
		long credited = 0;
		int removed = 0;
		while (allowance.remaining() < requiredBytes) {
			Optional<CacheEvictionGuard.Candidate> selected = guard.selectOldest();
			if (selected.isEmpty()) break;
			Pass pass = evict(selected.get());
			reclaimed = Math.addExact(reclaimed, pass.reclaimedBytes());
			credited = Math.addExact(credited, pass.creditedBytes());
			if (pass.removed()) removed++;
			if (!pass.admitted() || (pass.reclaimedBytes() == 0 && !pass.removed())) break;
		}
		return new Result(reclaimed, credited, removed);
	}

	/**
	 * Deletes staging revisions that no writer is using, and credits the counted bytes it confirmed.
	 * Run this before {@link #evictFor}: staging bytes are counted, so evicting whole caches first
	 * would delete caches that a sweep would have spared.
	 *
	 * <p>A name in {@code activeRevisions} is left alone; every other revision directory in a
	 * world's staging store is deleted. A pinned world directory is skipped, and a name that is not
	 * a directory is left alone rather than followed.
	 */
	public long sweepAbandonedStaging(Set<String> activeRevisions) throws IOException {
		Objects.requireNonNull(activeRevisions);
		long credited = 0;
		try (var rootHandle = CacheEvictionInventory.openRoot(root)) {
			for (SyncIdentity identity : CacheEvictionInventory.read(rootHandle)) {
				Path world = directory(identity);
				synchronized (pins) {
					if (pins.isPinned(world)) continue;
				}
				credited = Math.addExact(credited, sweepWorld(rootHandle, identity, activeRevisions));
			}
		}
		return credited;
	}

	/** One world's staging store, opened by name from the caller's verified root handle. */
	private long sweepWorld(SecureDirectoryStream<Path> rootHandle, SyncIdentity identity,
							Set<String> activeRevisions) throws IOException {
		var fileSystem = root.getFileSystem();
		SecureDirectoryStream<Path> server;
		try {
			server = rootHandle.newDirectoryStream(fileSystem.getPath(identity.serverId().toString()),
				LinkOption.NOFOLLOW_LINKS);
		} catch (NoSuchFileException vanished) {
			return 0;
		}
		try (server) {
			SecureDirectoryStream<Path> world;
			try {
				world = server.newDirectoryStream(fileSystem.getPath(identity.worldId().toString()),
					LinkOption.NOFOLLOW_LINKS);
			} catch (NoSuchFileException vanished) {
				return 0;
			}
			try (world) {
				return sweepStagingLive(world, fileSystem, activeRevisions);
			}
		}
	}

	private long sweepStagingLive(SecureDirectoryStream<Path> world, java.nio.file.FileSystem fileSystem,
							  Set<String> activeRevisions) throws IOException {
		SecureDirectoryStream<Path> staging;
		try {
			staging = world.newDirectoryStream(fileSystem.getPath(CachePublisher.STAGING),
				LinkOption.NOFOLLOW_LINKS);
		} catch (NoSuchFileException absent) {
			return 0;
		}
		try (staging) {
			var settlement = new Settlement();
			for (Path name : names(staging)) {
				if (activeRevisions.contains(name.toString()) || !attributes(staging, name).isDirectory()) {
					continue;
				}
				try (var revision = staging.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)) {
					deleteContents(revision, true, false, settlement);
				}
				staging.deleteDirectory(name);
			}
			return settlement.credited;
		}
	}

	private Pass evict(CacheEvictionGuard.Candidate candidate) throws IOException {
		try (candidate) {
			SyncIdentity identity = candidate.identity();
			Path world = directory(identity);
			Object worldKey;
			Object serverKey;
			try {
				worldKey = directoryKey(world);
				serverKey = directoryKey(world.getParent());
			} catch (NoSuchFileException vanished) {
				// A selection that is already gone is a refused pass: nothing was deleted.
				return new Pass(0, 0, false, false);
			}
			var settlement = new Settlement();
			boolean admitted = guard.runIfCurrent(candidate,
				handle -> deleteContents(handle, false, true, settlement));
			boolean removed = admitted && removeDirectoriesLive(identity, worldKey, serverKey);
			return new Pass(settlement.reclaimed, settlement.credited, removed, admitted);
		}
	}

	/**
	 * Deletes the empty world directory and then its server directory, which stays while another
	 * world of that installation is still cached. Each name is deleted only while it is still the
	 * directory whose key was captured before the deletion pass.
	 */
	private boolean removeDirectoriesLive(SyncIdentity identity, Object worldKey, Object serverKey)
			throws IOException {
		Path world = directory(identity);
		Path server = world.getParent();
		try (var rootHandle = CacheEvictionInventory.openRoot(root)) {
			if (!CacheEvictionGuard.stillNamed(rootHandle, server.getFileName(), serverKey)) return false;
			SecureDirectoryStream<Path> serverHandle;
			try {
				serverHandle = rootHandle.newDirectoryStream(server.getFileName(), LinkOption.NOFOLLOW_LINKS);
			} catch (NoSuchFileException vanished) {
				return false;
			}
			try (serverHandle) {
				if (!CacheEvictionGuard.stillNamed(serverHandle, world.getFileName(), worldKey)) return false;
				serverHandle.deleteDirectory(world.getFileName());
			}
			try {
				if (!CacheEvictionGuard.stillNamed(rootHandle, server.getFileName(), serverKey)) return false;
				rootHandle.deleteDirectory(server.getFileName());
			} catch (DirectoryNotEmptyException anotherWorld) {
				// Another world of the same server installation is still cached.
			} catch (NoSuchFileException vanished) {
				// Already removed by an earlier pass.
			}
		}
		return true;
	}

	/**
	 * One admitted pass over the borrowed directory handle. Nothing here re-enters the guard, the use
	 * index or the pin registry.
	 *
	 * @param counted the directory is inside a store the ledger counts
	 * @param world the directory is the world directory itself, whose counted stores start here
	 */
	private void deleteContents(SecureDirectoryStream<Path> directory, boolean counted, boolean world,
								Settlement settlement) throws IOException {
		// A SecureDirectoryStream hands out its iterator only once, so the pass takes the single listing
		// and deletes exactly those names; each delete call itself refuses a directory left non-empty.
		List<Path> entries = names(directory);
		for (Path name : entries) {
			BasicFileAttributes attributes = attributes(directory, name);
			if (attributes.isDirectory()) {
				boolean childCounted = world ? isCountedStore(name) : counted;
				try (var child = directory.newDirectoryStream(name, LinkOption.NOFOLLOW_LINKS)) {
					deleteContents(child, childCounted, false, settlement);
				}
				directory.deleteDirectory(name);
			} else if (attributes.isRegularFile()) {
				long length = attributes.size();
				directory.deleteFile(name);
				settlement.deleted(length, counted);
			} else {
				// A symlink or special file is never followed and never deleted implicitly.
				throw new IOException("cache directory holds an unsupported entry");
			}
		}
	}

	/** The store names {@link CacheUsage} counts at cache depth; nothing else is charged to it. */
	private static boolean isCountedStore(Path name) {
		String text = name.toString();
		return text.equals(CachePublisher.REVISIONS) || text.equals(CachePublisher.STAGING);
	}

	private Path directory(SyncIdentity identity) {
		return root.resolve(identity.serverId().toString()).resolve(identity.worldId().toString());
	}

	private static List<Path> names(SecureDirectoryStream<Path> directory) throws IOException {
		var names = new ArrayList<Path>();
		try {
			for (Path entry : directory) {
				names.add(entry.getFileName());
			}
		} catch (DirectoryIteratorException exception) {
			throw exception.getCause();
		}
		return names;
	}

	private static BasicFileAttributes attributes(SecureDirectoryStream<Path> directory, Path name) throws IOException {
		var view = directory.getFileAttributeView(name, BasicFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
		if (view == null) throw new IOException("cache directory attributes are unsupported");
		return view.readAttributes();
	}

	private static Object directoryKey(Path directory) throws IOException {
		BasicFileAttributes attributes = Files.readAttributes(directory, BasicFileAttributes.class,
			LinkOption.NOFOLLOW_LINKS);
		if (!attributes.isDirectory() || attributes.fileKey() == null) {
			throw new IOException("cache directory has no usable identity");
		}
		return attributes.fileKey();
	}

	/** Confirmed reclaimed and credited bytes plus the directories this pass removed. */
	public record Result(long reclaimedBytes, long creditedBytes, int removedDirectories) {
	}

	private record Pass(long reclaimedBytes, long creditedBytes, boolean removed, boolean admitted) {
	}

	/** Settles each returned delete immediately; only bytes in a counted store can be credited. */
	private final class Settlement {
		private long reclaimed;
		private long credited;

		private void deleted(long length, boolean counted) {
			reclaimed = Math.addExact(reclaimed, length);
			if (!counted) return;
			long credit = Math.min(length, allowance.committed());
			if (credit > 0) allowance.commitReplacement(0, credit);
			credited = Math.addExact(credited, credit);
		}
	}
}
