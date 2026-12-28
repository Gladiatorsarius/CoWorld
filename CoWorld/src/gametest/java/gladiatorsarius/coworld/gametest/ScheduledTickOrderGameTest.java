package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.ScheduledTickCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.ticks.TickPriority;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Scheduled ticks captured from the runtime queue and restored from that capture, with their execution order.
 *
 * <p>adapter.md reads the runtime {@code LevelChunkTicks} rather than saved NBT because the saved form drops
 * {@code subTickOrder} and reassigns it from list position. Only a live level has a runtime queue, and the capture
 * refuses while the level is handling a tick, so every case runs inside the end-of-tick event.
 */
public final class ScheduledTickOrderGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final int DELAY = 20;

	/** One captured scheduled tick: position, due tick, priority and the runtime sub-tick order. */
	private record Row(BlockPos pos, long due, int priority, long order) {}

	@GameTest
	public void scheduledTicksCaptureTheirExecutionOrder(GameTestHelper helper) {
		var fixtures = fixtures(helper);
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var rows = rowsAt(capturedRows(level, fixtures.position()), fixtures.positions());
				result.set(orderProblem(rows, fixtures.ordered()));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "scheduled tick capture: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void restoredScheduledTicksKeepTheirOrderKeys(GameTestHelper helper) {
		var fixtures = fixtures(helper);
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = fixtures.position();
				ListTag captured = capturedRows(level, position);
				List<Row> expected = rowsAt(captured, fixtures.positions());
				if (expected.size() != fixtures.ordered().size()) {
					result.set("the capture carries " + expected.size() + " of the " + fixtures.ordered().size()
						+ " scheduled ticks");
					return;
				}
				var restored = ScheduledTickCapture.restoreBlockTicks(position, captured);
				var actual = new ArrayList<Row>();
				for (var tick : restored.getAll().toList()) {
					if (!fixtures.positions().contains(tick.pos())) continue;
					actual.add(new Row(tick.pos(), tick.triggerTick(), tick.priority().getValue(),
						tick.subTickOrder()));
				}
				if (!new HashSet<>(actual).equals(new HashSet<>(expected))) {
					result.set("the restored queue carries " + actual + " instead of " + expected);
					return;
				}
				result.set("ok");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "scheduled tick restore: " + result.get());
			helper.succeed();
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
	 * Three ticks at one due tick with three priorities. The drain comparator sorts by due tick, then priority, then
	 * sub-tick order, so the captured order is fixed by the fixture rather than by the order the test scheduled them.
	 */
	private static Fixtures fixtures(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(2, 1, 2));
		var high = origin;
		var normal = origin.offset(1, 0, 0);
		var low = origin.offset(2, 0, 0);
		var level = helper.getLevel();
		level.setBlockAndUpdate(high, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(normal, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(low, Blocks.STONE.defaultBlockState());
		level.scheduleTick(high, Blocks.STONE, DELAY, TickPriority.HIGH);
		level.scheduleTick(normal, Blocks.STONE, DELAY, TickPriority.NORMAL);
		level.scheduleTick(low, Blocks.STONE, DELAY, TickPriority.LOW);
		return new Fixtures(new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4), high, normal, low);
	}

	private static ListTag capturedRows(ServerLevel level, ChunkPos position) {
		byte[] bytes = capture(level, position);
		CompoundTag root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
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
		return "ok";
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
