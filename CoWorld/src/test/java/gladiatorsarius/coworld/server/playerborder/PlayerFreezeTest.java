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

	@Test
	void aSessionEndingLiftsOnlyItsOwnPlayers() {
		var freeze = new PlayerFreeze();
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		UUID ended = new UUID(0, 5);
		freeze.freeze(first, ended, 1L);
		freeze.freeze(second, ended, 2L);
		freeze.freeze(other, new UUID(0, 6), 3L);

		assertEquals(2, freeze.unfreezeSession(ended, PlayerFreeze.Reason.CHILD_GONE));
		assertFalse(freeze.frozen(first));
		assertFalse(freeze.frozen(second));
		assertTrue(freeze.frozen(other), "a player frozen for another session was unfrozen");
		assertEquals(0, freeze.unfreezeSession(ended, PlayerFreeze.Reason.CHILD_GONE),
			"a second end of the same session lifted something again");
	}

	@Test
	void aChildGoneUnfreezeLeavesNoPlayerFrozen() {
		var freeze = new PlayerFreeze();
		UUID player = UUID.randomUUID();
		UUID ended = new UUID(0, 7);
		freeze.freeze(player, ended, 9L);

		freeze.unfreezeSession(ended, PlayerFreeze.Reason.CHILD_GONE);

		assertFalse(freeze.frozen(player));
		assertEquals(0, freeze.frozenPlayers());
	}
}
