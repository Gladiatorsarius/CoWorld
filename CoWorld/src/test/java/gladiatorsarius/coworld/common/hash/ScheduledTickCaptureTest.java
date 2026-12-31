package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScheduledTickCaptureTest {
	private static ScheduledTick<String> tick(long due, TickPriority priority, long order) {
		return new ScheduledTick<>("minecraft:stone", new BlockPos(1, -2, 3), due, priority, order);
	}

	@Test
	void writesTickEntryGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		ScheduledTickCapture.write("block_ticks", new ArrayList<>(
			List.of(tick(100, TickPriority.EXTREMELY_HIGH, 7))), type -> type, writer);
		writer.end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000b626c6f636b5f7469636b7309000000010a00000007000000086475655f7469636b040000000000000064000000056f72646572040000000000000007000000087072696f7269747903fffffffd00000006746172676574080000000f6d696e6563726166743a73746f6e6500000001780300000001000000017903fffffffe000000017a0300000003"),
			writer.toByteArray());
	}

	@Test
	void writesFluidTickEntryGoldenBytes() {
		// The block-tick vector above pins the row shape; this one pins the same writer under the other root key with a
		// fluid target, so a change to either the key or the target resolver fails here as well.
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		ScheduledTickCapture.write("fluid_ticks", new ArrayList<>(List.of(
			new ScheduledTick<>("minecraft:water", new BlockPos(-1, 64, 2), 40L, TickPriority.LOW, 0L))),
			type -> type, writer);
		writer.end();

		assertArrayEquals(HexFormat.of().parseHex("0a000000010000000b666c7569645f7469636b7309000000010a00000007000000086475655f7469636b040000000000000028000000056f72646572"
			+ "040000000000000000000000087072696f72697479030000000100000006746172676574080000000f6d696e6563726166743a776174657200000001"
			+ "7803ffffffff00000001790300000040000000017a0300000002"), writer.toByteArray());
	}

	@Test
	void sortsByDueTickThenPriorityThenOrder() {
		List<ScheduledTick<String>> ticks = new ArrayList<>(List.of(
			tick(5, TickPriority.NORMAL, 2),
			tick(5, TickPriority.NORMAL, 1),
			tick(4, TickPriority.NORMAL, 9),
			tick(5, TickPriority.HIGH, 0)));

		ScheduledTickCapture.sort(ticks);

		assertEquals(List.of(
			tick(4, TickPriority.NORMAL, 9),
			tick(5, TickPriority.HIGH, 0),
			tick(5, TickPriority.NORMAL, 1),
			tick(5, TickPriority.NORMAL, 2)), ticks);
	}

	@Test
	void unpacksPendingTicksWithNegativeOrder() {
		List<ScheduledTick<String>> ticks = new ArrayList<>();
		List<SavedTick<String>> pending = List.of(
			new SavedTick<>("minecraft:stone", new BlockPos(1, -2, 3), 5, TickPriority.NORMAL),
			new SavedTick<>("minecraft:stone", new BlockPos(1, -2, 3), 9, TickPriority.HIGH));

		ScheduledTickCapture.addPending(ticks, pending, 100);

		assertEquals(List.of(
			new ScheduledTick<>("minecraft:stone", new BlockPos(1, -2, 3), 105,
				TickPriority.NORMAL, -2),
			new ScheduledTick<>("minecraft:stone", new BlockPos(1, -2, 3), 109,
				TickPriority.HIGH, -1)), ticks);
	}
	@Test
	void restoresExactDrainOrder() {
		ScheduledTick<String> first = tick(5, TickPriority.NORMAL, 2);
		ScheduledTick<String> second = new ScheduledTick<>(first.type(), first.pos().east(),
			5, TickPriority.NORMAL, 9);
		LevelChunkTicks<String> restored = ScheduledTickCapture.restore(new ChunkPos(0, 0), List.of(second, first));

		assertEquals(List.of(first, second), List.of(restored.poll(), restored.poll()));
	}

	@Test
	void restoresDuplicateGuard() {
		ScheduledTick<String> original = tick(5, TickPriority.NORMAL, 2);
		LevelChunkTicks<String> restored = ScheduledTickCapture.restore(new ChunkPos(0, 0), List.of(original));

		restored.schedule(tick(6, TickPriority.HIGH, 8));

		assertEquals(1, restored.count());
	}

	@Test
	void rejectsDuplicateTickInSnapshot() {
		List<ScheduledTick<String>> ticks = List.of(
			tick(5, TickPriority.NORMAL, 2), tick(6, TickPriority.HIGH, 8));

		assertThrows(IllegalArgumentException.class, () -> ScheduledTickCapture.restore(new ChunkPos(0, 0), ticks));
	}

	@Test
	void rejectsScheduledTickOutsideDestinationChunk() {
		ScheduledTick<String> tick = tick(5, TickPriority.NORMAL, 2);

		assertThrows(IllegalArgumentException.class, () ->
			ScheduledTickCapture.restore(new ChunkPos(-1, 0), List.of(tick)));
	}

	@Test
	void decodesScheduledTickWithoutLosingAbsoluteOrder() {
		ListTag snapshot = new ListTag();
		snapshot.add(savedSnapshotTick(TickPriority.HIGH.getValue()));

		var restored = ScheduledTickCapture.restore(new ChunkPos(0, 0), snapshot, id -> id.toString());

		assertEquals(tick(80L, TickPriority.HIGH, Long.MAX_VALUE - 1), restored.poll());
	}

	@Test
	void rejectsUnknownScheduledTickPriority() {
		ListTag snapshot = new ListTag();
		snapshot.add(savedSnapshotTick(100));

		assertThrows(IllegalArgumentException.class, () ->
			ScheduledTickCapture.restore(new ChunkPos(0, 0), snapshot, id -> id.toString()));
	}

	@Test
	void rejectsCoercedScheduledTickCoordinate() {
		ListTag snapshot = new ListTag();
		CompoundTag tick = savedSnapshotTick(TickPriority.NORMAL.getValue());
		tick.putLong("x", 1L);
		snapshot.add(tick);

		assertThrows(IllegalArgumentException.class, () ->
			ScheduledTickCapture.restore(new ChunkPos(0, 0), snapshot, id -> id.toString()));
	}

	@Test
	void schedulesNewTickInDrainOrderAfterRestore() {
		LevelChunkTicks<String> restored = ScheduledTickCapture.restore(new ChunkPos(0, 0),
			List.of(tick(5, TickPriority.NORMAL, 9)));
		ScheduledTick<String> earlier = new ScheduledTick<>("minecraft:stone", new BlockPos(2, -2, 3),
			5, TickPriority.NORMAL, 1);

		restored.schedule(earlier);

		assertEquals(List.of(earlier, tick(5, TickPriority.NORMAL, 9)),
			List.of(restored.poll(), restored.poll()));
	}

	private static CompoundTag savedSnapshotTick(int priority) {
		CompoundTag tick = new CompoundTag();
		tick.putString("target", "minecraft:stone");
		tick.putInt("x", 1);
		tick.putInt("y", -2);
		tick.putInt("z", 3);
		tick.putLong("due_tick", 80L);
		tick.putInt("priority", priority);
		tick.putLong("order", Long.MAX_VALUE - 1);
		return tick;
	}

}
