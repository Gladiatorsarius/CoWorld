package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Stages the mandatory world and player bootstrap files of {@code docs/syncing-order.md} step 4 from
 * one completed save generation into a private copy and publishes that copy with one atomic rename.
 * A partial copy is never visible as a published revision.
 *
 * <p>The caller owns the save boundary. The supplied generation must already be one completed save
 * generation and must stay that generation for the whole capture; it must invalidate before any
 * selected byte or entry can change. Capture additionally builds the world manifest before and
 * after the copy and refuses the revision when either build differs, so a file that changed or an
 * entry that appeared or vanished during the capture cannot publish.
 *
 * <p>The copy is keyed by world root kind, so the named world-root selection and both player-data
 * spellings of the vanilla save layout stay unambiguous. Nothing here starts a world, sends bytes,
 * proves the copied metadata usable or grants ownership.
 */
public final class WorldBootstrapStaging implements AutoCloseable {
	/** Returns the completed save generation, or a negative value while a save is in progress. */
	@FunctionalInterface
	public interface SaveGeneration {
		long completed() throws IOException;
	}

	private static final String PENDING = "pending";
	private static final String READY = "ready";
	private static final String CONTAINER_PREFIX = "world-bootstrap-";
	private static final int BUFFER_BYTES = 64 * 1024;

	private final SyncIdentity identity;
	private final long generation;
	private final WorldManifest manifest;
	private final Path container;
	private final Path ready;

	private WorldBootstrapStaging(SyncIdentity identity, long generation, WorldManifest manifest,
								  Path container, Path ready) {
		this.identity = identity;
		this.generation = generation;
		this.manifest = manifest;
		this.container = container;
		this.ready = ready;
	}

	/**
	 * Copies the selected world roots into a fresh private directory under {@code store} and
	 * publishes it. The store must be absolute, outside every selected root, and must support an
	 * atomic rename. {@code allowanceBytes} is the remaining allowance for this copy, not the total
	 * budget; the free-space check is additional.
	 */
	public static WorldBootstrapStaging capture(WorldRoots roots, SyncIdentity identity,
			SaveGeneration boundary, Path store, long allowanceBytes) throws IOException, SyncFailure {
		return capture(roots, identity, boundary, store, allowanceBytes, () -> { });
	}

	/** Runs once the manifest exists and before any byte is copied. */
	@FunctionalInterface
	interface AfterManifest {
		void run() throws IOException;
	}

