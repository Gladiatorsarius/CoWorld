package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.FIRST;
import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.SECOND;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CacheEvictionFlowTest {
	private static final SyncIdentity SIBLING = new SyncIdentity(FIRST.serverId(),
		UUID.fromString("00000000-0000-4000-8000-000000000003"));
	private static final SyncIdentity THIRD = new SyncIdentity(
		UUID.fromString("00000000-0000-4000-8000-000000000009"), SECOND.worldId());
	private static final long CAPACITY = 1000;
	private static final long STORED = 300;
	private static final long INDEX_BYTES = 16;

	@TempDir Path temp;
	private Path root;
	private SyncAllowance allowance;
	private CacheUseIndex uses;
	private CachePins pins;
	private CacheEvictionGuard guard;
	private CacheEvictionFlow flow;

	@BeforeEach
	void setUp() throws IOException, SyncFailure {
		root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		allowance = new SyncAllowance(CAPACITY, STORED);
		uses = new CacheUseIndex(root);
		uses.initialize(allowance);
		pins = new CachePins();
		guard = new CacheEvictionGuard(root, uses, pins);
		flow = new CacheEvictionFlow(root, guard, allowance, pins);
	}

	@Test
	void evictsTheOldestUnpinnedCacheAndCreditsItsConfirmedBytes() throws IOException, SyncFailure {
		Path oldest = cache(FIRST);
		write(oldest.resolve("revisions/rev/mods/a.jar"), 100);
		write(oldest.resolve("revisions/rev/manifest"), 40);
		write(cache(SECOND).resolve("revisions/rev/manifest"), 40);
		uses.recordUse(SECOND, allowance);

		var result = flow.evictFor(700);

		assertEquals(140, result.reclaimedBytes());
		assertEquals(140, result.creditedBytes());
		assertEquals(1, result.removedDirectories());
		assertEquals(STORED + INDEX_BYTES + 40 - 140, allowance.committed());
		assertFalse(Files.exists(path(FIRST)));
		assertTrue(Files.isDirectory(path(FIRST).getParent()));
		assertTrue(Files.exists(path(SECOND).resolve("revisions/rev/manifest")));
	}

	@Test
	void creditsOnlyTheBytesInACountedStore() throws IOException, SyncFailure {
		Path world = cache(FIRST);
		write(world.resolve("revisions/rev/a.jar"), 100);
		write(world.resolve("manifest"), 40);

		var result = flow.evictFor(700);

		assertEquals(140, result.reclaimedBytes());
		assertEquals(100, result.creditedBytes());
		assertEquals(STORED + INDEX_BYTES - 100, allowance.committed());
		assertFalse(Files.exists(root.resolve(FIRST.serverId().toString())));
		assertEquals(1L, uses.recordUse(SECOND, allowance));
	}

	@Test
	void keepsTheUseIndexChargeAfterEvictingTheLastCache() throws IOException, SyncFailure {
		Path world = cache(FIRST);
		write(world.resolve("revisions/rev/a.jar"), 140);
		write(world.resolve("manifest"), 40);
		var smaller = new SyncAllowance(500, INDEX_BYTES + 140);
		var smallerFlow = new CacheEvictionFlow(root, guard, smaller, pins);

		var result = smallerFlow.evictFor(600);

		assertEquals(140, result.creditedBytes());
		assertEquals(INDEX_BYTES, smaller.committed());
		assertEquals(1L, uses.recordUse(SECOND, smaller));
	}

	@Test
	void keepsTheServerDirectoryThatStillHoldsAnotherWorld() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);
		write(cache(SIBLING).resolve("revisions/rev/manifest"), 60);

		var result = flow.evictFor(700);

		assertEquals(140, result.reclaimedBytes());
		assertFalse(Files.exists(path(FIRST)));
		assertTrue(Files.isDirectory(path(FIRST).getParent()));
		assertTrue(Files.exists(path(SIBLING).resolve("revisions/rev/manifest")));
	}

	@Test
	void refusesToEvictAPinnedCache() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);
		write(cache(SECOND).resolve("revisions/rev/manifest"), 140);

		try (var pin = pins.acquire(cache(FIRST))) {
			var result = flow.evictFor(700);

			assertEquals(140, result.reclaimedBytes());
			assertTrue(pin.isOpen());
			assertTrue(Files.exists(path(FIRST).resolve("revisions/rev/manifest")));
			assertFalse(Files.exists(path(SECOND)));
		}
	}

	@Test
	void doesNotEvictWhenTheAllowanceAlreadyCoversTheRequest() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);
		long required = allowance.remaining();

		var result = flow.evictFor(required);

		assertEquals(new CacheEvictionFlow.Result(0, 0, 0), result);
		assertEquals(STORED + INDEX_BYTES, allowance.committed());
		assertTrue(Files.exists(path(FIRST).resolve("revisions/rev/manifest")));
	}

	@Test
	void stopsWhenEveryCacheIsPinned() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);

		try (var pin = pins.acquire(cache(FIRST))) {
			var result = flow.evictFor(900);

			assertEquals(new CacheEvictionFlow.Result(0, 0, 0), result);
			assertEquals(STORED + INDEX_BYTES, allowance.committed());
			assertTrue(Files.exists(path(FIRST).resolve("revisions/rev/manifest")));
		}
	}

	@Test
	void neverCreditsMoreThanTheLedgerCounts() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);
		var smaller = new SyncAllowance(500, INDEX_BYTES);
		var smallerFlow = new CacheEvictionFlow(root, guard, smaller, pins);

		var result = smallerFlow.evictFor(600);

		assertEquals(140, result.reclaimedBytes());
		assertEquals(INDEX_BYTES, result.creditedBytes());
		assertEquals(0, smaller.committed());
		assertEquals(STORED + INDEX_BYTES, allowance.committed());
	}

	@Test
	void evictsSeveralCachesUntilTheRequestFits() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);
		write(cache(SECOND).resolve("revisions/rev/manifest"), 140);
		write(cache(THIRD).resolve("revisions/rev/manifest"), 140);

		var result = flow.evictFor(900);

		assertEquals(280, result.reclaimedBytes());
		assertEquals(280, result.creditedBytes());
		assertEquals(2, result.removedDirectories());
		assertFalse(Files.exists(path(FIRST)));
		assertFalse(Files.exists(path(SECOND)));
		assertTrue(Files.exists(path(THIRD).resolve("revisions/rev/manifest")));
	}

	@Test
	void countsEveryFileOfAWholeCacheLayout() throws IOException {
		Path world = cache(FIRST);
		write(world.resolve("mods/a.jar"), 100);
		write(world.resolve("mods/nested/d.jar"), 5);
		write(world.resolve("config/b.toml"), 20);
		write(world.resolve("versions/v.json"), 10);
		write(world.resolve("libraries/c.jar"), 30);
		write(world.resolve("world/level.dat"), 40);
		write(world.resolve("manifest"), 10);
		write(world.resolve("revisions/rev/x.jar"), 30);
		write(cache(SECOND).resolve("revisions/rev/manifest"), 40);

		var result = flow.evictFor(700);

		assertEquals(245, result.reclaimedBytes());
		assertEquals(30, result.creditedBytes());
		assertFalse(Files.exists(path(FIRST)));
		assertTrue(Files.isDirectory(path(FIRST).getParent()));
		assertTrue(Files.exists(path(SECOND).resolve("revisions/rev/manifest")));
	}

	@Test
	void removesAnEmptyCacheDirectoryAndContinuesToTheNext() throws IOException {
		Files.createDirectories(cache(FIRST));
		write(cache(SECOND).resolve("revisions/rev/manifest"), 140);

		var result = flow.evictFor(700);

		assertEquals(140, result.reclaimedBytes());
		assertEquals(2, result.removedDirectories());
		assertFalse(Files.exists(path(FIRST)));
		assertFalse(Files.exists(path(SECOND)));
	}

	@Test
	void refusesASymlinkWithoutFollowingItAndCreditsNothing() throws IOException {
		Path outside = Files.createDirectories(temp.toRealPath().resolve("outside"));
		write(outside.resolve("keep.txt"), 50);
		Path world = cache(FIRST);
		Files.createSymbolicLink(world.resolve("link"), outside);

		assertThrows(IOException.class, () -> flow.evictFor(900));

		assertEquals(STORED + INDEX_BYTES, allowance.committed());
		assertTrue(Files.isSymbolicLink(world.resolve("link")));
		assertTrue(Files.exists(outside.resolve("keep.txt")));
	}

	@Test
	void boundsTheCreditWhenAnUnsupportedEntryStopsTheDelete() throws IOException {
		Path outside = Files.createDirectories(temp.toRealPath().resolve("outside"));
		Path world = cache(FIRST);
		write(world.resolve("revisions/rev/a.jar"), 100);
		Files.createSymbolicLink(world.resolve("link"), outside);

		assertThrows(IOException.class, () -> flow.evictFor(900));

		// Directory iteration order is unspecified, so assert the invariant: whichever entry the pass
		// reached first, the credit stays inside the counted bytes and above the index charge.
		boolean countedDeleted = !Files.exists(world.resolve("revisions/rev/a.jar"));
		assertTrue(allowance.committed() >= INDEX_BYTES);
		assertTrue(allowance.committed() <= STORED + INDEX_BYTES);
		assertTrue(!countedDeleted || allowance.committed() < STORED + INDEX_BYTES);
		assertTrue(Files.isSymbolicLink(world.resolve("link")));
		assertTrue(Files.isDirectory(outside));
	}

	@Test
	void failsClosedWhenLastUseMetadataCannotBeRead() throws IOException {
		write(cache(FIRST).resolve("revisions/rev/manifest"), 140);
		Files.writeString(root.resolve(CacheUseIndex.FILE), "invalid");

		assertThrows(IOException.class, () -> flow.evictFor(900));

		assertEquals(STORED + INDEX_BYTES, allowance.committed());
		assertTrue(Files.exists(path(FIRST).resolve("revisions/rev/manifest")));
	}

	private Path path(SyncIdentity identity) {
		return root.resolve(identity.serverId().toString()).resolve(identity.worldId().toString());
	}

	private Path cache(SyncIdentity identity) throws IOException {
		return Files.createDirectories(path(identity));
	}

	private static void write(Path file, int bytes) throws IOException {
		Files.createDirectories(file.getParent());
		Files.write(file, new byte[bytes]);
	}
}
