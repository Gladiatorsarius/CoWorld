package gladiatorsarius.coworld.common.cyclesync;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CycleResendHistoryTest {
	@Test
	void exactAgeEvictsAndGapReturnsSnapshotRatherThanPartialRange() {
		var history = new CycleResendHistory(5, 10);
		history.retain(1, new byte[]{1}, 3, 100);
		history.retain(2, new byte[]{2}, 3, 101);
		assertEquals(2, history.resend(1, 2, 104).orElseThrow().size());
		assertTrue(history.resend(1, 2, 105).isEmpty());
		assertArrayEquals(new byte[]{2}, history.resend(2, 2, 105).orElseThrow().getFirst().encoded());
	}

	@Test
	void bytePressureEvictsWholeBatchesAndOversizeDoesNotDisplaceSmallerBatch() {
		var history = new CycleResendHistory(20, 5);
		history.retain(1, new byte[]{1, 2}, 3, 100);
		history.retain(2, new byte[]{3, 4}, 3, 100);
		assertFalse(history.retain(3, new byte[]{5}, 6, 100));
		assertTrue(history.resend(1, 2, 100).isEmpty());
		assertTrue(history.resend(2, 3, 100).isEmpty());
		assertArrayEquals(new byte[]{3, 4}, history.resend(2, 2, 100).orElseThrow().getFirst().encoded());
	}

	@Test
	void retainsTheWholeImmutableEncodedBatch() {
		var history = new CycleResendHistory(20, 5);
		byte[] source = {1, 2};
		history.retain(1, source, 3, 100);
		source[0] = 9;
		var batch = history.resend(1, 1, 100).orElseThrow().getFirst();
		batch.encoded()[1] = 9;
		assertArrayEquals(new byte[]{1, 2}, batch.encoded());
		assertFalse(history.retain(1, new byte[]{9}, 1, 102));
	}

	@Test
	void aLimitOfOneIsAllowedAndABatchThatExactlyFillsTheBudgetIsKept() {
		var history = new CycleResendHistory(1, 1);
		assertTrue(history.retain(1, new byte[]{1}, 1, 100));
		assertArrayEquals(new byte[]{1}, history.resend(1, 1, 100).orElseThrow().getFirst().encoded());
		assertThrows(IllegalArgumentException.class, () -> new CycleResendHistory(0, 1));
		assertThrows(IllegalArgumentException.class, () -> new CycleResendHistory(1, 0));
	}

	@Test
	void aBatchThatExactlyFillsTheRemainingBudgetEvictsNothing() {
		var history = new CycleResendHistory(100, 5);
		history.retain(1, new byte[]{1, 2}, 3, 100);
		assertTrue(history.retain(2, new byte[]{3}, 2, 100), "a batch that fits the rest of the budget was refused");

		assertEquals(2, history.resend(1, 2, 100).orElseThrow().size(), "an exact fit evicted a batch it did not need to");
	}

	@Test
	void aZeroTickIsAcceptedAndCannotRewindTheClock() {
		var history = new CycleResendHistory(5, 10);
		history.retain(1, new byte[]{1}, 1, 100);

		history.advanceClock(0);

		assertArrayEquals(new byte[]{1}, history.resend(1, 1, 100).orElseThrow().getFirst().encoded());
		assertThrows(IllegalArgumentException.class, () -> history.advanceClock(-1));
	}
}
