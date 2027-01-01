package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;

/**
 * Builds one bounded, canonical manifest from explicit roots. Symlinks, special files, path
 * collisions and files that change during hashing fail closed; nothing is silently dropped.
 */
public final class ManifestBuilder {
	private static final int BUFFER = 8192;
	private static final Comparator<ManifestEntry> ORDER = (left, right) ->
		compare(left.rootKind(), left.path(), right.rootKind(), right.path());
	private static final Comparator<WorldManifestEntry> WORLD_ORDER = (left, right) ->
		compare(left.rootKind(), left.path(), right.rootKind(), right.path());

	private record Stamp(long size, long modified) {
	}

	@FunctionalInterface
	interface FileHasher {
		byte[] hash(Path file, long expectedSize) throws IOException;
	}

	@FunctionalInterface
	private interface EntrySink {
		void add(int rootKind, String path, long storedLength, byte[] sha256);
	}

	private final FileHasher hasher;
	private final ManifestHashCache cache;

	public ManifestBuilder() {
		this(ManifestBuilder::hash, null);
	}

	/**
	 * @param cache digests already computed for this installation, reused while a file's size and modification time
	 *              match the stamp they were taken with; null hashes every file
	 */
	public ManifestBuilder(ManifestHashCache cache) {
		this(ManifestBuilder::hash, cache);
	}

	ManifestBuilder(FileHasher hasher) {
		this(hasher, null);
	}

	ManifestBuilder(FileHasher hasher, ManifestHashCache cache) {
		this.hasher = hasher;
		this.cache = cache;
	}

	ExecutionSnapshot build(SelectedRoots roots) throws IOException, SyncFailure {
		return build(roots, SyncPackets.SYNC_MANIFEST_LIMIT);
	}

	public ExecutionSnapshot build(SelectedRoots roots, int entryBudget) throws IOException, SyncFailure {
		return build(roots, entryBudget, () -> { });
	}

	ExecutionSnapshot build(SelectedRoots roots, Runnable afterHashing) throws IOException, SyncFailure {
		return build(roots, SyncPackets.SYNC_MANIFEST_LIMIT, afterHashing);
	}

	private ExecutionSnapshot build(SelectedRoots roots, int entryBudget, Runnable afterHashing)
		throws IOException, SyncFailure {
		List<ManifestEntry> entries = new ArrayList<>();
		Map<String, String> aliases = new HashMap<>();
		Map<Path, Stamp> stamps = new HashMap<>();
		EntryBudget budget = new EntryBudget(entryBudget);
		EntrySink sink = (kind, path, length, hash) -> entries.add(new ManifestEntry(kind, path, length, hash));
		RuntimeArtifact artifact;
		try {
			for (ExecutionRoot root : roots.roots()) {
				collect(root.rootKind(), root.base(), List.of(), sink, aliases, stamps, budget);
			}
			// The artifact is hashed by the same funnel as the entries: a file that changes while it is being
			// hashed is a revision change here too, not an unchecked exception out of the builder.
			artifact = artifact(roots.runtimeArtifact(), aliases, stamps);
		} catch (UnsupportedEntryException exception) {
			throw SyncFailure.unsupported(exception.getMessage(), exception.getCause());
		} catch (ChangedDuringBuildException exception) {
			throw SyncFailure.revisionChanged(exception.getMessage());
		}
		entries.sort(ORDER);
		long total = artifact.storedLength();
		for (ManifestEntry entry : entries) {
			total = Math.addExact(total, entry.storedLength());
		}
		afterHashing.run();
		verifyUnchanged(stamps);
		return new ExecutionSnapshot(entries, artifact, total);
	}

	/**
	 * One root's entries, hashed by the same path a session manifest uses, in canonical manifest order.
	 * The dependency-rule registry derives its mod-set identity from these entries instead of a second
	 * description of the same mod set, so the identity a summary carries is the identity the manifest of
	 * that revision carries. A caller that needs the whole artifact still builds the full manifest.
	 */
	public List<ManifestEntry> entries(ExecutionRoot root) throws IOException, SyncFailure {
		return entries(root, SyncPackets.SYNC_MANIFEST_LIMIT);
	}

	public List<ManifestEntry> entries(ExecutionRoot root, int entryBudget) throws IOException, SyncFailure {
		List<ManifestEntry> entries = new ArrayList<>();
		Map<String, String> aliases = new HashMap<>();
		Map<Path, Stamp> stamps = new HashMap<>();
		EntryBudget budget = new EntryBudget(entryBudget);
		try {
			collect(root.rootKind(), root.base(), List.of(),
				(kind, path, length, hash) -> entries.add(new ManifestEntry(kind, path, length, hash)),
				aliases, stamps, budget);
		} catch (UnsupportedEntryException exception) {
			throw SyncFailure.unsupported(exception.getMessage(), exception.getCause());
		} catch (ChangedDuringBuildException exception) {
			throw SyncFailure.revisionChanged(exception.getMessage());
		}
		entries.sort(ORDER);
		verifyUnchanged(stamps);
		return List.copyOf(entries);
	}

