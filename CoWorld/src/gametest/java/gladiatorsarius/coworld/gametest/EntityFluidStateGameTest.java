package gladiatorsarius.coworld.gametest;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.EntityCapture;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * A mob created into water keeps the drowning count its snapshot carried.
 *
 * <p>A zombie's drowning count is saved state: {@code ConversionTracker} counts the ticks its eye has spent in water,
 * saves that count as {@code InWaterTime}, and writes {@code -1} instead when the eye is not in water. The count is only
 * ever non-negative while the eye is in water, so a snapshot of a submerged zombie carries a real count and an install
 * of that snapshot has to keep it.
 *
 * <p>This case checks the two halves of that in one run. The source is a zombie whose eye really is in water, captured
 * through the real capture, so its {@code InWaterTime} is a count rather than {@code -1}. A copy is then created from
 * that captured data and captured again before it ticks: that second capture is the comparison the install makes, and
 * it is where a created entity loses the count, because a freshly constructed entity has not computed the fluid state
 * its own first tick would. Run 53158621130 refused a chunk for exactly that, {@code InWaterTime expected=0
 * captured=-1}.
 *
 * <p>The copy's capture is compared with the snapshot's for three keys, because creation has to leave the entity as the
 * snapshot describes it and computing the fluid state must not become a tick: the drowning count the snapshot carried,
 * the velocity ({@code Motion}), and the entity's random stream ({@code random}). A refresh that reaches for the tick's
 * effects instead of its state moves the last two - the splash effect draws from the entity's own random, and the fluid
 * current pushes an entity that is pushed by fluid.
 */
public final class EntityFluidStateGameTest {
	/** The field the zombie's drowning tracker saves, at the entity's top level. */
	private static final String IN_WATER_TIME = "InWaterTime";
	private static final int NOT_CAPTURED = Integer.MIN_VALUE;

