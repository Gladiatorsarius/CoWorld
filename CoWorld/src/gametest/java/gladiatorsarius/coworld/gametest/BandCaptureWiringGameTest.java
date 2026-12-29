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
 * <p>The counters name which link is missing when this fails: nothing observed is a chunk-load handler that never
 * reached the driver, observed but nothing queued is tracking that never pairs two sides of a boundary, and queued
 * but nothing captured is a driver that never ticked.
 */
public final class BandCaptureWiringGameTest {
	/** Enough ticks for the driver's four-captures-a-tick budget to work through a small ring. */
	private static final int DRAIN_TICKS = 200;
	private static final int RING = 1;

	@GameTest
	public void theServersOwnDriverObservesAndCapturesTheChunksItLoads(GameTestHelper helper) {
		var driver = CoWorldServer.bandCapture();
		helper.assertTrue(driver != null,
			"the server built no band capture driver, so nothing can ever resolve and no claim can be ranked");
		var before = driver.stats();
		var origin = helper.absolutePos(BlockPos.ZERO);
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
			helper.assertTrue(after.observed() > before.observed(),
				"the server's chunk-load handler never reached the capture driver: observed " + before.observed()
					+ " -> " + after.observed() + " after loading " + ((2 * RING + 1) * (2 * RING + 1)) + " chunks");
			helper.assertTrue(after.queued() > before.queued(),
				"chunks were tracked but no boundary was ever queued, so no two sides were ever tracked together:"
					+ " queued " + before.queued() + " -> " + after.queued());
			helper.assertTrue(after.captured() > before.captured(),
				"boundaries were queued but the server never read a band: the driver's tick did not run: captured "
					+ before.captured() + " -> " + after.captured() + ", ticks " + after.ticks());
			helper.assertTrue(driver.queued() == 0,
				"the queue did not drain in " + DRAIN_TICKS + " ticks, still queued " + driver.queued());
			helper.succeed();
		});
	}
}
