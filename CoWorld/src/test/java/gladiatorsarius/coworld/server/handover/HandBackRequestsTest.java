package gladiatorsarius.coworld.server.handover;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class HandBackRequestsTest {
	private static final UUID ALICE = new UUID(0, 1);
	private static final UUID BOB = new UUID(0, 2);
	private final HandBackRequests requests = new HandBackRequests();

	@Test
	void oneSessionIsRecordedOnceHoweverOftenItTripsTheThreshold() {
		requests.sustainedHighPing(ALICE, 90, 100);
		requests.sustainedHighPing(ALICE, 95, 100);

		assertTrue(requests.waiting());
		assertEquals(List.of(ALICE), requests.drain());
		assertFalse(requests.waiting(), "the drain empties the queue");
	}

	@Test
	void everySessionIsAnsweredInTheOrderItAsked() {
		requests.sustainedHighPing(BOB, 90, 100);
		requests.sustainedHighPing(ALICE, 90, 100);

		assertEquals(List.of(BOB, ALICE), requests.drain());
	}

	@Test
	void aRequestWithoutASessionIsIgnored() {
		requests.sustainedHighPing(null, 90, 100);

		assertFalse(requests.waiting());
	}

	@Test
	void clearingForgetsEveryRequest() {
		requests.sustainedHighPing(ALICE, 90, 100);

		requests.clear();

		assertFalse(requests.waiting());
		assertTrue(requests.drain().isEmpty());
	}
}
