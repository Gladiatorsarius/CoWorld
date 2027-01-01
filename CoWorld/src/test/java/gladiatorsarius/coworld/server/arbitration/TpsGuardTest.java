package gladiatorsarius.coworld.server.arbitration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TpsGuardTest {
	private static final TpsGuard GUARD = new TpsGuard(20, 100);

	@Test
	void waitsForTheFullRealServerWindow() {
		assertEquals(0, GUARD.reductionAfterSample(0, 99, 4_950_000_000L, 0));
	}

	@Test
	void rateEqualToMinimumDoesNotReduceRadius() {
		assertEquals(0, GUARD.reductionAfterSample(0, 100, 5_000_000_000L, 100));
	}

	@Test
	void usesActualElapsedTimeAndLowersRadiusOneChunkPerFailedWindow() {
		int first = GUARD.reductionAfterSample(0, 100, 5_000_000_001L, 100);
		int second = GUARD.reductionAfterSample(first, 100, 6_000_000_000L, 100);

		assertEquals(1, first);
		assertEquals(2, second);
	}

	@Test
	void successfulWindowsAndDistanceChangesDoNotClearSessionReduction() {
		int reduction = GUARD.reductionAfterSample(2, 100, 4_000_000_000L, 90);

		assertEquals(2, reduction);
		assertEquals(2, TpsGuard.effectiveRadius(4, 8, reduction));
		assertEquals(1, TpsGuard.effectiveRadius(10, 3, reduction));
	}

	@Test
	void clampsEffectiveRadiusAtZero() {
		assertEquals(0, TpsGuard.effectiveRadius(1, 8, 2));
	}

	@Test
	void aGuardOfZeroMinimumTpsIsAllowedAndAZeroWindowIsNot() {
		new TpsGuard(0, 1);

		assertThrows(IllegalArgumentException.class, () -> new TpsGuard(0, 0));
		assertThrows(IllegalArgumentException.class, () -> new TpsGuard(-1, 1));
	}

	@Test
	void aCompleteWindowWithoutElapsedTimeIsRejected() {
		// The reason matters: a window that closed with no time in it is a different fault from a bad sample.
		IllegalArgumentException failure = assertThrows(IllegalArgumentException.class,
			() -> GUARD.reductionAfterSample(0, 100, 0, 100));

		assertTrue(failure.getMessage().contains("without elapsed time"), failure.getMessage());
	}

	@Test
	void aReductionAtTheMaximumStaysThere() {
		assertEquals(Integer.MAX_VALUE,
			GUARD.reductionAfterSample(Integer.MAX_VALUE, 100, 1_000_000_000L, 0));
	}

	@Test
	void aSampleInsideTheWindowLeavesTheReductionAlone() {
		assertEquals(3, GUARD.reductionAfterSample(3, 99, 0, 0));
		assertEquals(2, GUARD.reductionAfterSample(2, 0, 0, 0), "a window that has not aged changes nothing");
	}

	@Test
	void everyNegativeSampleIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> GUARD.reductionAfterSample(-1, 100, 1, 0));
		assertThrows(IllegalArgumentException.class, () -> GUARD.reductionAfterSample(0, -1, 1, 0));
		assertThrows(IllegalArgumentException.class, () -> GUARD.reductionAfterSample(0, 100, -1, 0));
		assertThrows(IllegalArgumentException.class, () -> GUARD.reductionAfterSample(0, 100, 1, -1));
	}

	@Test
	void aNegativeRadiusInputIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> TpsGuard.effectiveRadius(-1, 8, 0));
		assertThrows(IllegalArgumentException.class, () -> TpsGuard.effectiveRadius(4, -1, 0));
		assertThrows(IllegalArgumentException.class, () -> TpsGuard.effectiveRadius(4, 8, -1));
	}

	@Test
	void theEffectiveRadiusNeverLeavesTheSimulationDistanceOrGoesBelowZero() {
		assertEquals(0, TpsGuard.effectiveRadius(0, 8, 0), "a zero simulation distance stays zero");
		assertEquals(4, TpsGuard.effectiveRadius(4, 8, 0), "the whole distance is kept with no reduction");
		assertEquals(3, TpsGuard.effectiveRadius(4, 3, 0), "the maximum radius caps the distance");
		assertEquals(0, TpsGuard.effectiveRadius(4, 0, 0), "a zero maximum radius leaves nothing");
	}

	@Test
	void rejectsPoolingMultipleWindowsIntoOneSample() {
		assertThrows(IllegalArgumentException.class, () -> GUARD.reductionAfterSample(0, 200, 10_000_000_000L, 200));
	}
}
