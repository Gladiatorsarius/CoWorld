package gladiatorsarius.coworld.gametest;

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

/**
 * Proves the block-entity family of the change marks against a live server: putting an item into a chest changes the
 * chunk's canonical state without touching a block state, and the {@code setChanged} hook is the only thing that can
 * see it.
 *
 * <p>A unit test cannot fire the vanilla path, and the hook is a mixin whose target name no compiler checks, so this
 * is the only place the two are proven together.
 */
public final class BlockEntityMarksGameTest {
	private static ChunkHashComparer.ChunkKey chunkOf(GameTestHelper helper, BlockPos position) {
		return new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(),
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
	}

	@GameTest
	public void aChestInsertMarksItsChunk(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(2, 1, 2));
		var chunk = chunkOf(helper, position);
		var marks = new ServerChunkMarks();
		marks.watch(chunk);
		ServerChunkMarks.install(marks);
		helper.setBlock(position, Blocks.CHEST);

		helper.runAfterDelay(2, () -> {
			var chest = helper.getBlockEntity(position, ChestBlockEntity.class);
			helper.assertTrue(chest != null, "the placed chest has no block entity");
			chest.setItem(0, new ItemStack(Items.STONE, 1));

			helper.runAfterDelay(1, () -> {
				var marked = marks.marked(chunk);
				ServerChunkMarks.clear();
				helper.assertTrue(marked.contains(ServerChunkMarks.Family.BLOCK_ENTITY),
					"a chest insert did not mark its chunk as a block-entity change, marks were " + marked);
				helper.succeed();
			});
		});
	}
}