	public WorldManifest buildWorld(WorldRoots roots) throws IOException, SyncFailure {
		return buildWorld(roots, SyncPackets.SYNC_MANIFEST_LIMIT);
	}

	/**
	 * Builds the world bootstrap manifest within the caller's eventual payload ceiling. The default is
	 * the sync manifest limit; a caller with a larger bound passes it explicitly.
	 */
	public WorldManifest buildWorld(WorldRoots roots, int entryBudget) throws IOException, SyncFailure {
		return buildWorld(roots, entryBudget, () -> { });
	}

	WorldManifest buildWorld(WorldRoots roots, Runnable afterHashing) throws IOException, SyncFailure {
		return buildWorld(roots, SyncPackets.SYNC_MANIFEST_LIMIT, afterHashing);
	}

	private WorldManifest buildWorld(WorldRoots roots, int entryBudget, Runnable afterHashing)
		throws IOException, SyncFailure {
		List<WorldManifestEntry> entries = new ArrayList<>();
		List<Integer> absent = new ArrayList<>();
		Map<String, String> aliases = new HashMap<>();
		Map<Path, Stamp> stamps = new HashMap<>();
		EntryBudget budget = new EntryBudget(entryBudget);
		EntrySink sink = (kind, path, length, hash) ->
			entries.add(new WorldManifestEntry(kind, path, length, hash));
		try {
			for (WorldRoot root : roots.roots()) {
				if (!root.required() && !Files.exists(root.base(), LinkOption.NOFOLLOW_LINKS)) {
					absent.add(root.rootKind());
					continue;
				}
				collect(root.rootKind(), root.base(), root.selectedEntries(), sink, aliases, stamps, budget);
			}
		} catch (UnsupportedEntryException exception) {
			throw SyncFailure.unsupported(exception.getMessage(), exception.getCause());
		} catch (ChangedDuringBuildException exception) {
			throw SyncFailure.revisionChanged(exception.getMessage());
		}
		entries.sort(WORLD_ORDER);
		long total = 0;
		for (WorldManifestEntry entry : entries) {
			total = Math.addExact(total, entry.storedLength());
		}
		afterHashing.run();
		verifyUnchanged(stamps);
		return new WorldManifest(entries, absent, total);
	}

	private void collect(int rootKind, Path base, List<String> selected, EntrySink sink,
						 Map<String, String> aliases, Map<Path, Stamp> stamps, EntryBudget budget)
		throws IOException, SyncFailure {
		if (Files.isSymbolicLink(base) || !Files.isDirectory(base, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("selected root is not a plain directory: " + base);
		}
		if (selected.isEmpty()) {
			walk(rootKind, base, base, sink, aliases, stamps, budget);
			return;
		}
		for (String name : selected) {
			Path entry = base.resolve(name);
			if (Files.isSymbolicLink(entry)) {
				throw new UnsupportedEntryException("symbolic link in selected root: " + entry);
			}
			if (Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) {
				walk(rootKind, base, entry, sink, aliases, stamps, budget);
			} else if (Files.isRegularFile(entry, LinkOption.NOFOLLOW_LINKS)) {
				add(rootKind, base, entry, attributesOf(entry), sink, aliases, stamps, budget);
			} else {
				throw new UnsupportedEntryException("selected entry is missing: " + entry);
			}
		}
	}

	private void walk(int rootKind, Path base, Path start, EntrySink sink, Map<String, String> aliases,
					  Map<Path, Stamp> stamps, EntryBudget budget) throws IOException {
		Files.walkFileTree(start, new SimpleFileVisitor<>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
				if (attributes.isSymbolicLink()) {
					throw new UnsupportedEntryException("symbolic link in selected root: " + file);
				}
				if (!attributes.isRegularFile()) {
					throw new UnsupportedEntryException("special file in selected root: " + file);
				}
				add(rootKind, base, file, attributes, sink, aliases, stamps, budget);
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(Path file, IOException exception) throws IOException {
				throw new UnsupportedEntryException("unreadable entry in selected root: " + file, exception);
			}
		});
	}

