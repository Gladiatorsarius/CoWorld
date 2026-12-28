package gladiatorsarius.coworld.server.playerborder;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerFreezeTest {
	private static final UUID PLAYER = new UUID(0, 101);
	private static final UUID SESSION = new UUID(0, 102);

	private final PlayerFreeze freeze = new PlayerFreeze();

	@Test
	void aFrozenPlayerIsNotPublishedAndIsFrozenOnce() {
		assertFalse(freeze.frozen(PLAYER));

		assertTrue(freeze.freeze(PLAYER, SESSION, 1L), "the first freeze is the one that happens");
		assertTrue(freeze.frozen(PLAYER));
		assertFalse(freeze.freeze(PLAYER, SESSION, 1L), "the same ticket does not freeze them twice");
		assertEquals(1, freeze.frozenPlayers());
	}

	@Test
	void aNewTicketReplacesTheFreezeItFound() {
		freeze.freeze(PLAYER, SESSION, 1L);

		assertTrue(freeze.freeze(PLAYER, SESSION, 2L));

		assertEquals(1, freeze.frozenPlayers(), "one player, one freeze, whatever the ticket");
		assertTrue(freeze.frozen(PLAYER));
	}

	@Test
	void everyReasonLiftsTheFreeze() {
		for (var reason : PlayerFreeze.Reason.values()) {
			freeze.freeze(PLAYER, SESSION, 1L);

			assertTrue(freeze.unfreeze(PLAYER, reason), "the freeze is lifted for " + reason);
			assertFalse(freeze.frozen(PLAYER), "the player is published again after " + reason);
		}
		assertEquals(0, freeze.frozenPlayers(), "no path leaves a player frozen");
	}

	@Test
	void unfreezingAPlayerWhoIsNotFrozenDoesNothing() {
		assertFalse(freeze.unfreeze(PLAYER, PlayerFreeze.Reason.CHILD_GONE));
		assertEquals(0, freeze.frozenPlayers());
	}

	@Test
	void aReclaimLiftsEveryFreeze() {
		freeze.freeze(PLAYER, SESSION, 1L);
		freeze.freeze(new UUID(0, 103), SESSION, 2L);

		assertEquals(2, freeze.reclaim(PlayerFreeze.Reason.RECLAIMED));

		assertEquals(0, freeze.frozenPlayers());
		assertFalse(freeze.frozen(PLAYER));
	}
}
