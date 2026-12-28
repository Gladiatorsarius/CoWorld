package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.NeighborUpdateBoundary;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The empty-at-boundary invariant adapter.md intends for neighbor updates, checked at the real level tail.
 *
 * <p>adapter.md enables accessor category 8 only if a test shows the queue can be non-empty at the completed boundary,
 * and until now nothing asserted it, so that gate could never fire. This is the assertion: at the level tail the two
 * queue collections are empty and the native chain count is zero. A non-empty queue here means site 8 has to be
 * implemented, which is exactly the decision the doc wants a test to make.
 */
public final class NeighborUpdateBoundaryGameTest {
	@GameTest
	public void theNeighborUpdateQueueIsEmptyAtTheLevelTail(GameTestHelper helper) {
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!"not run".equals(result.get())) return;
			try {
				NeighborUpdateBoundary.requireEmpty(level);
				var counts = NeighborUpdateBoundary.counts(level);
				result.set("empty: stack=" + counts.stack() + " addedThisLayer=" + counts.addedThisLayer()
					+ " count=" + counts.count());
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(result.get().startsWith("empty:"), "neighbor update boundary: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void theBoundaryCheckReadsTheLiveUpdater(GameTestHelper helper) {
		var level = helper.getLevel();
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_LEVEL_TICK.register(fired -> {
			if (!"not run".equals(result.get()) || fired != level) return;
			try {
				var counts = NeighborUpdateBoundary.counts(fired);
				result.set("read: stack=" + counts.stack() + " addedThisLayer=" + counts.addedThisLayer()
					+ " count=" + counts.count());
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(result.get().startsWith("read:"),
				"the neighbor update check could not read the live updater: " + result.get());
			helper.succeed();
		});
	}
}
