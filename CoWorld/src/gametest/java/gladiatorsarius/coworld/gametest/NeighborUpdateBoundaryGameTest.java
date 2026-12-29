package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.NeighborUpdateBoundary;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The empty-at-boundary invariant adapter.md intends for neighbor updates, checked at the real level tail.
 *
 * <p>On 26.3 the property cannot fail: a cascade is pushed and drained inside the same tick and the chain count returns
 * to zero as the outermost cascade unwinds, so the queue only holds state while a cascade runs. The test asserts it as
 * a canary for a version bump that changed that, which is the signal to define an encoding for site 8. The read of the
 * live updater is part of the check rather than a smoke test of its own: a read that cannot reach it fails here.
 */
public final class NeighborUpdateBoundaryGameTest {
	@GameTest
	public void theNeighborUpdateQueueIsEmptyAtTheLevelTail(GameTestHelper helper) {
		var outcome = new AtomicReference<String>("not run");
		// A timed-out test keeps its listener registered, so the listener stops for good once the assertion has run.
		var finished = new AtomicBoolean();
		ServerTickEvents.END_LEVEL_TICK.register(fired -> {
			if (finished.get() || !"not run".equals(outcome.get()) || fired != helper.getLevel()) return;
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
			finished.set(true);
			helper.assertTrue(outcome.get().startsWith("ok:"), "neighbor update boundary: " + outcome.get());
			helper.succeed();
		});
	}
}
