package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;

import java.util.List;

/**
 * A live moving-piston block entity, with the transient state vanilla does not save.
 *
 * <p>adapter.md captures {@code progress}, {@code progressO}, {@code lastTicked} and {@code deathTicks} from
 * {@code PistonMovingBlockEntity}, because the moving state is not fully saved. This proves the capture reads that
 * state off a block entity the game would have in a live level; it does not prove a real piston move was observed,
 * because powering a piston and catching it mid-move depends on block-event timing. The fixture builds the moving
 * block entity the same way the game does one tick before the capture, and requires the progress values to have moved:
 * a capture that wrote the constants a fresh block entity starts with would not pass.
 */
public final class MovingPistonCaptureGameTest {
	private static final List<String> OVERLAY = List.of("progress", "progress_o", "last_ticked", "death_ticks");

	@GameTest
	public void aLiveMovingPistonBlockEntityCarriesItsTransientState(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(6, 3, 6));
		var serverLevel = helper.getLevel();
		// A moving piston is a block entity the game creates for the ticks a move takes, and its progress advances as
		// it ticks, so it is built here and captured at the next tail.
		serverLevel.setBlock(target, Blocks.MOVING_PISTON.defaultBlockState(), 3);
		serverLevel.setBlockEntity(new PistonMovingBlockEntity(target, Blocks.MOVING_PISTON.defaultBlockState(),
			Blocks.STONE.defaultBlockState(), Direction.EAST, true, true));
		GameTestCapture.onceAtServerTail(helper, "moving piston", level -> {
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
			for (String key : OVERLAY) {
				if (!data.contains(key)) return "the captured moving piston carries no " + key;
			}
			if (String.valueOf(data.get("progress")).equals(String.valueOf(data.get("progress_o")))) {
				return "the captured moving piston carries equal progress and progress_o, so no tick reached it";
			}
			return "ok";
		}
		return "no block entity entry at the moving piston position " + target;
	}
}
