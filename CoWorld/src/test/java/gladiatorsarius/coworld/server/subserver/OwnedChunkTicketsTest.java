package gladiatorsarius.coworld.server.subserver;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnedChunkTicketsTest {
	@Test
	void forcesEachOwnedChunkOnce() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();

		assertTrue(tickets.retain(7L));
		assertTrue(tickets.retain(9L));

		assertArrayEquals(new long[]{7L, 9L}, tickets.takeToForce());
		assertEquals(0, tickets.takeToForce().length);
	}

	@Test
	void refusesToOwnAChunkTwice() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();
		tickets.retain(7L);

		assertFalse(tickets.retain(7L));
		assertEquals(1, tickets.ownedCount());
	}

	@Test
	void releasesAChunkThatWasForced() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();
		tickets.retain(7L);
		tickets.takeToForce();

		assertTrue(tickets.release(7L));
		assertArrayEquals(new long[]{7L}, tickets.takeToRelease());
		assertEquals(0, tickets.takeToRelease().length);
	}

	@Test
	void ignoresReleasingAChunkItNeverOwned() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();

		assertFalse(tickets.release(7L));
		assertEquals(0, tickets.takeToRelease().length);
	}

	@Test
	void doesNotReleaseAChunkThatIsStillOwned() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();
		tickets.retain(7L);
		tickets.takeToForce();

		assertEquals(0, tickets.takeToRelease().length);
	}

	@Test
	void forcesAChunkAgainAfterItWasReleased() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();
		tickets.retain(7L);
		tickets.takeToForce();
		tickets.release(7L);
		tickets.takeToRelease();

		tickets.retain(7L);

		assertArrayEquals(new long[]{7L}, tickets.takeToForce());
	}

	@Test
	void reportsMembership() {
		OwnedChunkTickets tickets = new OwnedChunkTickets();

		tickets.retain(7L);

		assertTrue(tickets.isOwned(7L));
		assertFalse(tickets.isOwned(8L));
	}
}
