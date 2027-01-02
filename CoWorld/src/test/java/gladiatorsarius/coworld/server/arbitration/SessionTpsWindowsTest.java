package gladiatorsarius.coworld.server.arbitration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class SessionTpsWindowsTest {
	private static final UUID ALICE = new UUID(0, 1);
	private static final long FIVE_SECONDS = 5_000_000_000L;
	private final SessionTpsWindows windows = new SessionTpsWindows(new TpsGuard(20, 100));

	@Test
	void theFirstSightingOpensAWindowInsteadOfMeasuring() {
		assertTrue(windows.tick(100, 0, Set.of(ALICE), session -> 500).isEmpty());
		assertTrue(windows.measuring(ALICE));
	}

	@Test
	void aWindowThatHeldTheMinimumAddsNoReduction() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);

		var closed = windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 620);

		assertEquals(1, closed.size());
		assertFalse(closed.getFirst().failed());
		assertEquals(0, closed.getFirst().reduction());
		assertEquals(120, closed.getFirst().completedTicks());
		assertEquals(0, windows.reduction(ALICE));
	}

	@Test
	void aWindowBelowTheMinimumAddsOneChunkOfReduction() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);

		var closed = windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 550);

		assertTrue(closed.getFirst().failed());
		assertEquals(1, closed.getFirst().reduction());
		assertEquals(50, closed.getFirst().completedTicks());
		assertEquals(1, windows.reduction(ALICE));
	}

	@Test
	void aLaterGoodWindowDoesNotGiveTheReductionBack() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);
		windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 550);

		var closed = windows.tick(300, 2 * FIVE_SECONDS, Set.of(ALICE), session -> 700);

		assertFalse(closed.getFirst().failed());
		assertEquals(1, closed.getFirst().reduction());
	}

	@Test
	void aSecondFailedWindowAddsASecondChunk() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);
		windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 550);

		var closed = windows.tick(300, 2 * FIVE_SECONDS, Set.of(ALICE), session -> 600);

		assertTrue(closed.getFirst().failed());
		assertEquals(2, closed.getFirst().reduction());
	}

	@Test
	void aSessionWhoseNewestCompletedTickIsZeroIsMeasured() {
		windows.tick(100, 0, Set.of(ALICE), session -> 0);

		assertTrue(windows.measuring(ALICE),
			"a completed tick of zero is a lane that has completed nothing yet, not a session without one");
	}

	@Test
	void aWindowThatMeasuredNothingIsStillAWindow() {
		var window = new SessionTpsWindows.Window(ALICE, 0, false, 0, 0);

		assertFalse(window.reduced(), "a window that added no reduction says so");
		assertEquals(0, window.reduction());
	}

	@Test
	void aFailedWindowReportsThatItReduced() {
		var window = new SessionTpsWindows.Window(ALICE, 1, true, 10, 1);

		assertTrue(window.reduced(), "a window that added a chunk of reduction says so");
	}

	@Test
	void aSessionWithoutALaneIsNotMeasuredAndLosesItsWindow() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);

		assertTrue(windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> -1).isEmpty());
		assertFalse(windows.measuring(ALICE));
	}

	@Test
	void aSessionThatLeftIsForgottenSoItStartsAFreshWindow() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);
		assertTrue(windows.tick(150, 0, Set.of(), session -> 500).isEmpty());
		assertFalse(windows.measuring(ALICE));

		windows.tick(160, 0, Set.of(ALICE), session -> 900);

		assertTrue(windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 950).isEmpty(),
			"the new window is only forty ticks old");
	}

	@Test
	void aWindowThatSkippedPastItsLengthIsRestartedRatherThanSampled() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);

		assertTrue(windows.tick(250, FIVE_SECONDS, Set.of(ALICE), session -> 550).isEmpty());
		assertTrue(windows.measuring(ALICE));
		assertEquals(0, windows.reduction(ALICE));
	}

	@Test
	void aSessionThatLeftAlsoLosesItsReduction() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);
		windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 550);
		assertEquals(1, windows.reduction(ALICE));

		windows.tick(300, 2 * FIVE_SECONDS, Set.of(), session -> 550);

		assertEquals(0, windows.reduction(ALICE), "a session that left is forgotten, reduction included");
	}

	@Test
	void aWindowThatMeasuredNoElapsedTimeIsNotSampled() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);

		assertTrue(windows.tick(200, 0, Set.of(ALICE), session -> 550).isEmpty());
		assertEquals(0, windows.reduction(ALICE));
	}

	@Test
	void clearingForgetsEveryWindowAndReduction() {
		windows.tick(100, 0, Set.of(ALICE), session -> 500);
		windows.tick(200, FIVE_SECONDS, Set.of(ALICE), session -> 550);

		windows.clear();

		assertFalse(windows.measuring(ALICE));
		assertEquals(0, windows.reduction(ALICE));
	}
}
