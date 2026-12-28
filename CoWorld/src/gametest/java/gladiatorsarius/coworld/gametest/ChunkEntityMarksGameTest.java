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
 * Proves the entity family of the change marks against a live server: an entity added, moved two chunks over, carried
 * there as a passenger, and removed.
 *
 * <p>The marks are only as good as the callbacks that feed them, and a unit test cannot fire a vanilla tracking
 * callback. A move marks both the chunk the entity left and the one it reached, so both are asserted; the chunk it
 * left is the section manager's own record, since a move rewrites the entity's position before the level's callback
 * runs.
 */
public final class ChunkEntityMarksGameTest {
	@GameTest
	public void entityEventsMarkTheirChunk(GameTestHelper helper) {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var level = helper.getLevel();
		BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
		var origin = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(here.getX() >> 4, here.getZ() >> 4));
		marks.watch(origin);

		Entity pig = helper.spawn(EntityTypes.PIG, new BlockPos(1, 1, 1));
		helper.runAfterDelay(2, () -> {
			helper.assertTrue(marks.takeChanged(origin), "an added entity marked nothing");

			double targetX = pig.getX() + 32.0;
			pig.teleportTo(targetX, pig.getY(), pig.getZ());
			BlockPos there = new BlockPos((int) Math.floor(targetX), (int) Math.floor(pig.getY()),
				(int) Math.floor(pig.getZ()));
			var moved = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
				new ChunkPos(there.getX() >> 4, there.getZ() >> 4));
			marks.watch(moved);
			helper.runAfterDelay(2, () -> {
				helper.assertTrue(marks.takeChanged(moved), "the chunk the entity reached marked nothing");
				helper.assertTrue(marks.takeChanged(origin), "the chunk the entity left marked nothing");

				pig.discard();
				helper.runAfterDelay(2, () -> {
					helper.assertTrue(marks.takeChanged(moved), "a removed entity marked nothing");
					ServerChunkMarks.clear();
					helper.succeed();
				});
			});
		});
	}

	@GameTest
	public void aPassengerMarksTheChunkItIsCarriedInto(GameTestHelper helper) {
		var marks = new ServerChunkMarks();
		ServerChunkMarks.install(marks);
		var level = helper.getLevel();
		BlockPos here = helper.absolutePos(new BlockPos(1, 1, 1));
		var origin = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
			new ChunkPos(here.getX() >> 4, here.getZ() >> 4));
		marks.watch(origin);

		Entity vehicle = helper.spawn(EntityTypes.PIG, new BlockPos(1, 1, 1));
		Entity passenger = helper.spawn(EntityTypes.PIG, new BlockPos(1, 1, 1));
		helper.runAfterDelay(1, () -> {
			marks.takeChanged(origin);
			passenger.startRiding(vehicle, true, true);
			double targetX = vehicle.getX() + 32.0;
			vehicle.teleportTo(targetX, vehicle.getY(), vehicle.getZ());
			var carried = new ChunkHashComparer.ChunkKey(level.dimension().identifier(),
				new ChunkPos((int) Math.floor(targetX) >> 4, (int) Math.floor(vehicle.getZ()) >> 4));
			marks.watch(carried);
			helper.runAfterDelay(3, () -> {
				helper.assertTrue(marks.takeChanged(carried), "the chunk the passenger reached marked nothing");
				helper.assertTrue(marks.takeChanged(origin), "the chunk the passenger left marked nothing");
				helper.assertTrue(passenger.getVehicle() == vehicle, "the passenger was not riding");
				ServerChunkMarks.clear();
				helper.succeed();
			});
		});
	}
}