	private void add(int rootKind, Path base, Path file, BasicFileAttributes attributes, EntrySink sink,
					 Map<String, String> aliases, Map<Path, Stamp> stamps, EntryBudget budget)
		throws IOException {
		String path = base.relativize(file).toString().replace('\\', '/');
		try {
			CoWorldPackets.validateManifestPath(path);
		} catch (IllegalArgumentException exception) {
			// A path the manifest format refuses is an unsupported entry, not a crash: the builder's
			// contract is that every refusal leaves build as a SyncFailure carrying a wire reason.
			throw new UnsupportedEntryException(exception.getMessage() + ": " + path, exception);
		}
		budget.add(path);
		String key = rootKind + ":" + CoWorldPackets.platformAliasKey(path);
		if (aliases.putIfAbsent(key, path) != null) {
			throw new UnsupportedEntryException("duplicate or platform-colliding path: " + path);
		}
		byte[] hash = digestOf(file, attributes.size(), attributes.lastModifiedTime().toMillis());
		sink.add(rootKind, path, attributes.size(), hash);
		stamps.put(file, new Stamp(attributes.size(), attributes.lastModifiedTime().toMillis()));
	}

	private static BasicFileAttributes attributesOf(Path file) throws IOException {
		return Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
	}

	private static int compare(int leftKind, String leftPath, int rightKind, String rightPath) {
		int root = Integer.compare(leftKind, rightKind);
		if (root != 0) return root;
		return Arrays.compareUnsigned(leftPath.getBytes(StandardCharsets.UTF_8),
			rightPath.getBytes(StandardCharsets.UTF_8));
	}

	private RuntimeArtifact artifact(Path file, Map<String, String> aliases, Map<Path, Stamp> stamps)
		throws IOException, SyncFailure {
		if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
			throw SyncFailure.unsupported("runtime artifact is not a plain file: " + file);
		}
		BasicFileAttributes attributes = attributesOf(file);
		String name = file.getFileName().toString();
		if (aliases.putIfAbsent("runtime:" + CoWorldPackets.platformAliasKey(name), name) != null) {
			throw SyncFailure.unsupported("runtime artifact name collides: " + name);
		}
		long modified = attributes.lastModifiedTime().toMillis();
		byte[] hash = digestOf(file, attributes.size(), modified);
		stamps.put(file, new Stamp(attributes.size(), modified));
		try {
			return new RuntimeArtifact(name, attributes.size(), hash);
		} catch (IllegalArgumentException exception) {
			// The artifact's name is a manifest path like any entry's: a name the format refuses is an
			// unsupported entry, so it leaves the builder as a SyncFailure instead of a crash.
			throw SyncFailure.unsupported(exception.getMessage() + ": " + name, exception);
		}
	}

	/** One file's digest, from the cache when this installation has not changed it since the digest was taken. */
	private byte[] digestOf(Path file, long size, long modified) throws IOException {
		if (cache == null) return hasher.hash(file, size);
		byte[] remembered = cache.lookup(file, size, modified);
		if (remembered != null) return remembered;
		byte[] digest = hasher.hash(file, size);
		cache.remember(file, size, modified, digest);
		return digest;
	}

	private static byte[] hash(Path file, long expectedSize) throws IOException {
		MessageDigest digest = digest();
		long counted = 0;
		byte[] buffer = new byte[BUFFER];
		try (InputStream input = Files.newInputStream(file)) {
			int read;
			while ((read = input.read(buffer)) > 0) {
				digest.update(buffer, 0, read);
				counted += read;
			}
		}
		if (counted != expectedSize) {
			throw new ChangedDuringBuildException("file changed while hashing: " + file);
		}
		return digest.digest();
	}

	static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is unavailable", exception);
		}
	}

	private static final class EntryBudget {
		private int remaining;
		private int count;

		private EntryBudget(int remaining) {
			this.remaining = remaining;
		}

		private void add(String path) {
			if (count == CoWorldPackets.MAX_MANIFEST_ENTRIES) {
				throw new UnsupportedEntryException("manifest has too many entries");
			}
			int bytes = SyncPackets.manifestEntryBytes(path);
			if (bytes > remaining) {
				throw new UnsupportedEntryException("manifest exceeds the sync payload limit");
			}
			count++;
			remaining -= bytes;
		}
	}

	private static void verifyUnchanged(Map<Path, Stamp> stamps) throws IOException, SyncFailure {
		for (Map.Entry<Path, Stamp> entry : stamps.entrySet()) {
			BasicFileAttributes attributes = attributesOf(entry.getKey());
			Stamp stamp = entry.getValue();
			if (!attributes.isRegularFile() || attributes.size() != stamp.size()
				|| attributes.lastModifiedTime().toMillis() != stamp.modified()) {
				throw SyncFailure.revisionChanged("file changed during manifest build: " + entry.getKey());
			}
		}
	}

	static final class ChangedDuringBuildException extends RuntimeException {
		ChangedDuringBuildException(String message) {
			super(message);
		}
	}

	/** Signals an entry that must fail the build closed, mapped to the unsupported wire reason. */
	private static final class UnsupportedEntryException extends RuntimeException {
		private UnsupportedEntryException(String message) {
			super(message);
		}

		private UnsupportedEntryException(String message, Throwable cause) {
			super(message, cause);
		}
	}
}
