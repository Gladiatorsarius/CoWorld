package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.ExtraCapture;
import gladiatorsarius.coworld.common.hash.SubTickCountGameTestHook;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

/**
 * The shared sub-tick counter: captured per transfer unit, restored as {@code max(current, captured)}.
 *
 * <p>adapter.md makes the counter level-global, so every chunk in one unit has to carry the same value, and the
 * destination may only move forward: a restored order that reached below a live one would let newly created
 * {@code subTickOrder} values collide with restored ones. The counter has no getter on the level, so the test reads it
 * back through a second capture, which is what a real destination does. The counter is global to the level and every
 * later test shares it, so the raise is undone before the test ends.
 */
public final class SubTickCountRestoreGameTest {
	private static final long RAISE = 1_000L;

	@GameTest
	public void aCapturedSubTickCountRaisesTheDestinationCounter(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "sub tick count", level -> {
			var position = GameTestCapture.chunkOf(target);
			long captured = subTickCount(level, position);
			try {
				var unit = new CompoundTag();
				unit.putLong("sub_tick_count", captured + RAISE);
				ExtraCapture.restoreSubTickCount(level, List.of(unit));
				long after = subTickCount(level, position);
				return after == captured + RAISE ? "ok"
					: "the counter reads " + after + " instead of " + (captured + RAISE);
			} finally {
				SubTickCountGameTestHook.setSubTickCount(level, captured);
			}
		});
	}

	@GameTest
	public void aUnitWhoseChunksDisagreeIsRefused(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "inconsistent unit", level -> {
			long captured = subTickCount(level, GameTestCapture.chunkOf(target));
			var first = new CompoundTag();
			first.putLong("sub_tick_count", captured + 1);
			var second = new CompoundTag();
			second.putLong("sub_tick_count", captured + 2);
			try {
				ExtraCapture.restoreSubTickCount(level, List.of(first, second));
				return "a unit whose chunks disagree was accepted";
			} catch (IllegalArgumentException refused) {
				return "inconsistent sub tick count".equals(refused.getMessage()) ? "ok"
					: "the unit was refused for another reason: " + refused.getMessage();
			}
		});
	}

	@GameTest
	public void anExhaustedCounterIsRefused(GameTestHelper helper) {
		GameTestCapture.onceAtServerTail(helper, "exhausted counter", level -> {
			var exhausted = new CompoundTag();
			exhausted.putLong("sub_tick_count", Long.MAX_VALUE);
			try {
				ExtraCapture.restoreSubTickCount(level, List.of(exhausted));
				return "an exhausted counter was accepted";
			} catch (IllegalArgumentException refused) {
				return "exhausted sub tick count".equals(refused.getMessage()) ? "ok"
					: "the counter was refused for another reason: " + refused.getMessage();
			}
		});
	}

	private static long subTickCount(ServerLevel level, ChunkPos position) {
		return GameTestCapture.rootAt(level, position).getCompound("extra").orElseThrow()
			.getLong("sub_tick_count").orElse(Long.MIN_VALUE);
	}
}
