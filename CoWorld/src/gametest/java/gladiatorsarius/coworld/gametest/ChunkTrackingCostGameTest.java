package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import gladiatorsarius.coworld.server.sync.ServerChunkTracking;
import gladiatorsarius.coworld.server.sync.ServerChunkVersions;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

import java.util.UUID;

/**
 * What one tracked chunk costs per tick now that change detection is marks, measured against the old capture path.
 *
 * <p>The first attempt captured a tracked chunk every tick: 35.7 ms per tracked chunk per tick on #230's gametest log,
 * about 70% of a tick. The marks path does no capture at all; it consumes per-family marks and moves a version. This
 * measures that path on a live server thread so the patch can state a measured before and after rather than a claim.
 * The capture itself still happens once per snapshot actually sent, which is the sender's cost and is measured there.
 */
public final class ChunkTrackingCostGameTest {
	private static final int ITERATIONS = 10_000;

	@GameTest
	public void aQuietTrackedChunkCostsNoCapture(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(0, 1, 0));
		var chunk = new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(),
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
		var session = new UUID(0L, 4711L);
		var marks = new ServerChunkMarks();
		var tracking = new ServerChunkTracking(new ServerChunkVersions(), marks, 8);
		helper.assertTrue(tracking.track(chunk, session, helper.getLevel().getGameTime()),
			"the chunk could not be tracked");

		long started = System.nanoTime();
		int unchanged = 0;
		for (int iteration = 0; iteration < ITERATIONS; iteration++) {
			if (tracking.tick(chunk, helper.getLevel().getGameTime() + 1L + iteration) == ServerChunkTracking.Outcome.UNCHANGED) {
				unchanged++;
			}
		}
		long quiet = System.nanoTime() - started;

		started = System.nanoTime();
		int changed = 0;
		for (int iteration = 0; iteration < ITERATIONS; iteration++) {
			marks.mark(chunk, ServerChunkMarks.Family.BLOCK);
			if (tracking.tick(chunk, helper.getLevel().getGameTime() + 1_000_000L + iteration) == ServerChunkTracking.Outcome.CHANGED) {
				changed++;
			}
		}
		long marked = System.nanoTime() - started;

		helper.assertTrue(unchanged == ITERATIONS, "a quiet tick reported a change " + (ITERATIONS - unchanged) + " times");
		helper.assertTrue(changed == ITERATIONS, "a marked tick missed a change " + (ITERATIONS - changed) + " times");
		String result = String.format(
			"quiet tracked chunk %d ns/tick, marked tracked chunk %d ns/tick, average over %d iterations each "
				+ "(capture path it replaces: 35.7 ms/tick per chunk, #230 gametest log)",
			quiet / ITERATIONS, marked / ITERATIONS, ITERATIONS);
		gladiatorsarius.coworld.client.log.CoWorldLog.info("[gametest] tracked chunk cost per tick: {}", result);
		helper.succeed();
	}
}
