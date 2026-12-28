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
 * is the only place the two are proven together. The marks are installed, exercised and cleared inside one tick, so
 * another game test's own marks instance can never be the one the hook reports to.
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
		helper.setBlock(position, Blocks.CHEST);

		helper.runAfterDelay(2, () -> {
			var chest = helper.getBlockEntity(position, ChestBlockEntity.class);
			helper.assertTrue(chest != null, "the placed chest has no block entity");

			var marks = new ServerChunkMarks();
			marks.watch(chunk);
			ServerChunkMarks.install(marks);

			// Four readings, so a failure says which link in the chain is broken. The block state change is the
			// control: it goes through a mixin in the same config, so it says whether the config applies at all.
			ServerChunkMarks.onBlockEntityChanged(helper.getLevel(), position);
			var direct = marks.marked(chunk);
			marks.takeChanged(chunk);

			helper.setBlock(position.offset(1, 0, 0), Blocks.STONE);
			var viaBlockState = marks.marked(chunk);
			marks.takeChanged(chunk);

			chest.setChanged();
			var viaSetChanged = marks.marked(chunk);
			marks.takeChanged(chunk);

			chest.setItem(0, new ItemStack(Items.STONE, 1));
			var viaSetItem = marks.marked(chunk);
			ServerChunkMarks.clear();

			helper.assertTrue(direct.contains(ServerChunkMarks.Family.BLOCK_ENTITY),
				"the entry point did not mark the chunk it was given, marks were " + direct);
			helper.assertTrue(viaBlockState.contains(ServerChunkMarks.Family.BLOCK),
				"a block state change did not mark, so the mixin config itself may not apply here, marks were "
					+ viaBlockState);
			helper.assertTrue(viaSetChanged.contains(ServerChunkMarks.Family.BLOCK_ENTITY),
				"calling setChanged did not mark, chest level=" + chest.getLevel()
					+ " marks were " + viaSetChanged
					+ " marks loader=" + ServerChunkMarks.class.getClassLoader()
					+ " block entity loader=" + net.minecraft.world.level.block.entity.BlockEntity.class.getClassLoader());
			helper.assertTrue(viaSetItem.contains(ServerChunkMarks.Family.BLOCK_ENTITY),
				"a chest insert did not mark, marks were " + viaSetItem);
			helper.succeed();
		});
	}
}
