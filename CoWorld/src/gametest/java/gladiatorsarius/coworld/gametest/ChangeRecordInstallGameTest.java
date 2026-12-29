package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.server.deltasync.LevelChunkSlots;
import gladiatorsarius.coworld.server.deltasync.ServerChunkInstall;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.concurrent.atomic.AtomicReference;

/**
 * A change record applied to the real server's own chunk, which is syncing order step 5's "install the snapshot and
 * apply those changes in order".
 *
 * <p>The slots seam writes through the chunk's own section, refuses a state mismatch, and can put the old state back,
 * and none of that can be asked of a fake: the write reads the live registry to parse the two states and the chunk it
 * lands in. The write is made at the end of the tick, where the level is not handling one.
 */
public final class ChangeRecordInstallGameTest {
	/** The install verdict bound the tests wait on. */
	private static final int VERDICT_TICKS = 200;

	@GameTest(maxTicks = VERDICT_TICKS)
	public void aChangeRecordAppliesIntoTheLiveChunkAndRestores(GameTestHelper helper) {
		var base = helper.absolutePos(new BlockPos(4, 3, 4));
		var chunkPos = new ChunkPos(base.getX() >> 4, base.getZ() >> 4);
		var result = new AtomicReference<String>();
		var probe = TickProbe.open(VERDICT_TICKS, server -> {
			try {
				var level = helper.getLevel();
				level.getChunk(chunkPos.x(), chunkPos.z());
				var position = new BlockPos(chunkPos.getMinBlockX() + 8, base.getY(), chunkPos.getMinBlockZ() + 8);
				level.setBlockAndUpdate(position, Blocks.STONE.defaultBlockState());
				var slots = new LevelChunkSlots(dimension ->
					level.dimension().identifier().equals(dimension) ? level : null);
				var chunk = new CompletedCycles.Chunk(level.dimension().identifier().toString(),
					chunkPos.x(), chunkPos.z());
				var write = new ServerChunkInstall.Write(chunk, position,
					new PlainSlotState("minecraft:stone"), new PlainSlotState("minecraft:andesite"));
				slots.write(write);
				boolean applied = level.getBlockState(position).is(Blocks.ANDESITE);
				slots.restore(write);
				boolean restored = level.getBlockState(position).is(Blocks.STONE);
				result.set(applied && restored ? "applied and restored"
					: "applied=" + applied + " restored=" + restored + " state=" + level.getBlockState(position));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("applied and restored".equals(result.get()),
				"a change record did not apply into the live chunk: " + result.get());
		});
	}
}
