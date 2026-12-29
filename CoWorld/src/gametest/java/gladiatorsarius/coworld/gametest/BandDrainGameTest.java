package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

/**
 * In-game proof of the capture drain on a real neighbourhood: every boundary the driver takes from its queue is
 * either read on both sides or on neither, and the queue drains.
 *
 * <p>This is the invariant the claim path needs. A boundary left with one side read never becomes {@code RESOLVED},
 * and every component that touches it stays unresolved, which is what the end-to-end chain hit: rounds that sampled
 * no unit at all while every seed was tracked. The per-tick budget is what used to break it, so the fixture is a ring
 * large enough that the budget runs out between the two sides of a boundary at least once.
 *
 * <p>The assertion is deliberately about sides read, not about status: a band whose blocks the vanilla rules cannot
 * interpret is a legitimate refusal in any world, and this test must not fail for the terrain it happens to get.
 */
public final class BandDrainGameTest {
	/** A ring this wide queues more boundaries than one tick's capture budget can finish. */
	private static final int RING = 2;

	@GameTest
	public void everyBoundaryTheQueueGivesUpIsReadOnBothSidesOrNeither(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		var rules = VanillaRuleRegistry.vanilla();
		// The production gate hashes the run directory's mods root, which a game-test run does not have, so the test
		// binds the same vanilla rule set to a fixed identity instead of going through it.
		var topology = new BorderTopology(rules.registry("26.3", "gametest"));
		var driver = new BorderBandCaptureDriver(topology, rules);
		String dimension = helper.getLevel().dimension().identifier().toString();
		var origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
		var centre = new Chunk(origin.getX() >> 4, origin.getZ() >> 4);

		var boundaries = new java.util.ArrayList<Boundary>();
		var seen = new java.util.HashSet<Boundary>();
		for (int x = centre.x() - RING; x <= centre.x() + RING; x++) {
			for (int z = centre.z() - RING; z <= centre.z() + RING; z++) {
				// A band can only be captured from a resident chunk, so load the whole ring before observing it.
				helper.getLevel().getChunk(x, z);
				driver.observe(dimension, helper.getLevel().getMinY(), helper.getLevel().getHeight(),
					new Chunk(x, z));
			}
		}
		for (int x = centre.x() - RING; x <= centre.x() + RING; x++) {
			for (int z = centre.z() - RING; z <= centre.z() + RING; z++) {
				for (var boundary : Boundary.around(new Chunk(x, z))) {
					if (seen.add(boundary)) {
						boundaries.add(boundary);
					}
				}
			}
		}

		for (int tick = 0; tick < 4000 && driver.queued() > 0; tick++) {
			driver.tick(server);
		}

		helper.assertTrue(driver.queued() == 0, "the capture queue drained, still queued " + driver.queued());
		var halfRead = new java.util.ArrayList<Boundary>();
		for (var boundary : boundaries) {
			boolean first = topology.summary(dimension, boundary, boundary.first()) != null;
			boolean second = topology.summary(dimension, boundary, boundary.second()) != null;
			if (first != second) {
				halfRead.add(boundary);
			}
		}
		helper.assertTrue(halfRead.isEmpty(),
			"a boundary the queue gave up on was read on one side only, so its component can never resolve: "
				+ halfRead);
		helper.succeed();
	}
}
