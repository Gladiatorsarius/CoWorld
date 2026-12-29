package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ManifestHashCacheTest {
	@TempDir
	Path temp;

	@Test
	void aSecondBuildHashesNothingItAlreadyKnows() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		Fixtures.write(roots.root(2).base(), "x.txt", "x");
		var cache = new ManifestHashCache();
		var hashes = new AtomicInteger();
		new ManifestBuilder(counting(hashes), cache).build(roots);

		int first = hashes.get();
		new ManifestBuilder(counting(hashes), cache).build(roots);

		assertEquals(3, first);
		assertEquals(3, hashes.get());
	}

	@Test
	void aCachedDigestIsTheOneTheManifestCarries() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		var cache = new ManifestHashCache();
		ExecutionSnapshot first = new ManifestBuilder(cache).build(roots);

		ExecutionSnapshot second = new ManifestBuilder(cache).build(roots);

		assertArrayEquals(first.manifest().get(0).sha256(), second.manifest().get(0).sha256());
	}

	@Test
	void aFileWhoseSizeChangedIsHashedAgain() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path file = roots.root(1).base().resolve("a.jar");
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		var cache = new ManifestHashCache();
		var hashes = new AtomicInteger();
		new ManifestBuilder(counting(hashes), cache).build(roots);
		int first = hashes.get();

		Fixtures.write(roots.root(1).base(), "a.jar", "aaaa");
		new ManifestBuilder(counting(hashes), cache).build(roots);

		assertEquals(first + 1, hashes.get());
		assertEquals(4L, java.nio.file.Files.size(file));
	}

	@Test
	void aFileWhoseModificationTimeChangedIsHashedAgain() throws Exception {
		SelectedRoots roots = Fixtures.roots(temp);
		Path file = roots.root(1).base().resolve("a.jar");
		Fixtures.write(roots.root(1).base(), "a.jar", "aaa");
		var cache = new ManifestHashCache();
		var hashes = new AtomicInteger();
		new ManifestBuilder(counting(hashes), cache).build(roots);
		int first = hashes.get();

		java.nio.file.Files.setLastModifiedTime(file,
			java.nio.file.attribute.FileTime.fromMillis(java.nio.file.Files.getLastModifiedTime(file).toMillis() + 5000L));
		new ManifestBuilder(counting(hashes), cache).build(roots);

		assertEquals(first + 1, hashes.get());
	}

	@Test
	void aCacheThatReachesItsLimitDropsWhatItRemembered() {
		var cache = new ManifestHashCache();
		for (int index = 0; index < ManifestHashCache.MAX_ENTRIES; index++) {
			cache.remember(Path.of("/f" + index), 1L, 1L, new byte[32]);
		}

		cache.remember(Path.of("/one-more"), 1L, 1L, new byte[32]);

		assertEquals(1, cache.size());
	}

	private static ManifestBuilder.FileHasher counting(AtomicInteger hashes) {
		return (file, size) -> {
			hashes.incrementAndGet();
			return ManifestBuilder.digest().digest(java.nio.file.Files.readAllBytes(file));
		};
	}
}
