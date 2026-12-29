package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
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
	void refusesMoreInChunkRowsThanOneUnitMayCarry() {
		List<BlockEventData> queue = new ArrayList<>();
		for (int i = 0; i <= BlockEventCapture.MAX_EVENTS; i++) queue.add(event(1, i));
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();

		// The capture enforces the same cap the install refuses with, and it counts before the writer opens the list,
		// so a queue this large never reaches a block id and never leaves a half-written row behind.
		var refused = assertThrows(IllegalArgumentException.class, () ->
			BlockEventCapture.write(queue, 0, 0, event -> {
				throw new AssertionError("no row may be written past the cap");
			}, writer));
		assertTrue(refused.getMessage().contains("over " + BlockEventCapture.MAX_EVENTS), refused.getMessage());
	}

	@Test
	void countsOnlyRowsOfTheCapturedChunkAgainstTheCap() {
		List<BlockEventData> inChunk = new ArrayList<>();
		for (int i = 0; i < BlockEventCapture.MAX_EVENTS; i++) inChunk.add(event(1, i));
		List<BlockEventData> withForeignRow = new ArrayList<>(inChunk);
		withForeignRow.add(event(16, 0));

		assertEquals(hex(inChunk), hex(withForeignRow),
			"a row outside the captured chunk is skipped, so it cannot count against the cap");
	}

	@Test
	void plansOnlyTargetEventsInCapturedOrderAndKeepsForeignOrder() {
		BlockEventData stale = event(-1, 0);
		BlockEventData outsideFirst = event(0, 1);
		BlockEventData outsideSecond = event(16, 2);
		BlockEventData first = event(-2, 1);
		BlockEventData second = event(-2, 2);
		var queue = List.of(outsideFirst, stale, outsideSecond);

		var result = BlockEventCapture.replacementOrder(queue, new ChunkPos(-1, 0), List.of(second, first));

		assertEquals(List.of(outsideFirst, outsideSecond, second, first), result);
	}

	@Test
	void rejectsOutsideEventBeforePreparingReplacement() {
		List<BlockEventData> queue = List.of(event(-1, 0));
		List<BlockEventData> snapshot = List.of(event(-2, 1), event(0, 2));

		assertThrows(IllegalArgumentException.class, () ->
			BlockEventCapture.replacementOrder(queue, new ChunkPos(-1, 0), snapshot));
	}

	@Test
	void rejectsIdenticalCapturedRowsRatherThanSilentlyDeduplicating() {
		List<BlockEventData> snapshot = List.of(event(-2, 1), event(-2, 1));

		var failure = assertThrows(IllegalArgumentException.class, () ->
			BlockEventCapture.replacementOrder(List.of(), new ChunkPos(-1, 0), snapshot));

		assertEquals("duplicate captured block event", failure.getMessage());
	}

	@Test
	void acceptsEmptyCaptureAndRetainsForeignEvents() {
		var first = event(0, 0);
		var second = event(16, 0);

		var result = BlockEventCapture.replacementOrder(List.of(first, event(-1, 0), second), new ChunkPos(-1, 0), List.of());

		assertEquals(List.of(first, second), result);
	}

	@Test
	void rejectsNonEmptyRescheduleQueue() {
		List<BlockEventData> reschedule = List.of(new BlockEventData(BlockPos.ZERO, null, 0, 0));

		// adapter.md's fail-closed table declines a non-empty reschedule queue: nothing has been written when it is
		// seen, so it refuses the snapshot rather than reporting a state the writer got itself into.
		var failure = assertThrows(IllegalArgumentException.class,
			() -> BlockEventCapture.requireEmptyReschedule(reschedule));
		assertEquals("block events to reschedule", failure.getMessage());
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

	@Test
	void refusesMoreRowsThanOneUnitMayCarry() {
		ListTag snapshot = new ListTag();
		for (int i = 0; i <= BlockEventCapture.MAX_EVENTS; i++) snapshot.add(savedEvent("minecraft:chest"));

		var refused = assertThrows(IllegalArgumentException.class,
			() -> BlockEventCapture.decode(snapshot, id -> {
				throw new AssertionError("registry must not be queried past the cap");
			}));
		assertTrue(refused.getMessage().contains("over " + BlockEventCapture.MAX_EVENTS), refused.getMessage());
	}

	@Test
	void allowsExactlyTheCap() {
		ListTag snapshot = new ListTag();
		for (int i = 0; i < BlockEventCapture.MAX_EVENTS; i++) snapshot.add(savedEvent("minecraft:chest"));

		// The resolver throws before any row is decoded, so reaching it is the proof that the size check let the
		// boundary through: a cap of MAX_EVENTS rows is legal, MAX_EVENTS + 1 is not.
		assertThrows(AssertionError.class, () -> BlockEventCapture.decode(snapshot, id -> {
			throw new AssertionError("reached the registry, so the cap allowed the rows");
		}));
	}

	@Test
	void decodesAnEmptyListWithoutTouchingTheRegistry() {
		assertTrue(BlockEventCapture.decode(new ListTag(), id -> {
			throw new AssertionError("an empty snapshot must not resolve a block");
		}).isEmpty());
	}

	private static String hex(List<BlockEventData> queue) {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		BlockEventCapture.write(queue, 0, 0, event -> "minecraft:chest", writer);
		writer.end();
		return HexFormat.of().formatHex(writer.toByteArray());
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
