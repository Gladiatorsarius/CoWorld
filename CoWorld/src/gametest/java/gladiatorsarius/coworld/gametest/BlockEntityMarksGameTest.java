package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;

/**
 * The block-entity entry point of the change marks, against a live level: it marks the chunk the position falls in,
 * and it marks nothing while no chunk is watched.
 *
 * <p>What this cannot show, and does not claim: that the {@code setChanged} mixin fires. A block state change, which
 * goes through a mixin in the same config and feeds the same marks, marks nothing in the game test runtime either, so
 * the runtime does not apply the mod's mixin config at all and no game test here can observe a hook. That is a limit
 * of the harness, and it is stated in the PR rather than papered over.
 */
public final class BlockEntityMarksGameTest {
	private static ChunkHashComparer.ChunkKey chunkOf(GameTestHelper helper, BlockPos position) {
		return new ChunkHashComparer.ChunkKey(helper.getLevel().dimension().identifier(),
			new ChunkPos(position.getX() >> 4, position.getZ() >> 4));
	}

	@GameTest
	public void aBlockEntityChangeMarksTheChunkThePositionFallsIn(GameTestHelper helper) {
		var position = helper.absolutePos(new BlockPos(2, 1, 2));
		var chunk = chunkOf(helper, position);
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);

		helper.runAfterDelay(1, () -> {
			// Nothing is watched yet, so the entry point has to leave no trace.
			ServerChunkMarks.onBlockEntityChanged(helper.getLevel(), position);
			var unwatched = marks.marked(chunk);

			marks.watch(chunk);
			ServerChunkMarks.onBlockEntityChanged(helper.getLevel(), position);
			gladiatorsarius.coworld.client.log.CoWorldLog.info("[marks] test watching={} level={} pos={}",
				marks.watching(chunk), helper.getLevel(), position);
			var watched = marks.marked(chunk);
			ServerChunkMarks.clear();

			helper.assertTrue(unwatched.isEmpty(), "an unwatched chunk was marked, marks were " + unwatched);
			helper.assertTrue(watched.contains(ServerChunkMarks.Family.BLOCK_ENTITY),
				"a block entity change did not mark its chunk, marks were " + watched);
			helper.succeed();
		});
	}
}
