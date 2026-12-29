package gladiatorsarius.coworld.common.sync;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * File digests this server has already computed, keyed by the file's path and the size and modification time it had
 * when the digest was taken.
 *
 * <p>Every accepted session builds a manifest of the installation's execution files, and a server admits the same
 * installation over and over: the mods, config, versions and libraries roots do not change between two players joining.
 * Hashing them again per join cost 308 ms for a 364 MB installation on the benchmark box, on the single manifest
 * thread every other join waits behind.
 *
 * <p>A hit is only as good as the stamp it was recorded with, which is the same stamp the manifest build already
 * trusts: the build re-stats every file after hashing it and refuses the whole manifest when a size or modification
 * time moved. A file that changed since its entry was recorded therefore misses the cache by its stamp, and a file that
 * changed while keeping both is refused by that check exactly as it was before. What the cache does not do is see a
 * change that leaves both size and modification time identical; that is the assumption the build's own check already
 * rests on, stated here rather than hidden.
 */
public final class ManifestHashCache {
	/** Entries kept before the cache is dropped: a server's execution roots hold thousands of files, not millions. */
	static final int MAX_ENTRIES = 100_000;

	private final Map<Path, Entry> entries = new ConcurrentHashMap<>();

	private record Entry(long size, long modified, byte[] sha256) {
	}

	/** The digest recorded for this stamp, or null when this build must hash the file. */
	byte[] lookup(Path file, long size, long modified) {
		Entry entry = entries.get(file);
		if (entry == null || entry.size != size || entry.modified != modified) return null;
		return entry.sha256.clone();
	}

	void remember(Path file, long size, long modified, byte[] sha256) {
		if (entries.size() >= MAX_ENTRIES) entries.clear();
		entries.put(file, new Entry(size, modified, sha256.clone()));
	}

	/** How many files this cache remembers. */
	public int size() {
		return entries.size();
	}
}
