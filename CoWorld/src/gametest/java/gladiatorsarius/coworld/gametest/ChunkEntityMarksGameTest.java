package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkMarks;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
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
		var level = helper.getLevel();
		var here = helper.absolutePos(new BlockPos(1, 1, 1));
		var origin = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(here.getX() >> 4, here.getZ() >> 4));
		marks.watch(origin);

		// The spawn and the install happen in the same tick, so the tracking start cannot be recorded against another
		// test's marks; the check then waits for the mark rather than for a fixed tick.
		var spawned = new AtomicBoolean();
		var probe = TickProbe.open(server -> {
			if (!spawned.get()) {
				ServerChunkMarks.install(marks);
				helper.spawn(EntityTypes.PIG, new BlockPos(1, 1, 1));
				spawned.set(true);
				return false;
			}
			return marks.marked(origin).contains(ServerChunkMarks.Family.ENTITY);
		});
		try {
			helper.succeedWhen(() -> {
				probe.assertNoFailure(helper);
				var marked = marks.marked(origin);
				helper.assertTrue(marked.contains(ServerChunkMarks.Family.ENTITY),
					"an added entity marked nothing, marks were " + marked);
			});
		} finally {
			// Cleared on the failing path too: marks this test leaves behind are marks the next test reads.
			ServerChunkMarks.clear();
		}
	}
}
