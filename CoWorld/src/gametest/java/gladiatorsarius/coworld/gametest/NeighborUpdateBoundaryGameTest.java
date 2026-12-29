package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.NeighborUpdateBoundary;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Site 8 at the real level tail: the neighbor-update queue is empty there, and a capture reads it and accepts.
 *
 * <p>On 26.3 the property cannot fail: a cascade is pushed and drained inside the same tick and the chain count returns
 * to zero as the outermost cascade unwinds, so the queue only holds state while a cascade runs. The first test asserts
 * it as a canary for a version bump that changed that, which is the signal to define an encoding for site 8. The second
 * test proves the production capture path reads the same queue: the guard sits in
 * {@code ChunkSnapshotCapture.captureAtTickTail}, so a live root is only written while the read answers empty.
 */
public final class NeighborUpdateBoundaryGameTest {
	@GameTest
	public void theNeighborUpdateQueueIsEmptyAtTheLevelTail(GameTestHelper helper) {
		GameTestCapture.onceAtServerTail(helper, "neighbor update boundary", level -> {
			NeighborUpdateBoundary.requireEmpty(level);
			return "ok";
		});
	}

	@GameTest(maxTicks = 40)
	public void theCaptureAcceptsTheEmptyQueueAtTheLevelTail(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "capture past the neighbor update guard", level -> {
			var counts = NeighborUpdateBoundary.counts(level);
			if (!counts.empty()) {
				return "the queue was not empty at the tail: stack=" + counts.stack() + " addedThisLayer="
					+ counts.addedThisLayer() + " count=" + counts.count();
			}
			GameTestCapture.rootAt(level, GameTestCapture.chunkOf(target));
			return "ok";
		});
	}
}
