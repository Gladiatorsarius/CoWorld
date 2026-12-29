package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;

/**
 * Proves the part of the entity family of the change marks that a live server can show: an entity that starts being
 * tracked in a chunk marks that chunk.
 *
 * <p>What this does not prove, and does not claim: that a live server fires the section-change callback at all. A
 * teleport of two chunks produced no callback in this runtime, both before and after the departure record was added,
 * while the tracking start did fire. The move and passenger paths are therefore proven at unit level, in
 * ServerChunkMarksTest, and not here. The hook itself is a mixin whose target name no compiler checks, which is why the
 * case that does work is worth pinning.
 */
public final class ChunkEntityMarksGameTest {
	@GameTest
	public void anAddedEntityMarksItsChunk(GameTestHelper helper) {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var level = helper.getLevel();
		var here = helper.absolutePos(new BlockPos(1, 1, 1));
		var origin = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(here.getX() >> 4, here.getZ() >> 4));
		marks.watch(origin);

		Entity pig = helper.spawn(EntityTypes.PIG, new BlockPos(1, 1, 1));
		// The tracking start is what marks the chunk, and it lands on a later tick; the check waits for the mark rather
		// than for a fixed tick, and clears the installed marks on the tick it passes.
		helper.succeedWhen(() -> {
			var marked = marks.marked(origin);
			helper.assertTrue(marked.contains(ServerChunkMarks.Family.ENTITY),
				"an added entity marked nothing, marks were " + marked);
			ServerChunkMarks.clear();
		});
	}
}
