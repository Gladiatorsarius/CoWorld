package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import gladiatorsarius.coworld.server.redstone.capture.BorderBandCaptureDriver;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;

/**
 * A band that holds a block entity with no collision box must be read, not crash the tick.
 *
 * <p>A standing sign has a block entity and an empty collision shape, and asking that shape for its bounds throws.
 * The capture runs at the completed tick tail, so before the guard in {@code VanillaBandFacts.blockEntity} the
 * exception reached the server tick and took the whole server down on the tick the band was captured. This test
 * drives the live capture over a seam that holds a sign and asserts the band carries the empty shape token.
 */
public final class BandCaptureEmptyShapeGameTest {
	/** Above the terrain the fixture builds on, so nothing natural reaches into the seam columns. */
	private static final int FIXTURE_Y = 200;

	@GameTest
	public void aBandHoldingASignIsCapturedInsteadOfCrashingTheTick(GameTestHelper helper) {
		var rules = VanillaRuleRegistry.vanilla();
		DependencyRuleRegistry registry = rules.registry("26.3", "gametest");
		var topology = new BorderTopology(registry);
		var driver = new BorderBandCaptureDriver(topology, rules);
		MinecraftServer server = helper.getLevel().getServer();
		String dimension = helper.getLevel().dimension().identifier().toString();
		int minY = helper.getLevel().getMinY();
		int height = helper.getLevel().getHeight();

		// The test's own structure origin, so two tests never share a column. Only the two sides of the boundary
		// are tracked, which is all a capture of that boundary needs. The fixture assumes the origin is not the last
		// column of a chunk: if it landed at local x=15 the framework's own structure block would sit in the first
		// chunk's band, and the assertion below would read the framework's cell instead of the sign.
		var origin = helper.absolutePos(BlockPos.ZERO);
		var first = new Chunk(Math.floorDiv(origin.getX(), 16), Math.floorDiv(origin.getZ(), 16));
		var second = new Chunk(first.x() + 1, first.z());
		var boundary = new Boundary(first, second);
		for (var chunk : new Chunk[]{first, second}) {
			helper.getLevel().getChunk(chunk.x(), chunk.z());
			driver.observe(dimension, minY, height, chunk);
		}

		// A sign in the seam strip of the second chunk, which is inside the band that side captures.
		var seam = new BlockPos(second.x() * 16, FIXTURE_Y, origin.getZ());
		helper.getLevel().setBlockAndUpdate(seam.below(), Blocks.STONE.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(seam, Blocks.OAK_SIGN.defaultBlockState());

		// A capture can be refused on a chunk the level has not finished preparing, and a refused boundary is dropped
		// until something marks it again, so mark and capture a few times before judging.
		for (int attempt = 0; attempt < 3; attempt++) {
			for (int pass = 0; pass < 64 && driver.queued() > 0; pass++) {
				driver.tick(server);
			}
			if (topology.summary(dimension, boundary, first) != null
				&& topology.summary(dimension, boundary, second) != null) {
				break;
			}
			driver.markDirty(dimension, boundary);
		}

		// The queue draining alone would also pass on a refusal, so the two summary reads below carry this test.
		helper.assertTrue(driver.queued() == 0,
			"the capture must drain the boundary it was given, still queued " + driver.queued());
		helper.assertTrue(topology.summary(dimension, boundary, first) != null,
			"the first chunk's band must be read");
		var held = topology.summary(dimension, boundary, second);
		helper.assertTrue(held != null, "the second chunk's band, which holds the sign, must be read instead of throwing");
		var cell = new Position(seam.getX(), seam.getY(), seam.getZ());
		var shape = held.facts().blockEntities().get(cell);
		helper.assertTrue(shape != null, "the sign's block entity must be part of the captured band at " + cell);
		helper.assertTrue(BandFacts.BlockEntityShape.EMPTY_TOKEN.equals(shape.shape()),
			"an empty collision shape must be the token empty, got " + shape.shape());

		// Leave the column as it was found, so nothing this test built reaches a later test's band.
		helper.getLevel().setBlockAndUpdate(seam, Blocks.AIR.defaultBlockState());
		helper.getLevel().setBlockAndUpdate(seam.below(), Blocks.AIR.defaultBlockState());
		helper.succeed();
	}
}
