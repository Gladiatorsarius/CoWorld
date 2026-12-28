package gladiatorsarius.coworld.server.sync;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The member filter a capture applies to a unit that carries entity groups.
 *
 * <p>The decision is about identities, so it is proven here with identities: the capture passes an entity's UUID, and
 * a unit with no groups must capture exactly the entities it always did.
 */
class ServerChunkCapturesWithoutTest {
	private static final UUID LEAD = new UUID(0L, 0x11);
	private static final UUID PASSENGER = new UUID(0L, 0x22);
	private static final UUID RESIDENT = new UUID(0L, 0x33);

	@Test
	void aMemberAGroupCarriesIsLeftOut() {
		var kept = ServerChunkCaptures.without(List.of(LEAD, PASSENGER, RESIDENT), id -> id, Set.of(LEAD, PASSENGER));

		assertEquals(List.of(RESIDENT), kept);
	}

	@Test
	void anEmptyCarrySetKeepsTheListItWasGiven() {
		var ids = List.of(RESIDENT);

		assertSame(ids, ServerChunkCaptures.without(ids, id -> id, Set.of()),
			"a unit without groups captures exactly the entities it always did");
	}

	@Test
	void aCarriedMemberThatIsNotHereChangesNothing() {
		var kept = ServerChunkCaptures.without(List.of(RESIDENT), id -> id, Set.of(LEAD));

		assertEquals(List.of(RESIDENT), kept);
	}

	@Test
	void everyMemberOfACarriedGroupGoes() {
		var kept = ServerChunkCaptures.without(List.of(LEAD, PASSENGER), id -> id, Set.of(LEAD, PASSENGER));

		assertEquals(List.of(), kept);
	}
}
