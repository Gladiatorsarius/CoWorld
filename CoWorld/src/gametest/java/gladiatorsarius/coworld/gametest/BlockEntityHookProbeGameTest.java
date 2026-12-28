package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Temporary probe: does the setChanged hook fire, and where does it land? */
public final class BlockEntityHookProbeGameTest {
	@GameTest
	public void probe(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(2, 1, 2));
		var chunk = new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(),
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
		helper.setBlock(position, Blocks.CHEST);

		helper.runAfterDelay(2, () -> {
			var marks = new ServerChunkMarks();
			marks.watch(chunk);
			ServerChunkMarks.install(marks);
			var chest = helper.getBlockEntity(position, ChestBlockEntity.class);
			CoWorldLog.info("[marks] probe chest={} chestPos={} chestLevel={} watching={}",
				chest, chest == null ? null : chest.getBlockPos(), chest == null ? null : chest.getLevel(),
				marks.watching(chunk));
			if (chest != null) {
				chest.setChanged();
				CoWorldLog.info("[marks] probe after setChanged marks={}", marks.marked(chunk));
				chest.setItem(0, new ItemStack(Items.STONE, 1));
				CoWorldLog.info("[marks] probe after setItem marks={}", marks.marked(chunk));
			}
			ServerChunkMarks.clear();
			helper.succeed();
		});
	}
}
