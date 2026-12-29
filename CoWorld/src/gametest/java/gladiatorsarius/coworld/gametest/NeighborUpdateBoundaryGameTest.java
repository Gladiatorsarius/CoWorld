package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.NeighborUpdateBoundary;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.concurrent.atomic.AtomicReference;

/**
 * The empty-at-boundary invariant adapter.md intends for neighbor updates, checked at the real level tail.
 *
 * <p>adapter.md enables accessor category 8 only if a test shows the queue can be non-empty at the completed boundary,
 * and until now nothing asserted it, so that gate could never fire. This is the assertion: at the level tail the two
 * queue collections are empty and the native chain count is zero. A non-empty queue here means site 8 has to be
 * implemented, which is exactly the decision the doc wants a test to make. The read of the live updater is part of
 * this check rather than a smoke test of its own: a read that cannot reach the updater fails here.
 */
public final class NeighborUpdateBoundaryGameTest {
	@GameTest
	public void theNeighborUpdateQueueIsEmptyAtTheLevelTail(GameTestHelper helper) {
		var outcome = new AtomicReference<String>("not run");
		ServerTickEvents.END_LEVEL_TICK.register(fired -> {
			if (!"not run".equals(outcome.get()) || fired != helper.getLevel()) return;
			try {
				NeighborUpdateBoundary.requireEmpty(fired);
				var counts = NeighborUpdateBoundary.counts(fired);
				outcome.set("ok: stack=" + counts.stack() + " addedThisLayer=" + counts.addedThisLayer()
					+ " count=" + counts.count());
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue(outcome.get().startsWith("ok:"), "neighbor update boundary: " + outcome.get());
			helper.succeed();
		});
	}
}
