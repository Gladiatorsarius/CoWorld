package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.CoWorldServer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * In-game proof of the band capture's production wiring: the chunks a real server loads are observed and ticked by
 * the server's own handlers, and a band is actually read.
 *
 * <p>This exists because the end-to-end chain reached claim rounds over 625 tracked chunks with no capture at all:
 * no "bands captured", no "band capture refused", no "band evaluated" line in a full debug server log. A capture that
 * is never attempted writes nothing, so the failure has to be pinned on the wiring rather than on a driver a test
 * ticks by hand. Here the driver is the server's own {@link CoWorldServer#bandCapture()}: this test only loads chunks
 * and waits for ticks, and every observation and every capture below is the production handler's.
 *
 * <p>A player stands in the square because tracking is bounded to the claim square: a loaded chunk outside every
 * player's square is tracked by nobody, and this test would prove nothing about the handler by loading one.
 *
 * <p>The counters name which link is missing when this fails: nothing observed is a chunk-load handler that never
 * reached the driver, observed but nothing queued is tracking that never pairs two sides of a boundary, and queued
 * but nothing captured is a driver that never ticked.
 */
public final class BandCaptureWiringGameTest {
	/** Enough ticks for the driver's four-captures-a-tick budget to work through a small ring. */
	private static final int DRAIN_TICKS = 200;
	/** The wait plus the framework's own setup, because a game test that outlives its budget fails without a verdict. */
	private static final int MAX_TICKS = DRAIN_TICKS + 100;
	private static final int RING = 1;

	@GameTest(maxTicks = MAX_TICKS)
	public void theServersOwnDriverObservesAndCapturesTheChunksItLoads(GameTestHelper helper) {
		var driver = CoWorldServer.bandCapture();
		helper.assertTrue(driver != null,
			"the server built no band capture driver, so nothing can ever resolve and no claim can be ranked");
		var before = driver.stats();
		var origin = helper.absolutePos(BlockPos.ZERO);
		// Tracking is bounded to the claim square a player stands in, so the wiring is proven the way production
		// reaches it: a player stands in the square, and the server's own chunk-load handler observes what loads there.
		var player = helper.makeMockServerPlayerInLevel();
		player.moveTo(origin.getX() + 0.5, origin.getY() + 0.5, origin.getZ() + 0.5, 0.0f, 0.0f);
		helper.assertTrue(player.chunkPosition().x() == (origin.getX() >> 4)
				&& player.chunkPosition().z() == (origin.getZ() >> 4),
			"the standing player is not in the square this test loads, so nothing here is tracked: player="
				+ player.chunkPosition() + " origin chunk=" + (origin.getX() >> 4) + "," + (origin.getZ() >> 4));
		int centreX = origin.getX() >> 4;
		int centreZ = origin.getZ() >> 4;
		for (int x = centreX - RING; x <= centreX + RING; x++) {
			for (int z = centreZ - RING; z <= centreZ + RING; z++) {
				// Loading a chunk is the only thing this test does: the server's own CHUNK_LOAD handler observes it.
				helper.getLevel().getChunk(x, z);
			}
		}

		helper.runAfterDelay(DRAIN_TICKS, () -> {
			var after = driver.stats();
			// Absolute, not a delta: the test level's own chunks may have been observed before this test ran, and the
			// wiring is what this proves, not which chunk load happened first. Every message carries the counters, so a
			// red run names the link that never happened: observed is the chunk-load handler reaching the driver,
			// queued is markDirty pairing two tracked sides, captured is the server's tick reading a band at all.
			helper.assertTrue(after.observed() > 0,
				"no chunk ever reached the capture driver, so nothing can resolve: before=" + before
					+ " after=" + after);
			helper.assertTrue(after.queued() > 0,
				"chunks were tracked but no boundary was ever queued, so no two sides were tracked together: before="
					+ before + " after=" + after);
			helper.assertTrue(after.captured() > 0,
				"boundaries were queued but the server never read a band, so its capture tick never ran: before="
					+ before + " after=" + after);
			helper.succeed();
		});
	}
}
