package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduledTickClockTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(1 << 20, 32, 10_000);
	/** The logical tick the snapshot was captured at. */
	private static final long LOGICAL = 500L;
	/** The child level's own tick at the install. */
	private static final long CHILD = 20L;
	private static final long OFFSET = LOGICAL - CHILD;
	/** A tick due at logical M + n. */
	private static final long DUE_LOGICAL = LOGICAL + 7L;

	private static byte[] root(long blockDue, long fluidDue) {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("block_ticks");
		writer.addCompound()
			.putString("target", "minecraft:redstone_wire")
			.putInt("x", 1).putInt("y", 2).putInt("z", 3)
			.putLong("due_tick", blockDue)
			.putInt("priority", 0)
			.putLong("order", 4L)
			.end();
		writer.end();
		writer.beginList("fluid_ticks");
		writer.addCompound()
			.putString("target", "minecraft:water")
			.putInt("x", 4).putInt("y", 5).putInt("z", 6)
			.putLong("due_tick", fluidDue)
			.putInt("priority", 2)
			.putLong("order", 9L)
			.end();
		writer.end();
		return writer.end().toByteArray();
	}

	private static long due(byte[] canonical, String list, int index) {
		CompoundTag root = CanonicalReader.decodeRoot(canonical, LIMITS);
		return root.getList(list).orElseThrow().getCompound(index).orElseThrow().getLongOr("due_tick", -1L);
	}

	@Test
	void aTickDueAtLogicalMTimesNAndChildTicksLater() {
		byte[] snapshot = root(DUE_LOGICAL, DUE_LOGICAL + 1L);

		byte[] childClock = ScheduledTickClock.shifted(snapshot, -OFFSET, LIMITS);

		assertEquals(CHILD + 7L, due(childClock, "block_ticks", 0), "due n child ticks after the install");
		assertEquals(CHILD + 8L, due(childClock, "fluid_ticks", 0));
	}

	@Test
	void aZeroDeltaAnswersTheSameBytesAndLeavesTheInputAlone() {
		byte[] snapshot = root(DUE_LOGICAL, DUE_LOGICAL + 1L);

		byte[] same = ScheduledTickClock.shifted(snapshot, 0L, LIMITS);

		assertArrayEquals(snapshot, same, "a root already on the clock keeps its bytes, without a decode to prove it");
		assertTrue(snapshot != same, "and the answer is the caller's own copy, not the array it handed in");
	}

	@Test
	void aRootWithNoTicksKeepsItsOwnBytesEvenWhenTheDeltaIsNotZero() {
		// Nothing to move is a different answer from a moved root: the caller gets its own bytes back, unencoded.
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("block_ticks");
		writer.end();
		writer.beginList("fluid_ticks");
		writer.end();
		byte[] empty = writer.end().toByteArray();

		byte[] same = ScheduledTickClock.shifted(empty, -OFFSET, LIMITS);

		assertArrayEquals(empty, same, "a root with no due times cannot move, so its bytes are already the answer");
		assertTrue(empty != same, "and the answer is a copy, not the caller's array");
	}

	@Test
	void aCaptureOnTheChildClockIsReportedAtItsLogicalTick() {
		byte[] captured = root(CHILD + 7L, CHILD + 8L);

		byte[] logical = ScheduledTickClock.shifted(captured, OFFSET, LIMITS);

		assertEquals(DUE_LOGICAL, due(logical, "block_ticks", 0), "reported at M + n");
		assertEquals(DUE_LOGICAL + 1L, due(logical, "fluid_ticks", 0));
	}

	@Test
	void shiftingThereAndBackReturnsTheSameBytes() {
		byte[] snapshot = root(DUE_LOGICAL, DUE_LOGICAL + 1L);

		byte[] roundTrip = ScheduledTickClock.shifted(
			ScheduledTickClock.shifted(snapshot, -OFFSET, LIMITS), OFFSET, LIMITS);

		assertArrayEquals(snapshot, roundTrip);
	}

	@Test
	void aZeroShiftKeepsTheRootExactly() {
		byte[] snapshot = root(DUE_LOGICAL, DUE_LOGICAL + 1L);

		assertArrayEquals(snapshot, ScheduledTickClock.shifted(snapshot, 0L, LIMITS));
	}

	@Test
	void everythingButTheDueTimesIsLeftAlone() {
		byte[] snapshot = root(DUE_LOGICAL, DUE_LOGICAL + 1L);

		CompoundTag root = CanonicalReader.decodeRoot(
			ScheduledTickClock.shifted(snapshot, -OFFSET, LIMITS), LIMITS);

		var block = root.getList("block_ticks").orElseThrow().getCompound(0).orElseThrow();
		assertEquals("minecraft:redstone_wire", block.getStringOr("target", ""));
		assertEquals(1, block.getIntOr("x", -1));
		assertEquals(2, block.getIntOr("y", -1));
		assertEquals(3, block.getIntOr("z", -1));
		assertEquals(0, block.getIntOr("priority", -1));
		assertEquals(4L, block.getLongOr("order", -1L));
	}

	@Test
	void aRootWithoutItsQueuesIsRefused() {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("block_ticks").end();
		byte[] incomplete = writer.end().toByteArray();

		assertThrows(IllegalArgumentException.class,
			() -> ScheduledTickClock.shifted(incomplete, 1L, LIMITS));
	}

	@Test
	void aDueTimeThatOverflowsIsRefused() {
		byte[] snapshot = root(Long.MAX_VALUE, 1L);

		assertThrows(ArithmeticException.class, () -> ScheduledTickClock.shifted(snapshot, 1L, LIMITS));
	}

	@Test
	void refusesToWorkWithoutItsInputs() {
		assertThrows(NullPointerException.class, () -> ScheduledTickClock.shifted(null, 1L, LIMITS));
		assertThrows(NullPointerException.class, () -> ScheduledTickClock.shifted(root(1L, 1L), 1L, null));
		assertThrows(NullPointerException.class, () -> ScheduledTickClock.shift(null, 1L));
	}

	@Test
	void aScheduledTickThatIsNotACompoundIsRefused() {
		CompoundTag root = new CompoundTag();
		var blocks = new ListTag();
		blocks.add(StringTag.valueOf("not a tick"));
		root.put("block_ticks", blocks);
		root.put("fluid_ticks", new ListTag());

		assertThrows(IllegalArgumentException.class, () -> ScheduledTickClock.shift(root, 3L));
	}

	@Test
	void aShiftOfNothingReportsThatNothingMoved() {
		CompoundTag root = CanonicalReader.decodeRoot(root(DUE_LOGICAL, DUE_LOGICAL + 1L), LIMITS);

		assertFalse(ScheduledTickClock.shift(root, 0L), "a caller that only needs the bytes keeps the ones it has");
	}

	@Test
	void anEmptyQueueHasNothingToMove() {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginList("block_ticks").end();
		writer.beginList("fluid_ticks").end();
		CompoundTag root = CanonicalReader.decodeRoot(writer.end().toByteArray(), LIMITS);

		assertFalse(ScheduledTickClock.shift(root, 5L));
	}

	@Test
	void aShiftThatMovesADueTimeReportsIt() {
		CompoundTag root = CanonicalReader.decodeRoot(root(DUE_LOGICAL, DUE_LOGICAL + 1L), LIMITS);

		assertTrue(ScheduledTickClock.shift(root, -OFFSET));
		assertEquals(CHILD + 7L, root.getList("block_ticks").orElseThrow().getCompound(0).orElseThrow()
			.getLongOr("due_tick", -1L), "the root is moved in place");
	}
}
