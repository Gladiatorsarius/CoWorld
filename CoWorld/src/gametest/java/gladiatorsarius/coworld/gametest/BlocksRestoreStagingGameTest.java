package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.BlockSnapshotRestore;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * The blocks restore staging against a live chunk's own build height.
 *
 * <p>adapter.md stages the complete {@code blocks} list into detached native palettes before anything is installed,
 * and it refuses a list that does not match the destination's build height, order or registry. The captured list is
 * the only real one there is, and the capture refuses while the level is handling a tick, so the work runs at the
 * end-of-tick tail.
 */
public final class BlocksRestoreStagingGameTest {
	@GameTest
	public void aCapturedBlockListStagesIntoPalettes(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "blocks staging", level -> {
			ListTag blocks = blocksOf(level, GameTestCapture.chunkOf(target));
			int sections = BlockSnapshotRestore.stage(blocks, level).size();
			return sections == level.getHeight() >> 4 ? "ok" : "the stage produced " + sections
				+ " sections for a height of " + level.getHeight();
		});
	}

	@GameTest
	public void anUnknownBlockIdIsRefused(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "unknown block", level -> {
			ListTag blocks = blocksOf(level, GameTestCapture.chunkOf(target));
			((CompoundTag) blocks.get(0)).putString("state", "coworld:not_a_block");
			try {
				BlockSnapshotRestore.stage(blocks, level);
				return "a block list naming an unknown block was staged";
			} catch (IllegalArgumentException refused) {
				return "invalid snapshot block ID".equals(refused.getMessage()) ? "ok"
					: "the list was refused for another reason: " + refused.getMessage();
			}
		});
	}

	private static ListTag blocksOf(ServerLevel level, ChunkPos position) {
		return GameTestCapture.rootAt(level, position).getList("blocks").orElseThrow();
	}
}
