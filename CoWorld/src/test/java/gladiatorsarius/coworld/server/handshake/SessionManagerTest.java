package gladiatorsarius.coworld.server.handshake;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionManagerTest {
	private static final int CAP = 8;

	@Test
	void acceptReservesASlotAndRecordsTheHelloValues() {
		SessionManager manager = new SessionManager(2);

		UUID sessionId = manager.acceptSession(12, 8);

		assertNotNull(sessionId);
		assertEquals(1, manager.reservedSlots());
		assertEquals(12, manager.session(sessionId).simulationDistance());
		assertEquals(8, manager.session(sessionId).requestedRadius());
		assertEquals(0L, manager.session(sessionId).lastUpdateSequence());
	}

	@Test
	void acceptFailsAtTheCapacityLimit() {
		SessionManager manager = new SessionManager(1);
		manager.acceptSession(12, 8);

		assertNull(manager.acceptSession(12, 8));
		assertEquals(1, manager.reservedSlots());
	}

	@Test
	void aChildStateReportThatDoesNotAdvanceTheSequenceChangesNothing() {
		// The sequence is session-bound, so a replayed or reordered report cannot revive a child that stopped: a
		// report at the same sequence or behind it is dropped and the running flag stays where it was.
		SessionManager manager = new SessionManager(1);
		var session = manager.session(manager.acceptSession(12, 8));

		assertTrue(session.childState(5L, true));
		assertTrue(session.childRunning());
		assertFalse(session.childState(5L, false));
		assertTrue(session.childRunning());
		assertFalse(session.childState(4L, false));
		assertTrue(session.childRunning());
		assertTrue(session.childState(6L, false));
		assertFalse(session.childRunning());
	}

	@Test
	void endSessionReleasesTheSlotAndForgetsTheSession() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);

		manager.endSession(sessionId);

		assertEquals(0, manager.reservedSlots());
		assertNull(manager.session(sessionId));
		assertNotNull(manager.acceptSession(12, 8));
	}

	@Test
	void endSessionTwiceReleasesOneSlot() {
		SessionManager manager = new SessionManager(2);
		UUID sessionId = manager.acceptSession(12, 8);
		manager.acceptSession(12, 8);

		manager.endSession(sessionId);
		manager.endSession(sessionId);

		assertEquals(1, manager.reservedSlots());
	}

	@Test
	void endSessionOfAnUnknownSessionIsANoOp() {
		SessionManager manager = new SessionManager(2);
		manager.acceptSession(12, 8);

		manager.endSession(UUID.randomUUID());

		assertEquals(1, manager.reservedSlots());
	}

	@Test
	void appliesAnUpdateAndRecomputesTheRadius() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);

		SessionManager.UpdateResult result = manager.applySimulationDistance(sessionId, 5, 1, CAP);

		assertEquals(SessionManager.UpdateResult.ACCEPTED, result);
		assertEquals(5, manager.session(sessionId).simulationDistance());
		assertEquals(5, manager.session(sessionId).requestedRadius());
		assertEquals(1L, manager.session(sessionId).lastUpdateSequence());
	}

	@Test
	void capsTheRadiusAtTheServerMaximum() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(4, 4);

		manager.applySimulationDistance(sessionId, 32, 1, CAP);

		assertEquals(32, manager.session(sessionId).simulationDistance());
		assertEquals(CAP, manager.session(sessionId).requestedRadius());
	}

	@Test
	void acceptsZeroDistanceAsZeroRadius() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);

		assertEquals(SessionManager.UpdateResult.ACCEPTED,
			manager.applySimulationDistance(sessionId, 0, 1, CAP));
		assertEquals(0, manager.session(sessionId).requestedRadius());
	}

	@Test
	void ignoresAnUnknownSession() {
		SessionManager manager = new SessionManager(1);

		assertEquals(SessionManager.UpdateResult.UNKNOWN_SESSION,
			manager.applySimulationDistance(UUID.randomUUID(), 8, 1, CAP));
	}

	@Test
	void ignoresARepeatedSequence() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);
		manager.applySimulationDistance(sessionId, 5, 1, CAP);

		assertEquals(SessionManager.UpdateResult.STALE_SEQUENCE,
			manager.applySimulationDistance(sessionId, 9, 1, CAP));
		assertEquals(5, manager.session(sessionId).simulationDistance());
	}

	@Test
	void ignoresAnOlderSequence() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);
		manager.applySimulationDistance(sessionId, 5, 2, CAP);

		assertEquals(SessionManager.UpdateResult.STALE_SEQUENCE,
			manager.applySimulationDistance(sessionId, 9, 1, CAP));
		assertEquals(5, manager.session(sessionId).simulationDistance());
	}

	@Test
	void ignoresADistanceAboveTheSignedModel() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);

		assertEquals(SessionManager.UpdateResult.OUT_OF_RANGE,
			manager.applySimulationDistance(sessionId, Integer.MAX_VALUE + 1L, 1, CAP));
		assertEquals(12, manager.session(sessionId).simulationDistance());
		assertEquals(0L, manager.session(sessionId).lastUpdateSequence());
	}

	@Test
	void ordersTheSequenceAsUnsigned() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);
		manager.applySimulationDistance(sessionId, 5, 1, CAP);

		assertEquals(SessionManager.UpdateResult.ACCEPTED,
			manager.applySimulationDistance(sessionId, 6, Long.MIN_VALUE, CAP));
		assertEquals(6, manager.session(sessionId).simulationDistance());
	}

	@Test
	void anEndedSessionAcceptsNoUpdates() {
		SessionManager manager = new SessionManager(1);
		UUID sessionId = manager.acceptSession(12, 8);
		manager.endSession(sessionId);

		assertEquals(SessionManager.UpdateResult.UNKNOWN_SESSION,
			manager.applySimulationDistance(sessionId, 5, 1, CAP));
	}

	@Test
	void theEffectiveRadiusIsTheNominalRadiusLessTheReduction() {
		SessionManager manager = new SessionManager(2);
		var session = manager.session(manager.acceptSession(12, 8));

		assertEquals(0, session.reduction());
		assertEquals(8, session.nominalRadius());
		assertEquals(2, session.applyReduction(2));
		assertEquals(6, session.requestedRadius());
	}

	@Test
	void aReductionOnlyEverGrowsAndSurvivesADistanceUpdate() {
		SessionManager manager = new SessionManager(2);
		UUID sessionId = manager.acceptSession(12, 8);
		var session = manager.session(sessionId);
		session.applyReduction(3);

		assertEquals(3, session.applyReduction(1), "a window that met the minimum does not give radius back");
		assertEquals(SessionManager.UpdateResult.ACCEPTED, manager.applySimulationDistance(sessionId, 10, 1, 16));
		assertEquals(10, session.nominalRadius());
		assertEquals(7, session.requestedRadius());
		assertEquals(3, session.reduction());
	}

	@Test
	void aNewSessionStartsWithNoReduction() {
		SessionManager manager = new SessionManager(2);
		manager.session(manager.acceptSession(12, 8)).applyReduction(4);
		var fresh = manager.session(manager.acceptSession(12, 8));

		assertEquals(0, fresh.reduction());
		assertEquals(8, fresh.requestedRadius());
	}
}
