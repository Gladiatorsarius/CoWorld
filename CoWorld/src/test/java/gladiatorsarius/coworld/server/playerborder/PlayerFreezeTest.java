package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerFreezeTest {
	private static final UUID PLAYER = new UUID(0, 101);
	private static final UUID SESSION = new UUID(0, 102);

	private final PlayerFreeze freeze = enabledFreeze();

	@Test
	void theServersOwnTableIsAvailable() {
		assertNotNull(PlayerFreeze.server());
	}

	@Test
	void aCancelledTickIsCountedForThePlayerItStopped() {
		assertEquals(0, freeze.cancelledTicks(PLAYER));

		freeze.noteCancelledTick(PLAYER);
		freeze.noteCancelledTick(PLAYER);

		assertEquals(2, freeze.cancelledTicks(PLAYER));
		assertEquals(0, freeze.cancelledTicks(new UUID(0, 103)));
	}

	@Test
	void reclaimingFreezesAlsoForgetsTheirCancelledTicks() {
		freeze.freeze(PLAYER, SESSION, 1L);
		freeze.noteCancelledTick(PLAYER);

		assertEquals(1, freeze.reclaim(PlayerFreeze.Reason.RECLAIMED));

		assertFalse(freeze.frozen(PLAYER));
		assertEquals(0, freeze.cancelledTicks(PLAYER));
	}

	@Test
	void aSecondFreezeFromAnotherChildIsRefusedAndSaidSo() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var other = new UUID(0, 104);
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertFalse(freeze.freeze(PLAYER, other, 2L));
			assertEquals(1, capture.lines().size(), "one line about the refusal: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().startsWith("[playerborder] second freeze refused"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void liftingAFreezeSaysWhyItEnded() {
		freeze.freeze(PLAYER, SESSION, 1L);
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertTrue(freeze.unfreeze(PLAYER, PlayerFreeze.Reason.RETURNED));
			assertEquals(1, capture.lines().size(), "one line about the lift: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("freeze lifted"));
			assertTrue(capture.lines().getFirst().message().contains("returned"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void endingASessionSaysHowManyFreezesItLifted() {
		freeze.freeze(PLAYER, SESSION, 1L);
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(1, freeze.unfreezeSession(SESSION, PlayerFreeze.Reason.CHILD_GONE));
			assertEquals(1, capture.lines().size(), "one line about the session: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("freezes lifted for a session"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void reclaimingSaysHowManyItLifted() {
		freeze.freeze(PLAYER, SESSION, 1L);
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(1, freeze.reclaim(PlayerFreeze.Reason.RECLAIMED));
			assertEquals(1, capture.lines().size(), "one line about the reclaim: " + capture.lines());
			assertTrue(capture.lines().getFirst().message().contains("freezes reclaimed"));
		} finally {
			CoWorldLog.configure("normal");
		}
	}

	@Test
	void aListenerThatThrowsIsReportedAndTheRestStillRun() {
		freeze.freeze(PLAYER, SESSION, 1L);
		var second = new UUID(0, 105);
		freeze.freeze(second, SESSION, 2L);
		var seen = new ArrayList<UUID>();
		freeze.onLifted((playerId, sessionId, reason) -> {
			if (playerId.equals(PLAYER)) throw new IllegalStateException("connection lost");
			seen.add(playerId);
		});
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldServer")) {
			assertEquals(2, freeze.reclaim(PlayerFreeze.Reason.RECLAIMED));
			assertEquals(2, capture.lines().size(), "the reclaim and the failure: " + capture.lines());
			assertTrue(capture.lines().get(1).message().contains("release for a lifted freeze failed"));
			assertTrue(seen.contains(second), "the second report never ran");
		} finally {
			CoWorldLog.configure("normal");
		}
	}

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
		var freeze = enabledFreeze();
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
	void freezingIsOffUntilItIsSwitchedOn() {
		var freeze = new PlayerFreeze();
		UUID player = UUID.randomUUID();

		assertFalse(freeze.enabled(), "freezing is on by default, which would leave players stuck in production");
		assertFalse(freeze.freeze(player, new UUID(0, 8), 1L), "a freeze was taken while freezing is off");
		assertFalse(freeze.frozen(player));
		assertEquals(0, freeze.frozenPlayers());

		freeze.setEnabled(true);
		assertTrue(freeze.freeze(player, new UUID(0, 8), 1L));
		assertTrue(freeze.frozen(player));

		freeze.setEnabled(false);
		assertTrue(freeze.frozen(player), "switching freezing off lifted a freeze instead of leaving it to reclaim");
		assertEquals(1, freeze.reclaim(PlayerFreeze.Reason.RECLAIMED));
	}

	/** A table with freezing switched on, which is what every case but the gate itself is about. */
	private static PlayerFreeze enabledFreeze() {
		var freeze = new PlayerFreeze();
		freeze.setEnabled(true);
		return freeze;
	}
	@Test
	void everyWayAFreezeEndsTellsTheListener() {
		var seen = new ArrayList<String>();
		var freeze = new PlayerFreeze();
		freeze.setEnabled(true);
		freeze.onLifted((playerId, sessionId, reason) -> seen.add(playerId + "/" + sessionId + "/" + reason));
		UUID one = new UUID(0, 601);
		UUID two = new UUID(0, 602);
		UUID session = new UUID(0, 603);

		freeze.freeze(one, session, 1L);
		freeze.unfreeze(one, PlayerFreeze.Reason.RETURNED);
		freeze.freeze(one, session, 2L);
		freeze.freeze(two, session, 3L);
		assertEquals(2, freeze.unfreezeSession(session, PlayerFreeze.Reason.RECLAIMED));
		freeze.freeze(one, session, 4L);
		assertEquals(1, freeze.reclaim(PlayerFreeze.Reason.RECLAIMED));

		assertEquals(4, seen.size(), "a way a freeze ended went unreported: " + seen);
		assertTrue(seen.get(0).endsWith("RETURNED"), "the reason was not carried: " + seen.get(0));
		assertTrue(seen.get(1).endsWith("RECLAIMED") && seen.get(2).endsWith("RECLAIMED"),
			"a session's lift did not carry its reason: " + seen);
		assertTrue(seen.get(3).endsWith("RECLAIMED"), "a reclaim did not carry its reason: " + seen.get(3));
	}

	@Test
	void aSecondFreezeForAnotherChildIsRefusedRatherThanReplacingTheFirst() {
		var freeze = new PlayerFreeze();
		freeze.setEnabled(true);
		UUID player = new UUID(0, 611);
		UUID first = new UUID(0, 612);
		UUID second = new UUID(0, 613);

		assertTrue(freeze.freeze(player, first, 1L), "the first freeze was refused");
		assertFalse(freeze.freeze(player, second, 2L), "a second child took a player the first one holds");
		assertEquals(first, freeze.sessionOf(player).orElseThrow(),
			"the player moved to a child that does not hold their state");
	}
}
