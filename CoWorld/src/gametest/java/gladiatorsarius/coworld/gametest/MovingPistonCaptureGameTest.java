package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.PistonOverlayGameTestHook;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;

/**
 * A live moving-piston block entity, with the transient state vanilla does not save.
 *
 * <p>adapter.md captures {@code progress}, {@code progressO}, {@code lastTicked} and {@code deathTicks} from
 * {@code PistonMovingBlockEntity}, because the moving state is not fully saved. This proves the capture reads that
 * state off a block entity the game would have in a live level; it does not prove a real piston move was observed,
 * because powering a piston and catching it mid-move depends on block-event timing. A game test's structure chunk does
 * not run block-entity tickers, so the fixture gives the block entity a known transient state through the mod's own
 * restore and captures it in the same tail: no tick can run in between, and a capture that wrote the constants a fresh
 * block entity starts with would not reproduce them.
 */
public final class MovingPistonCaptureGameTest {
	private static final float PROGRESS = 0.25F;
	private static final float PROGRESS_O = 0.75F;
	private static final long LAST_TICKED = 7L;
	private static final int DEATH_TICKS = 3;

	@GameTest
	public void aLiveMovingPistonBlockEntityCarriesItsTransientState(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(6, 3, 6));
		var serverLevel = helper.getLevel();
		serverLevel.setBlock(target, Blocks.MOVING_PISTON.defaultBlockState(), 3);
		var moving = new PistonMovingBlockEntity(target, Blocks.MOVING_PISTON.defaultBlockState(),
			Blocks.STONE.defaultBlockState(), Direction.EAST, true, true);
		serverLevel.setBlockEntity(moving);
		GameTestCapture.onceAtServerTail(helper, "moving piston", level -> {
			PistonOverlayGameTestHook.set(moving, PROGRESS, PROGRESS_O, LAST_TICKED, DEATH_TICKS);
			CompoundTag root = GameTestCapture.rootAt(level, GameTestCapture.chunkOf(target));
			return problem(root, target);
		});
	}

	private static String problem(CompoundTag root, BlockPos target) {
		for (Tag tag : root.getList("block_entities").orElseThrow()) {
			var entry = (CompoundTag) tag;
			if (entry.getInt("x").orElse(Integer.MIN_VALUE) != target.getX()
				|| entry.getInt("y").orElse(Integer.MIN_VALUE) != target.getY()
				|| entry.getInt("z").orElse(Integer.MIN_VALUE) != target.getZ()) {
				continue;
			}
			var data = entry.getCompound("data").orElseThrow();
			if (!"minecraft:piston".equals(data.getString("id").orElse(""))) {
				return "the block entity at the moving piston is " + data.getString("id").orElse("<none>");
			}
			float progress = data.getFloat("progress").orElse(Float.NaN);
			float progressO = data.getFloat("progress_o").orElse(Float.NaN);
			long lastTicked = data.getLong("last_ticked").orElse(Long.MIN_VALUE);
			int deathTicks = data.getInt("death_ticks").orElse(Integer.MIN_VALUE);
			if (progress != PROGRESS || progressO != PROGRESS_O) {
				return "the captured progress is " + progress + "/" + progressO + " instead of " + PROGRESS + "/"
					+ PROGRESS_O;
			}
			if (lastTicked != LAST_TICKED) {
				return "the captured last_ticked is " + lastTicked + " instead of " + LAST_TICKED;
			}
			if (deathTicks != DEATH_TICKS) {
				return "the captured death_ticks is " + deathTicks + " instead of " + DEATH_TICKS;
			}
			return "ok";
		}
		return "no block entity entry at the moving piston position " + target;
	}
}