	/** The hook runs once the manifest exists and before any byte is copied. */
	static WorldBootstrapStaging capture(WorldRoots roots, SyncIdentity identity, SaveGeneration boundary,
			Path store, long allowanceBytes, AfterManifest afterManifest) throws IOException, SyncFailure {
		if (roots == null || identity == null || boundary == null || afterManifest == null) {
			throw new IllegalArgumentException("world bootstrap capture requires roots, identity and a boundary");
		}
		if (store == null || !store.isAbsolute()) {
			throw new IllegalArgumentException("world bootstrap store must be an absolute path");
		}
		if (allowanceBytes < 0) {
			throw new IllegalArgumentException("invalid world bootstrap allowance");
		}
		Path stagingStore = store.normalize();
		requireOutsideSelectedRoots(roots, stagingStore);
		requireNoSymlinkAncestors(stagingStore);
		long generation = boundary.completed();
		if (generation < 0) {
			throw SyncFailure.unsupported("world bootstrap source is not at a completed save generation");
		}
		WorldManifest manifest = new ManifestBuilder().buildWorld(roots);
		if (manifest.totalStoredBytes() > allowanceBytes) {
			throw SyncFailure.insufficientAllowance("world bootstrap data exceeds the disk allowance");
		}
		afterManifest.run();
		Files.createDirectories(stagingStore);
		if (spaceBelow(stagingStore, manifest.totalStoredBytes())) {
			throw SyncFailure.writeFailure("not enough free space for the world bootstrap copy", null);
		}
		Path container = Files.createTempDirectory(stagingStore, CONTAINER_PREFIX);
		try {
			Path pending = Files.createDirectory(container.resolve(PENDING));
			byte[] buffer = new byte[BUFFER_BYTES];
			for (WorldManifestEntry entry : manifest.entries()) {
				copy(roots, entry, pending, buffer);
			}
			manifest = verifyCopy(pending, manifest, buffer);
			if (!manifest.equals(new ManifestBuilder().buildWorld(roots))) {
				throw SyncFailure.revisionChanged("world save changed during the world bootstrap capture");
			}
			if (boundary.completed() != generation) {
				throw SyncFailure.revisionChanged("save generation changed during the world bootstrap capture");
			}
			Path ready = container.resolve(READY);
			try {
				Files.move(pending, ready, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException exception) {
				throw SyncFailure.writeFailure("store does not support an atomic world bootstrap publish",
					exception);
			}
			return new WorldBootstrapStaging(identity, generation, manifest, container, ready);
		} catch (IOException | SyncFailure | RuntimeException failure) {
			try {
				deleteTree(container);
			} catch (IOException suppressed) {
				suppressCleanupFailure(failure, suppressed);
			}
			throw failure;
		}
	}

	/** The accepted server/world identity this copy belongs to. It is carried, never authenticated. */
	public SyncIdentity identity() {
		return identity;
	}

	/** The completed save generation the published copy was captured from. */
	public long generation() {
		return generation;
	}

	/** The verified revision of the published copy, in canonical order by root kind then path. */
	public WorldManifest manifest() {
		return manifest;
	}

	/**
	 * Opens one published file by its manifest index. The bytes are the verified copy captured from
	 * the save generation, not the live save. Integrity is established at capture, where the staged
	 * copy is read back once; opening checks that the entry is still a plain regular file of its
	 * recorded length and does not re-hash it, so an in-place edit that keeps the length is not
	 * detected. The caller closes the stream and keeps this staging open until it is done reading.
	 */
	public InputStream open(int entryIndex) throws IOException {
		if (entryIndex < 0 || entryIndex >= manifest.entries().size()) {
			throw new IllegalArgumentException("world bootstrap entry index out of range");
		}
		WorldManifestEntry entry = manifest.entries().get(entryIndex);
		Path file;
		try {
			file = pathOf(ready, entry);
		} catch (SyncFailure failure) {
			throw new IOException("published world bootstrap entry escapes its kind directory", failure);
		}
		if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
			|| Files.size(file) != entry.storedLength()) {
			throw new IOException("published world bootstrap entry is not the verified copy: " + entry.path());
		}
		return Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS);
	}

	/** Deletes the private copy. A consumer that still holds an open stream keeps its own handle. */
	@Override
	public void close() throws IOException {
		deleteTree(container);
	}

	/** The published copy inside the private container; for tests and future senders in this package. */
	Path root() {
		return ready;
	}

	private static void copy(WorldRoots roots, WorldManifestEntry entry, Path pending, byte[] buffer)
		throws IOException, SyncFailure {
		Path base = roots.root(entry.rootKind()).base();
		Path source = base.resolve(entry.path()).normalize();
		if (!source.startsWith(base)) {
			throw SyncFailure.unsupported("world bootstrap entry escapes its selected root: " + entry.path());
		}
		requireNoSymlinkComponents(base, source);
		if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.revisionChanged("world bootstrap entry is no longer a plain file: " + entry.path());
		}
		Path target = pathOf(pending, entry);
		Files.createDirectories(target.getParent());
		MessageDigest digest = ManifestBuilder.digest();
		long copied = 0;
		try (InputStream input = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS);
			 OutputStream output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW,
				 StandardOpenOption.WRITE)) {
			int read;
			while ((read = input.read(buffer)) != -1) {
				copied += read;
				if (copied > entry.storedLength()) {
					throw SyncFailure.revisionChanged("world bootstrap entry grew during capture: " + entry.path());
				}
				digest.update(buffer, 0, read);
				output.write(buffer, 0, read);
			}
		}
		if (copied != entry.storedLength() || !MessageDigest.isEqual(digest.digest(), entry.sha256())) {
			throw SyncFailure.revisionChanged("world bootstrap entry changed after its manifest: " + entry.path());
		}
	}

	/**
	 * Reads the private copy back once, so only bytes matching the manifest can be published. Package
	 * visible so the refusal is pinned directly: no path through a capture can leave a staged copy
	 * that differs from its manifest.
	 */
	static WorldManifest verifyCopy(Path pending, WorldManifest manifest, byte[] buffer)
		throws IOException, SyncFailure {
		Set<String> expected = new HashSet<>();
		for (WorldManifestEntry entry : manifest.entries()) {
			Path file = pathOf(pending, entry);
			expected.add(relative(pending, file));
			if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
				throw SyncFailure.writeFailure("staged world bootstrap entry is missing", null);
			}
			if (Files.size(file) != entry.storedLength()
				|| !MessageDigest.isEqual(digest(file, buffer), entry.sha256())) {
				throw SyncFailure.hashMismatch("staged world bootstrap entry does not match its manifest");
			}
		}
		List<String> found = new ArrayList<>();
		Files.walkFileTree(pending, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
				found.add(relative(pending, file));
				return FileVisitResult.CONTINUE;
			}
		});
		if (found.size() != expected.size() || !expected.containsAll(found)) {
			throw SyncFailure.writeFailure("staged world bootstrap copy has unexpected files", null);
		}
		return manifest;
	}

	/** Whether the store cannot hold the copy. Host free space is not something a test can pin exactly. */
	private static boolean spaceBelow(Path store, long needed) throws IOException {
		return Files.getFileStore(store).getUsableSpace() < needed;
	}

	/**
	 * A cleanup failure is recorded on the failure already being thrown. The container was made by this method and
	 * nothing else holds it, so no input a test can arrange makes the delete fail.
	 */
	private static void suppressCleanupFailure(Throwable failure, IOException suppressed) {
		failure.addSuppressed(suppressed);
	}

	private static Path pathOf(Path base, WorldManifestEntry entry) throws SyncFailure {
		Path resolved = base.resolve(directory(entry.rootKind()));
		for (String segment : entry.path().split("/")) {
			resolved = resolved.resolve(segment);
		}
		Path normalized = resolved.normalize();
		if (!normalized.startsWith(base)) {
			throw SyncFailure.unsupported("world bootstrap entry escapes the staged copy: " + entry.path());
		}
		return normalized;
	}

	/** The one directory each world root kind occupies inside a staged or published copy. */
	private static String directory(int rootKind) {
		return switch (rootKind) {
			case WorldRoot.WORLD -> "world";
			case WorldRoot.DATAPACKS -> "datapacks";
			case WorldRoot.PLAYERS -> "players";
			case WorldRoot.ADVANCEMENTS -> "advancements";
			case WorldRoot.STATISTICS -> "statistics";
			default -> throw new IllegalArgumentException("invalid world root kind");
		};
	}

	private static void requireOutsideSelectedRoots(WorldRoots roots, Path store) throws SyncFailure {
		for (WorldRoot root : roots.roots()) {
			if (store.startsWith(root.base())) {
				throw SyncFailure.unsupported("world bootstrap store is inside a selected world root");
			}
		}
	}

	private static void requireNoSymlinkAncestors(Path path) throws IOException {
		for (Path current = path; current != null; current = current.getParent()) {
			if (Files.isSymbolicLink(current)) {
				throw new IOException("world bootstrap store component is a symbolic link: " + current);
			}
		}
	}

	private static void requireNoSymlinkComponents(Path base, Path resolved) throws SyncFailure {
		if (Files.isSymbolicLink(base)) {
			throw SyncFailure.unsupported("selected world root is a symbolic link");
		}
		Path current = base;
		for (Path segment : base.relativize(resolved)) {
			current = current.resolve(segment);
			if (Files.isSymbolicLink(current)) {
				throw SyncFailure.unsupported("symbolic link in a selected world path: " + current);
			}
		}
	}

	private static String relative(Path root, Path file) {
		return root.relativize(file).toString().replace('\\', '/');
	}

	private static byte[] digest(Path file, byte[] buffer) throws IOException {
		MessageDigest digest = ManifestBuilder.digest();
		try (InputStream input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
			int read;
			while ((read = input.read(buffer)) != -1) {
				digest.update(buffer, 0, read);
			}
		}
		return digest.digest();
	}

	private static void deleteTree(Path root) throws IOException {
		if (Files.notExists(root, LinkOption.NOFOLLOW_LINKS)) {
			return;
		}
		Files.walkFileTree(root, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				Files.delete(file);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
				if (failure != null) {
					throw failure;
				}
				Files.delete(directory);
				return FileVisitResult.CONTINUE;
			}
		});
	}
}
