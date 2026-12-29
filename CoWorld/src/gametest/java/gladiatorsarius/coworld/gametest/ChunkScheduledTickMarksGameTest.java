package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.ticks.ScheduledTick;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Proves the scheduled-tick family of the change marks against a live server.
 *
 * <p>A scheduled tick changes a chunk's canonical state without any block state or block entity change. The level's own
 * tick container is the one path every schedule passes through, and this test schedules through it exactly as vanilla
 * does, so it proves the hook and the container registration together.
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

		// Two stages, each waiting for its own mark rather than for a fixed tick: the block tick first, then the fluid
		// tick scheduled once the first one has landed. The marks are cleared on the tick the last stage passes.
		var stage = new AtomicInteger();
		var probe = TickProbe.open(server -> {
			switch (stage.get()) {
				case 0 -> {
					if (!marks.marked(chunk).contains(ServerChunkMarks.Family.SCHEDULED_TICK)) return false;
					// Consume the block tick's mark, so what follows can only be the fluid tick's own.
					marks.takeChanged(chunk);
					// Every test in the batch shares the installed marks, so this instance is installed again for the
					// schedule that has to be seen, and no other test can have replaced it in between.
					ServerChunkMarks.install(marks);
					level.getFluidTicks().schedule(new ScheduledTick<>(
						Blocks.WATER.defaultBlockState().getFluidState().getType(), pos, 1L, 0L));
					// Scheduling is what marks, so the fluid tick's own mark is normally visible in this same tail.
					if (marks.marked(chunk).contains(ServerChunkMarks.Family.SCHEDULED_TICK)) {
						marks.takeChanged(chunk);
						ServerChunkMarks.clear();
						stage.set(2);
						return true;
					}
					stage.set(1);
					return false;
				}
				default -> {
					// A schedule the container defers marks on a later tail; that is still the fluid tick's mark,
					// because the block tick's was consumed above.
					if (!marks.marked(chunk).contains(ServerChunkMarks.Family.SCHEDULED_TICK)) return false;
					marks.takeChanged(chunk);
					ServerChunkMarks.clear();
					stage.set(2);
					return true;
				}
			}
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(stage.get() > 0, "a scheduled block tick marked nothing");
			helper.assertTrue(stage.get() == 2, "a scheduled fluid tick marked nothing");
		});
	}
}
