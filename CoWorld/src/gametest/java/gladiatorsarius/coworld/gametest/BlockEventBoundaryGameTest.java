package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

/**
 * The boundary block-event queue as a live server holds it, in insertion order.
 *
 * <p>adapter.md captures {@code extra.block_events} from {@code ServerLevel.blockEvents}, an insertion-ordered set, and
 * only events whose position is in the transfer unit. The queue only exists on a server level, and events raised at
 * the end of a tick are still pending for the next one, so the fixture adds them at the end-of-tick tail and the
 * capture reads the same tail.
 */
public final class BlockEventBoundaryGameTest {
	@GameTest
	public void blockEventsAreCapturedInInsertionOrder(GameTestHelper helper) {
		// Both events have to be raised in the one chunk the capture reads. The game test area is laid out at a
		// random origin that is not chunk-aligned, so the plot's own column inside its chunk changes per run: in the
		// chunk's last column a pair of neighbouring cells falls on either side of the border, and the capture, which
		// carries only the transfer unit's events, would rightly hold just the first. Shift the pair one column right
		// there, which keeps both cells inside the plot and inside one chunk.
		var origin = helper.absolutePos(BlockPos.ZERO);
		var shift = Math.floorMod(origin.getX(), 16) == 15 ? 1 : 0;
		var first = origin.offset(shift, 1, 2);
		var second = first.offset(1, 0, 0);
		GameTestCapture.onceAtServerTail(helper, "block events", level -> {
			// blockEvent returns void on 26.3, so the queueing is proved by the capture below rather than by a return.
			level.blockEvent(first, Blocks.STONE, 7, 9);
			level.blockEvent(second, Blocks.STONE, 1, 2);
			var chunk = GameTestCapture.chunkOf(first);
			CompoundTag root = GameTestCapture.rootAt(level, chunk);
			return problem(root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow(), first,
				second, chunk);
		});
	}

	private static String problem(ListTag events, BlockPos first, BlockPos second, ChunkPos chunk) {
		var atFirst = new ArrayList<int[]>();
		var order = new ArrayList<String>();
		for (Tag tag : events) {
			var entry = (CompoundTag) tag;
			var pos = new BlockPos(entry.getInt("x").orElse(Integer.MIN_VALUE),
				entry.getInt("y").orElse(Integer.MIN_VALUE), entry.getInt("z").orElse(Integer.MIN_VALUE));
			if (!pos.equals(first) && !pos.equals(second)) continue;
			if (!"minecraft:stone".equals(entry.getString("block").orElse(""))) {
				return "an event at " + pos + " names block " + entry.getString("block").orElse("<none>");
			}
			order.add(pos.equals(first) ? "first" : "second");
			atFirst.add(new int[]{entry.getInt("param_a").orElse(Integer.MIN_VALUE),
				entry.getInt("param_b").orElse(Integer.MIN_VALUE)});
		}
		if (order.size() != 2) {
			return "the capture of " + chunk + " carries " + order.size() + " of the 2 raised events";
		}
		if (!order.equals(List.of("first", "second"))) return "the events were captured in the order " + order;
		if (atFirst.get(0)[0] != 7 || atFirst.get(0)[1] != 9) {
			return "the first event carries params " + atFirst.get(0)[0] + "," + atFirst.get(0)[1];
		}
		if (atFirst.get(1)[0] != 1 || atFirst.get(1)[1] != 2) {
			return "the second event carries params " + atFirst.get(1)[0] + "," + atFirst.get(1)[1];
		}
		return "ok";
	}
}
