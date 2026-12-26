package gladiatorsarius.coworld.server.arbitration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
	void rejectsPoolingMultipleWindowsIntoOneSample() {
		assertThrows(IllegalArgumentException.class, () -> GUARD.reductionAfterSample(0, 200, 10_000_000_000L, 200));
	}
}
