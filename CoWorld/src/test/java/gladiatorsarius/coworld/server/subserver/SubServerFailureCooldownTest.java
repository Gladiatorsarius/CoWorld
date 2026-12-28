package gladiatorsarius.coworld.server.subserver;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerFailureCooldownTest {
	private static final UUID SESSION = new UUID(0L, 0xAA);
	private static final UUID OTHER_SESSION = new UUID(0L, 0xBB);
	private static final long BASE = SubServerFailureCooldown.BASE_TICKS;
	private static final long CAP = SubServerFailureCooldown.CAP_TICKS;
	private static final long HEALTHY = SubServerFailureCooldown.HEALTHY_TICKS;

	@Test
	void aSessionWithNoFailuresIsOfferedWork() {
		assertTrue(new SubServerFailureCooldown().allows(SESSION, 0L));
	}

	@Test
	void aFailureHoldsOffersBackForTheBaseDelay() {
		var cooldown = new SubServerFailureCooldown();

		long until = cooldown.recordFailure(SESSION, 100L);

		assertEquals(100L + BASE, until);
		assertFalse(cooldown.allows(SESSION, 100L));
		assertFalse(cooldown.allows(SESSION, until - 1L));
		assertTrue(cooldown.allows(SESSION, until));
	}

	@Test
	void eachFurtherFailureDoublesTheWaitUpToTheCap() {
		var cooldown = new SubServerFailureCooldown();
		long[] expected = {BASE, 2 * BASE, 4 * BASE, 8 * BASE, CAP, CAP};
		long now = 0L;
		for (int failure = 1; failure <= expected.length; failure++) {
			long until = cooldown.recordFailure(SESSION, now);
			assertEquals(now + expected[failure - 1], until, "wait after failure " + failure);
			assertEquals(failure, cooldown.failures(SESSION));
			now = until;
		}
	}

	@Test
	void aLongRunOfFailuresNeverPassesTheCap() {
		var cooldown = new SubServerFailureCooldown();
		long now = 0L;
		for (int failure = 1; failure <= 30; failure++) {
			now = cooldown.recordFailure(SESSION, now);
		}
		assertEquals(30, cooldown.failures(SESSION));
		assertEquals(now + CAP, cooldown.recordFailure(SESSION, now), "the wait stays at the cap");
	}

	@Test
	void aHealthyPeriodStartsTheSessionOver() {
		var cooldown = new SubServerFailureCooldown();
		long firstUntil = cooldown.recordFailure(SESSION, 0L);
		assertEquals(1, cooldown.failures(SESSION));

		long healthyAt = firstUntil + HEALTHY;

		assertTrue(cooldown.allows(SESSION, healthyAt), "a session that stopped failing is healthy again");
		assertEquals(0, cooldown.failures(SESSION), "the count starts over");
		assertEquals(healthyAt + BASE, cooldown.recordFailure(SESSION, healthyAt),
			"and the next failure waits the base delay again");
	}

	@Test
	void aHealthyPeriodEndsEvenAWaitedOutHoldBack() {
		var cooldown = new SubServerFailureCooldown();
		long now = 0L;
		// Four failures reach a hold-back longer than the healthy period, so the two rules disagree here.
		for (int failure = 1; failure <= 4; failure++) {
			now = cooldown.recordFailure(SESSION, now);
		}
		assertEquals(4, cooldown.failures(SESSION));

		long lastFailure = now - 8 * BASE;
		assertFalse(cooldown.allows(SESSION, lastFailure + HEALTHY - 1L), "one tick short of the healthy period");
		assertTrue(cooldown.allows(SESSION, lastFailure + HEALTHY), "exactly the healthy period");
		assertEquals(0, cooldown.failures(SESSION));
	}

	@Test
	void aHoldBackIsMeasuredFromTheFailureNotFromTickZero() {
		var cooldown = new SubServerFailureCooldown();

		long until = cooldown.recordFailure(SESSION, 5_000L);

		assertEquals(5_000L + BASE, until);
		assertFalse(cooldown.allows(SESSION, 5_000L + 1L), "a late failure still holds the session back");
		assertTrue(cooldown.allows(SESSION, until));
	}

	@Test
	void oneSessionsFailuresDoNotHoldBackAnother() {
		var cooldown = new SubServerFailureCooldown();

		cooldown.recordFailure(SESSION, 10L);

		assertTrue(cooldown.allows(OTHER_SESSION, 10L), "a reconnecting player is a new session with no history");
	}

	@Test
	void forgettingASessionClearsItsHistory() {
		var cooldown = new SubServerFailureCooldown();
		cooldown.recordFailure(SESSION, 10L);

		cooldown.forget(SESSION);

		assertTrue(cooldown.allows(SESSION, 10L));
		assertEquals(0, cooldown.failures(SESSION));
	}
}
