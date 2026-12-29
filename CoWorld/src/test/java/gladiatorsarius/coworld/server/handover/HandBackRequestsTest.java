package gladiatorsarius.coworld.server.handover;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandBackRequestsTest {
	private static final UUID SESSION = new UUID(0L, 31L);
	private static final UUID OTHER = new UUID(0L, 32L);

	private final HandBackRequests requests = new HandBackRequests();

	@Test
	void oneSessionIsRecordedOnceHoweverOftenItIsRaised() {
		requests.sustainedHighPing(SESSION, 900L, 120);
		requests.sustainedHighPing(SESSION, 800L, 120);
		requests.noReach(SESSION);

		assertTrue(requests.waiting());
		assertEquals(List.of(SESSION), requests.drain(), "a repeated trigger is one request, not three");
		assertFalse(requests.waiting(), "the drain empties the queue");
	}

	@Test
	void aTriggerForNoSessionRecordsNothing() {
		requests.sustainedHighPing(null, 900L, 120);
		requests.noReach(null);

		assertFalse(requests.waiting());
		assertTrue(requests.drain().isEmpty());
	}

	@Test
	void aHandBackInProgressIsDrainedAgainButIsNotAFreshRequest() {
		requests.sustainedHighPing(SESSION, 900L, 120);
		assertEquals(List.of(SESSION), requests.drain());

		requests.continues(SESSION);

		assertFalse(requests.waiting(), "a hand-back in progress is not a new trigger");
		assertEquals(List.of(SESSION), requests.drain(), "it is still work for the next tick");
	}

	@Test
	void aTriggerDuringAContinuationIsActedOnOnce() {
		requests.continues(SESSION);
		requests.noReach(SESSION);

		assertEquals(List.of(SESSION), requests.drain(), "one session is one entry in one drain");
	}

	@Test
	void twoSessionsAreDrainedInTheOrderTheyWereRaised() {
		requests.sustainedHighPing(SESSION, 900L, 120);
		requests.noReach(OTHER);

		assertEquals(List.of(SESSION, OTHER), requests.drain());
	}

	@Test
	void clearingForgetsRequestsAndContinuations() {
		requests.sustainedHighPing(SESSION, 900L, 120);
		requests.continues(OTHER);

		requests.clear();

		assertFalse(requests.waiting());
		assertTrue(requests.drain().isEmpty(), "a stopped server keeps no hand-back");
	}
}