	@GameTest(maxTicks = 200)
	public void aMobCreatedIntoWaterKeepsItsDrowningCount(GameTestHelper helper) {
		var problem = new AtomicReference<String>();
		var carried = new AtomicInteger(NOT_CAPTURED);
		var atCreate = new AtomicInteger(NOT_CAPTURED);
		var afterTicks = new AtomicInteger(NOT_CAPTURED);
		var finished = new AtomicBoolean();
		var tick = new AtomicInteger();
		var source = new AtomicReference<Entity>();
		var copy = new AtomicReference<Entity>();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (finished.get() || problem.get() != null) return;
			try {
				var level = helper.getLevel();
				var spot = helper.absolutePos(new BlockPos(2, 2, 2));
				int now = tick.incrementAndGet();
				if (now == 1) {
					submergedPocket(level, spot);
					return;
				}
				if (now == 2) {
					var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.STRUCTURE);
					if (zombie == null) {
						problem.set("this level took no zombie");
						return;
					}
					zombie.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
					zombie.setPersistenceRequired();
					level.addFreshEntity(zombie);
					source.set(zombie);
					return;
				}
				if (now == 8) {
					var zombie = source.get();
					if (zombie == null || zombie.isRemoved()) {
						problem.set("the source zombie did not survive its ticks");
						return;
					}
					// The count is only saved while the eye is in water: anything else and the capture this case depends
					// on would write -1 itself, and the case would prove nothing about the restore.
					if (!zombie.isEyeInFluid(FluidTags.WATER)) {
						problem.set("the source zombie's eye is not in water, so its own capture writes " + IN_WATER_TIME
							+ "=-1: the pocket is too shallow for a mob this tall");
						return;
					}
					var data = capturedData(zombie);
					int count = data.getInt(IN_WATER_TIME).orElse(NOT_CAPTURED);
					if (count < 0) {
						problem.set("the source zombie's own capture wrote " + IN_WATER_TIME + "=" + count
							+ " although its eye is in water");
						return;
					}
					carried.set(count);
					// The copy carries the same identity, so the source has to leave before it can be added.
					zombie.discard();
					var created = EntityRestoreCore.create(level, zombie.getUUID(),
						BuiltInRegistries.ENTITY_TYPE.getKey(zombie.getType()), data);
					if (created.isEmpty()) {
						problem.set("the restore created nothing from the captured data");
						return;
					}
					var restored = created.get();
					if (!restored.isEyeInFluid(FluidTags.WATER)) {
						problem.set("the created copy does not know it is in water: its fluid state was never computed, so"
							+ " its own save writes " + IN_WATER_TIME + "=-1");
						return;
					}
					var copyData = capturedData(restored);
					atCreate.set(copyData.getInt(IN_WATER_TIME).orElse(NOT_CAPTURED));
					var moved = differs(data, copyData, "Motion");
					if (moved != null) {
						problem.set(moved);
						return;
					}
					var drawn = differs(data, copyData, "random");
					if (drawn != null) {
						problem.set(drawn);
						return;
					}
					copy.set(restored);
					return;
				}
				if (now == 10) {
					var restored = copy.get();
					if (restored == null) {
						problem.set("the restore never made a copy");
						return;
					}
					level.addFreshEntity(restored);
					return;
				}
				if (now == 16) {
					var restored = copy.get();
					if (restored == null || restored.isRemoved()) {
						problem.set("the created copy did not survive its ticks");
						return;
					}
					afterTicks.set(savedInWaterTime(restored));
					finished.set(true);
				}
			} catch (RuntimeException failed) {
				problem.set(String.valueOf(failed));
			}
		});

		helper.succeedWhen(() -> {
			helper.assertTrue(problem.get() == null, String.valueOf(problem.get()));
			int expected = carried.get();
			helper.assertTrue(expected != NOT_CAPTURED, "the case never captured the source zombie");
			helper.assertTrue(atCreate.get() == expected,
				"the created copy is not what the snapshot carried: expected=" + expected + " captured="
					+ atCreate.get());
			helper.assertTrue(afterTicks.get() != NOT_CAPTURED, "the case never reached its final check");
			helper.assertTrue(afterTicks.get() >= expected,
				"the added copy lost the count it was created with: expected>=" + expected + " captured="
					+ afterTicks.get());
		});
	}

	/**
	 * A one-by-one pocket whose water is two blocks deep under a stone roof: deep enough that a zombie's eye is under
	 * the surface wherever it floats, and capped so it cannot rise out of the water and start counting as dry.
	 */
	private static void submergedPocket(ServerLevel level, BlockPos spot) {
		level.setBlockAndUpdate(spot.below(), Blocks.STONE.defaultBlockState());
		for (int dy = 0; dy <= 2; dy++) {
			for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				level.setBlockAndUpdate(spot.offset(side[0], dy, side[1]), Blocks.STONE.defaultBlockState());
			}
		}
		level.setBlockAndUpdate(spot.above(2), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(spot, Blocks.WATER.defaultBlockState());
		level.setBlockAndUpdate(spot.above(), Blocks.WATER.defaultBlockState());
	}

	/**
	 * The entity's own saved data, through the real capture: the bytes a snapshot carries and the install decodes.
	 */
	private static CompoundTag capturedData(Entity entity) {
		var writer = new CanonicalWriter().rootCompound();
		EntityCapture.capture(List.of(entity), writer);
		var root = CanonicalReader.decodeRoot(writer.end().toByteArray(), CanonicalReader.SNAPSHOT_LIMITS);
		var row = root.getList("entities").orElseThrow().getCompound(0).orElseThrow();
		return row.getCompound("data").orElseThrow();
	}

	/**
	 * The first difference between the snapshot's capture of the source and the created copy's own capture for one key,
	 * or null when they agree. This is the install's comparison for that key: a copy has to arrive carrying what the
	 * snapshot says, and a field creation moved is a field the install refuses.
	 */
	private static String differs(CompoundTag expected, CompoundTag captured, String key) {
		Tag left = expected.get(key);
		Tag right = captured.get(key);
		if (left == null ? right == null : left.equals(right)) return null;
		return "creation moved the copy's " + key + ": expected=" + left + " captured=" + right;
	}

	/**
	 * The drowning count the entity's own save writes, which is the value the install compares: vanilla writes
	 * {@code -1} instead of the count whenever the entity does not hold its eye in water, so this reads the same gate
	 * the comparison does without the rest of the capture.
	 */
	private static int savedInWaterTime(Entity entity) {
		var problems = new ProblemReporter.Collector();
		var output = TagValueOutput.createWithContext(problems, entity.level().registryAccess());
		if (!entity.saveAsPassenger(output) || !problems.isEmpty()) {
			throw new IllegalStateException("the entity did not save: " + problems);
		}
		return output.buildResult().getInt(IN_WATER_TIME).orElse(NOT_CAPTURED);
	}
}
