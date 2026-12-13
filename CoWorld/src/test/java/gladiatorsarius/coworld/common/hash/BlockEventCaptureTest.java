package gladiatorsarius.coworld.common.hash;

import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockEventCaptureTest {
	@Test
	void writesEmptyList() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		BlockEventCapture.write(List.of(), 0, 0, event -> "minecraft:chest", writer);
		writer.end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000c626c6f636b5f6576656e74730900000000"), writer.toByteArray());
	}

	@Test
	void writesEventInInsertionOrderAndGoldenBytes() {
		BlockEventData in = new BlockEventData(new BlockPos(1, -2, 3), null, 4, 5);
		BlockEventData out = new BlockEventData(new BlockPos(16, 0, 0), null, 0, 0);
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		BlockEventCapture.write(List.of(in, out), 0, 0, event -> "minecraft:chest", writer);
		writer.end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a000000010000000c626c6f636b5f6576656e747309000000010a0000000600000005626c6f636b080000000f6d696e6563726166743a636865737400000007706172616d5f61030000000400000007706172616d5f62030000000500000001780300000001000000017903fffffffe000000017a0300000003"),
			writer.toByteArray());
	}

	@Test
	void replacesOnlyDestinationChunkEventsInCapturedOrder() {
		BlockEventData stale = event(-1, 0);
		BlockEventData outside = event(0, 0);
		BlockEventData first = event(-2, 1);
		BlockEventData second = event(-3, 2);
		var queue = new ObjectLinkedOpenHashSet<>(List.of(stale, outside));

		BlockEventCapture.replaceChunkEvents(queue, new ChunkPos(-1, 0), List.of(second, first, second));

		assertEquals(List.of(outside, second, first), List.copyOf(queue));
	}

	@Test
	void rejectsOutsideEventBeforeChangingDestinationQueue() {
		BlockEventData stale = event(-1, 0);
		var queue = new ObjectLinkedOpenHashSet<>(List.of(stale));
		List<BlockEventData> snapshot = List.of(event(-2, 1), event(0, 2));

		assertThrows(IllegalArgumentException.class, () ->
			BlockEventCapture.replaceChunkEvents(queue, new ChunkPos(-1, 0), snapshot));
		assertEquals(List.of(stale), List.copyOf(queue));
	}

	@Test
	void rejectsNonEmptyRescheduleQueue() {
		List<BlockEventData> reschedule = List.of(new BlockEventData(BlockPos.ZERO, null, 0, 0));

		assertThrows(IllegalStateException.class, () -> BlockEventCapture.requireEmptyReschedule(reschedule));
	}

	@Test
	void rejectsBlockEventWithCoercedCoordinates() {
		ListTag snapshot = new ListTag();
		CompoundTag event = savedEvent("minecraft:chest");
		event.putLong("x", -1);
		snapshot.add(event);

		assertThrows(IllegalArgumentException.class, () -> BlockEventCapture.decode(snapshot, id -> {
			throw new AssertionError("registry must not be queried for a malformed event");
		}));
	}

	@Test
	void rejectsUnknownBlockEventRegistryId() {
		ListTag snapshot = new ListTag();
		snapshot.add(savedEvent("example:missing"));

		assertThrows(IllegalArgumentException.class, () -> BlockEventCapture.decode(snapshot, id -> null));
	}

	private static CompoundTag savedEvent(String block) {
		CompoundTag event = new CompoundTag();
		event.putString("block", block);
		event.putInt("x", -1);
		event.putInt("y", 64);
		event.putInt("z", 0);
		event.putInt("param_a", 1);
		event.putInt("param_b", 2);
		return event;
	}

	private static BlockEventData event(int x, int param) {
		return new BlockEventData(new BlockPos(x, 64, 0), null, param, 0);
	}

	@Test
	void matchesNegativeChunkCoordinates() {
		assertTrue(BlockEventCapture.inChunk(new BlockPos(-1, 0, -16), -1, -1));
		assertTrue(BlockEventCapture.inChunk(new BlockPos(-16, 0, -1), -1, -1));
		assertFalse(BlockEventCapture.inChunk(new BlockPos(0, 0, 0), -1, -1));
	}
}
