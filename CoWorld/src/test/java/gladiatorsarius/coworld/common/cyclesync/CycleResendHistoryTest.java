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

	/** A history of one tick and one byte is a history: the limit is refused below one, not at it. */
	@Test
	void acceptsTheSmallestLimitsItMayBeGiven() {
		var history = new CycleResendHistory(1, 1);
		assertTrue(history.retain(1, new byte[]{1}, 1, 0));
	}

	/** Tick zero is the first tick a real server reports, not a negative one. */
	@Test
	void acceptsTheFirstServerTick() {
		var history = new CycleResendHistory(5, 10);

		history.advanceClock(0);

		assertTrue(history.resend(1, 1, 0).isEmpty());
	}
}
