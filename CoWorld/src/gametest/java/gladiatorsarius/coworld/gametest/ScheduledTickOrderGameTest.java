package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.ScheduledTickCapture;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.ticks.TickPriority;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Scheduled ticks captured from the runtime queue and restored from that capture, with their execution order.
 *
 * <p>adapter.md reads the runtime {@code LevelChunkTicks} rather than saved NBT because the saved form drops
 * {@code subTickOrder} and reassigns it from list position. Only a live level has a runtime queue, and the capture
 * refuses while the level is handling a tick, so every case runs at the end-of-tick tail.
 */
public final class ScheduledTickOrderGameTest {
	private static final int DELAY = 20;

	/** One captured scheduled tick: position, due tick, priority and the runtime sub-tick order. */
	private record Row(BlockPos pos, long due, int priority, long order) {}

	@GameTest
	public void scheduledTicksCaptureTheirExecutionOrder(GameTestHelper helper) {
		var fixtures = fixtures(helper);
		GameTestCapture.onceAtServerTail(helper, "scheduled tick capture", level ->
			orderProblem(rowsAt(capturedRows(level, fixtures.position()), fixtures.positions()), fixtures.ordered()));
	}

	@GameTest
	public void restoredScheduledTicksKeepTheirOrderKeys(GameTestHelper helper) {
		var fixtures = fixtures(helper);
		GameTestCapture.onceAtServerTail(helper, "scheduled tick restore", level -> {
			var position = fixtures.position();
			ListTag captured = capturedRows(level, position);
			List<Row> expected = rowsAt(captured, fixtures.positions());
			if (expected.size() != fixtures.ordered().size()) {
				return "the capture carries " + expected.size() + " of the " + fixtures.ordered().size()
					+ " scheduled ticks";
			}
			var restored = ScheduledTickCapture.restoreBlockTicks(position, captured);
			var actual = new ArrayList<Row>();
			for (var tick : restored.getAll().toList()) {
				if (!fixtures.positions().contains(tick.pos())) continue;
				actual.add(new Row(tick.pos(), tick.triggerTick(), tick.priority().getValue(), tick.subTickOrder()));
			}
			return new HashSet<>(actual).equals(new HashSet<>(expected)) ? "ok"
				: "the restored queue carries " + actual + " instead of " + expected;
		});
	}

	private record Fixtures(ChunkPos position, BlockPos high, BlockPos normal, BlockPos low) {
		Set<BlockPos> positions() {
			return Set.of(high, normal, low);
		}

		/** The order the native drain comparator has to produce: same due tick, so priority decides. */
		List<BlockPos> ordered() {
			return List.of(high, normal, low);
		}
	}

	/**
	 * Three ticks at one due tick with three priorities, scheduled low first so insertion order and drain order
	 * disagree. The drain comparator sorts by due tick, then priority, then sub-tick order, so the captured rows come
	 * out high, normal, low while the sub-tick orders run the other way: a capture that renumbered the order by list
	 * position, or a restore that dropped it, cannot produce that.
	 */
	private static Fixtures fixtures(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var level = helper.getLevel();
		// The three positions are placed from the chunk's own first block, not from the structure's origin: two blocks
		// from a chunk edge would put the third one in the next chunk, and the capture only carries the scheduled ticks
		// of the chunk it reads, so the fixture would be checking two chunks and finding one.
		var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
		var high = new BlockPos(chunk.getMinBlockX() + 2, origin.getY(), chunk.getMinBlockZ() + 2);
		var normal = high.offset(1, 0, 0);
		var low = high.offset(2, 0, 0);
		level.setBlockAndUpdate(high, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(normal, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(low, Blocks.STONE.defaultBlockState());
		level.scheduleTick(low, Blocks.STONE, DELAY, TickPriority.LOW);
		level.scheduleTick(normal, Blocks.STONE, DELAY, TickPriority.NORMAL);
		level.scheduleTick(high, Blocks.STONE, DELAY, TickPriority.HIGH);
		return new Fixtures(chunk, high, normal, low);
	}

	private static ListTag capturedRows(ServerLevel level, ChunkPos position) {
		CompoundTag root = GameTestCapture.rootAt(level, position);
		return root.getList("block_ticks").orElseThrow();
	}

	private static List<Row> rowsAt(ListTag list, Set<BlockPos> wanted) {
		var rows = new ArrayList<Row>();
		for (Tag tag : list) {
			var entry = (CompoundTag) tag;
			var pos = new BlockPos(entry.getInt("x").orElse(Integer.MIN_VALUE),
				entry.getInt("y").orElse(Integer.MIN_VALUE), entry.getInt("z").orElse(Integer.MIN_VALUE));
			if (!wanted.contains(pos)) continue;
			rows.add(new Row(pos, entry.getLong("due_tick").orElse(Long.MIN_VALUE),
				entry.getInt("priority").orElse(Integer.MIN_VALUE),
				entry.getLong("order").orElse(Long.MIN_VALUE)));
		}
		return rows;
	}

	private static String orderProblem(List<Row> rows, List<BlockPos> expected) {
		if (rows.size() != expected.size()) {
			return "the capture carries " + rows.size() + " of the " + expected.size() + " scheduled ticks";
		}
		for (int index = 0; index < expected.size(); index++) {
			if (!rows.get(index).pos().equals(expected.get(index))) {
				return "row " + index + " is at " + rows.get(index).pos() + " instead of " + expected.get(index);
			}
			if (rows.get(index).order() < 0) return "row " + index + " carries no sub-tick order";
		}
		// The fixture scheduled low first, so the runtime orders run against the drained order: high holds the largest
		// sub-tick order and low the smallest. A priority-only sort, or an order reassigned from list position, gives
		// the opposite and fails here.
		if (rows.get(0).order() <= rows.get(2).order()) {
			return "the drained order carries sub-tick orders " + rows.get(0).order() + " then " + rows.get(2).order()
				+ ", which is insertion order rather than the runtime one";
		}
		return "ok";
	}
}
