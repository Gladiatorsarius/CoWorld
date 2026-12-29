package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.sync.CacheEvictionFlow;
import gladiatorsarius.coworld.common.sync.CacheEvictionGuard;
import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CacheUseIndex;
import gladiatorsarius.coworld.common.sync.SyncAllowance;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Cache eviction of {@code docs/sync.md} on the filesystem the game runs on: whole unpinned server/world directories,
 * oldest use first, and the bytes the ledger credits afterwards.
 *
 * <p>The production cache worker is the flow, the guard, the use index and the pin registry together, so the test
 * builds all four over a cache root in the JVM's temporary directory. That is what makes it a game test rather than the
 * unit test: the guard's directory handles and the index's atomic replace are the real provider's.
 */
public final class SyncCacheEvictionGameTest {
	private static final SyncIdentity OLDEST = new SyncIdentity(
		UUID.fromString("00000000-0000-4000-8000-000000000011"),
		UUID.fromString("00000000-0000-4000-8000-000000000012"));
	private static final SyncIdentity NEWER = new SyncIdentity(
		UUID.fromString("00000000-0000-4000-8000-000000000013"),
		UUID.fromString("00000000-0000-4000-8000-000000000014"));
	private static final long CAPACITY = 1000;
	private static final long ALREADY_COMMITTED = 300;

	@GameTest(maxTicks = 100)
	public void theOldestUnpinnedCacheDirectoryIsEvictedWholeAndCredited(GameTestHelper helper) {
		try {
			Cache cache = cache("coworld-eviction-oldest");
			write(cache.uses.directory(OLDEST).resolve("revisions/rev/mods/a.jar"), 100);
			write(cache.uses.directory(OLDEST).resolve("revisions/rev/manifest"), 40);
			write(cache.uses.directory(NEWER).resolve("revisions/rev/manifest"), 40);
			cache.uses.recordUse(NEWER, cache.allowance);
			long committedBefore = cache.allowance.committed();

			CacheEvictionFlow.Result result = cache.flow.evictFor(700);

			helper.assertTrue(result.removedDirectories() == 1,
				"one whole directory was expected to go, " + result.removedDirectories() + " did");
			helper.assertTrue(result.creditedBytes() == 140,
				"the ledger credits " + result.creditedBytes() + " bytes for a 140-byte directory");
			helper.assertTrue(cache.allowance.committed() == committedBefore - 140,
				"the ledger moved from " + committedBefore + " to " + cache.allowance.committed()
					+ " for 140 credited bytes");
			helper.assertTrue(!Files.exists(cache.uses.directory(OLDEST)),
				"the oldest cache directory survived eviction");
			helper.assertTrue(!Files.exists(cache.uses.directory(OLDEST).getParent()),
				"the server directory of the evicted world survived");
			helper.assertTrue(Files.isRegularFile(cache.uses.directory(NEWER).resolve("revisions/rev/manifest")),
				"eviction removed the cache that was used most recently");
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("the oldest cache directory was not evicted as stated: " + failure);
		}
	}

	@GameTest(maxTicks = 100)
	public void aPinnedCacheDirectoryIsNeverEvicted(GameTestHelper helper) {
		try {
			Cache cache = cache("coworld-eviction-pinned");
			write(cache.uses.directory(OLDEST).resolve("revisions/rev/manifest"), 140);
			write(cache.uses.directory(NEWER).resolve("revisions/rev/manifest"), 140);

			try (CachePins.Pin pin = cache.pins.acquire(cache.uses.directory(OLDEST))) {
				CacheEvictionFlow.Result result = cache.flow.evictFor(700);

				helper.assertTrue(cache.pins.isPinned(cache.uses.directory(OLDEST)),
					"the pin was released during eviction");
				helper.assertTrue(Files.isRegularFile(cache.uses.directory(OLDEST).resolve("revisions/rev/manifest")),
					"eviction removed a cache directory this server holds pinned");
				helper.assertTrue(!Files.exists(cache.uses.directory(NEWER)),
					"eviction stopped instead of taking the unpinned cache");
				helper.assertTrue(result.removedDirectories() == 1,
					"one directory was expected to go, " + result.removedDirectories() + " did");
			}
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("a pinned cache directory was not spared: " + failure);
		}
	}

	private static Cache cache(String name) throws IOException, gladiatorsarius.coworld.common.sync.SyncFailure {
		Path temp = Files.createTempDirectory(name);
		Path root = Files.createDirectory(temp.resolve("cache"));
		SyncAllowance allowance = new SyncAllowance(CAPACITY, ALREADY_COMMITTED);
		CacheUseIndex uses = new CacheUseIndex(root);
		uses.initialize(allowance);
		CachePins pins = new CachePins();
		CacheEvictionGuard guard = new CacheEvictionGuard(root, uses, pins);
		return new Cache(new CacheEvictionFlow(root, guard, allowance, pins), allowance, uses, pins);
	}

	private record Cache(CacheEvictionFlow flow, SyncAllowance allowance, CacheUseIndex uses, CachePins pins) {
	}

	private static void write(Path file, int bytes) throws IOException {
		Files.createDirectories(file.getParent());
		Files.write(file, new byte[bytes]);
	}
}
