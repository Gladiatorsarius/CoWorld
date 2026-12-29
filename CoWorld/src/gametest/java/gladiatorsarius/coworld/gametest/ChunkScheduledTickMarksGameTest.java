package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.ticks.ScheduledTick;

/**
 * Proves the scheduled-tick family of the change marks against a live server.
 *
 * <p>A scheduled tick changes a chunk's canonical state without any block state or block entity change. The level's own
 * tick container is the one path every schedule passes through, and this test schedules through it exactly as vanilla
 * does, so it proves the hook and the container registration together.
 *
 * <p>The hook runs at the head of the container's own {@code schedule}, so the mark is written before the call returns:
 * each case schedules and then reads the mark in the same call, which also keeps another test in the batch from
 * installing its own marks in between.
 */
public final class ChunkScheduledTickMarksGameTest {
	@GameTest
	public void aScheduledTickMarksItsChunk(GameTestHelper helper) {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		var chunk = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4));
		marks.watch(chunk);

		level.getBlockTicks().schedule(new ScheduledTick<>(Blocks.STONE, pos, 1L, 0L));
		helper.assertTrue(marks.marked(chunk).contains(ServerChunkMarks.Family.SCHEDULED_TICK),
			"a scheduled block tick marked nothing");
		// Consume it, so the next case can only pass on the fluid tick's own mark.
		marks.takeChanged(chunk);

		level.getFluidTicks().schedule(new ScheduledTick<>(
			Blocks.WATER.defaultBlockState().getFluidState().getType(), pos, 1L, 0L));
		helper.assertTrue(marks.marked(chunk).contains(ServerChunkMarks.Family.SCHEDULED_TICK),
			"a scheduled fluid tick marked nothing");
		marks.takeChanged(chunk);
		ServerChunkMarks.clear();
		helper.succeed();
	}
}
