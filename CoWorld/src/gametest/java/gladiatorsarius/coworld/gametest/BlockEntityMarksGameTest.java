package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;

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

import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Proves the block-entity family of the change marks against a live server: putting an item into a chest changes the
 * chunk's canonical state without touching a block state, and the {@code setChanged} hook is the only thing that can
 * see it.
 *
 * <p>A unit test cannot fire the vanilla path, and the hook is a mixin whose target name no compiler checks, so this
 * is the only place the two are proven together. The game test helper takes positions relative to its structure, so
 * the block is placed relative and the chunk key is built from the absolute position, which is where the hook reports
 * it. Installing, exercising and clearing the marks inside one tick keeps another test's own marks out of the way.
 */
public final class BlockEntityMarksGameTest {
	private static final BlockPos CHEST = new BlockPos(2, 1, 2);

	@GameTest
	public void aChestInsertMarksItsChunk(GameTestHelper helper) {
		var absolute = helper.absolutePos(CHEST);
		var chunk = new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(),
			new ChunkPos(absolute.getX() >> 4, absolute.getZ() >> 4));
		helper.setBlock(CHEST, Blocks.CHEST);

		var unwatched = new AtomicReference<Set<ServerChunkMarks.Family>>();
		var throughTheHook = new AtomicReference<Set<ServerChunkMarks.Family>>();
		// The placed chest appears on a later tick, so the work waits for it instead of assuming it by tick two.
		var probe = TickProbe.open(server -> {
			var chest = helper.getBlockEntity(CHEST, ChestBlockEntity.class);
			if (chest == null) return false;

			var marks = new ServerChunkMarks();
			ServerChunkMarks.install(marks);
			ServerChunkMarks.onBlockEntityChanged(helper.getLevel().dimension().identifier(), absolute);
			unwatched.set(marks.marked(chunk));
			marks.takeChanged(chunk);

			marks.watch(chunk);
			chest.setItem(0, new ItemStack(Items.STONE, 1));
			throughTheHook.set(marks.marked(chunk));
			ServerChunkMarks.clear();
			return true;
		});

		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue(unwatched.get() != null, "the placed chest never had a block entity to insert into");
			helper.assertTrue(unwatched.get().isEmpty(), "an unwatched chunk was marked, marks were " + unwatched.get());
			helper.assertTrue(throughTheHook.get().contains(ServerChunkMarks.Family.BLOCK_ENTITY),
				"a chest insert did not mark its chunk, marks were " + throughTheHook.get());
		});
	}
}
