package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerPosition;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerPositionRelayTest {
	private static final UUID PLAYER = new UUID(0, 301);
	private static final UUID OTHER_SESSION = UUID.randomUUID();
	private static final UUID SESSION = new UUID(0, 302);
	private static final UUID OTHER = new UUID(0, 303);

	private final PlayerFreeze freeze = new PlayerFreeze();
	private final PlayerPositionRelay relay = new PlayerPositionRelay(freeze);
	private final List<PlayerPosition> applied = new ArrayList<>();

	{
		freeze.setEnabled(true);
	}

	@Test
	void aPositionForAPlayerNobodyFrozeIsDropped() {
		assertEquals(PlayerPositionRelay.Result.DROPPED_NOT_FROZEN, relay.accept(position(SESSION, 1L), applied::add));
		assertTrue(applied.isEmpty(), "a position was applied for a player no child is authoritative for");
	}

	@Test
	void aPositionFromAnotherSessionIsDropped() {
		freeze.freeze(PLAYER, SESSION, 1L);

		assertEquals(PlayerPositionRelay.Result.DROPPED_WRONG_SESSION,
			relay.accept(position(OTHER, 1L), applied::add));
		assertTrue(applied.isEmpty(), "a session that is not the owner moved the player");
	}

	@Test
	void anOlderTickIsDroppedAndANewerOneApplied() {
		freeze.freeze(PLAYER, SESSION, 1L);
		assertEquals(PlayerPositionRelay.Result.APPLIED, relay.accept(position(SESSION, 5L), applied::add));

		assertEquals(PlayerPositionRelay.Result.DROPPED_STALE, relay.accept(position(SESSION, 4L), applied::add));
		assertEquals(PlayerPositionRelay.Result.DROPPED_STALE, relay.accept(position(SESSION, 5L), applied::add),
			"the same tick was applied twice");
		assertEquals(PlayerPositionRelay.Result.APPLIED, relay.accept(position(SESSION, 6L), applied::add));

		assertEquals(2, applied.size(), "a stale position reached the client");
	}

	@Test
	void aSecondFreezeStartsTheHistoryAgain() {
		// The blocker: a player frozen for one child, brought home, and frozen for another child whose game time is
		// lower. Nothing forgets the first visit, so the second one's positions are compared against the first's.
		freeze.freeze(PLAYER, SESSION, 1L);
		assertEquals(PlayerPositionRelay.Result.APPLIED, relay.accept(position(SESSION, 900L), applied::add));

		freeze.unfreeze(PLAYER, PlayerFreeze.Reason.CHILD_GONE);
		freeze.freeze(PLAYER, OTHER_SESSION, 2L);

		assertEquals(PlayerPositionRelay.Result.APPLIED, relay.accept(position(OTHER_SESSION, 2L), applied::add),
			"the second visit's positions were dropped as stale against the first visit's ticks");
	}

	@Test
	void forgettingAPlayerStartsTheirHistoryAgain() {
		freeze.freeze(PLAYER, SESSION, 1L);
		relay.accept(position(SESSION, 9L), applied::add);

		relay.forget(PLAYER);

		assertEquals(0, relay.remembered());
		assertEquals(PlayerPositionRelay.Result.APPLIED, relay.accept(position(SESSION, 2L), applied::add),
			"a player unfrozen and frozen again could not be moved by an earlier tick");
	}

	/** One position for this player, from that session, at that tick. */
	@Test
	void rememberedCountsThePlayersHeldAndClearDropsThem() {
		freeze.freeze(PLAYER, SESSION, 1L);
		relay.accept(position(SESSION, 9L), applied::add);

		assertEquals(1, relay.remembered());

		relay.clear();

		assertEquals(0, relay.remembered(), "a cleared relay still holds a player");
	}

	private static PlayerPosition position(UUID session, long tick) {
		return new PlayerPosition(session, PLAYER, tick, 0.0, 64.0, 0.0, 0.0f, 0.0f);
	}
}
