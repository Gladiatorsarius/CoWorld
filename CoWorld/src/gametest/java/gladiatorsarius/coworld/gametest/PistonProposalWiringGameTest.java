package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;

import java.util.concurrent.atomic.AtomicReference;

/**
 * A resolved piston move reaches the band families with a proven footprint.
 *
 * <p>docs/redstone.md keeps the piston move family out of the band-summary rules: it needs the resolved proposal beside
 * the two bands, so the mixin hands the adapter the proposal the game just resolved and the proven footprint is what
 * the families read. This drives the real path on a live level: a piston in its chunk's last column pushes east, so the
 * move's base and head sit on opposite sides of one boundary, and the footprint that reaches the hold has to name that
 * boundary. A resolver that produces no footprint leaves the hold without one, which is the fail-closed answer.
 */
public final class PistonProposalWiringGameTest {
	@GameTest
	public void aResolvedPistonMoveHandsTheBandsAProvenFootprint(GameTestHelper helper) {
		var level = helper.getLevel();
		var target = helper.absolutePos(new BlockPos(2, 2, 2));
		var position = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
		var base = new BlockPos(position.getMaxBlockX(), target.getY(), target.getZ());
		var pushed = base.east();
		level.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(pushed, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(pushed.east(), Blocks.AIR.defaultBlockState());
		// The proof covers every chunk the proposal touches, so the chunk across the boundary has to be resident.
		level.getChunk(position.x() + 1, position.z());

		var outcome = new AtomicReference<String>("not run");
		GameTestCapture.atServerTail(() -> {
			try {
				var resolver = new PistonStructureResolver(level, base, Direction.EAST, true);
				if (!resolver.resolve()) {
					outcome.set("the fixture piston move did not resolve");
					return;
				}
				var here = new Chunk(position.x(), position.z());
				var east = new Chunk(position.x() + 1, position.z());
				var footprint = PistonProposalHold.proposalFor(level.dimension().identifier().toString(),
					new Boundary(here, east));
				if (footprint == null) {
					outcome.set("the hold has no proven footprint for the boundary between " + here + " and " + east);
					return;
				}
				outcome.set("ok");
			} catch (RuntimeException failed) {
				outcome.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(outcome.get()), "piston proposal: " + outcome.get());
			helper.succeed();
		});
	}
}
