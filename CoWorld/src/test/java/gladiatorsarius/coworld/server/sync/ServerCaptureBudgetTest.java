package gladiatorsarius.coworld.server.sync;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerCaptureBudgetTest {
	@Test
	void theFirstTakerInATickGetsIt() {
		var budget = new ServerCaptureBudget();

		assertTrue(budget.tryTake(10L));
		assertTrue(budget.spent(10L));
	}

	@Test
	void aSecondTakerInTheSameTickIsRefused() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(10L);

		assertFalse(budget.tryTake(10L));
		assertTrue(budget.spent(10L));
	}

	@Test
	void theNextTickHasItsOwnBudget() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(10L);

		assertTrue(budget.tryTake(11L));
		assertTrue(budget.spent(11L));
		assertFalse(budget.spent(10L));
	}

	@Test
	void aTickThatWasNeverTakenIsNotSpent() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(10L);

		assertFalse(budget.spent(9L));
		assertFalse(budget.spent(11L));
	}

	@Test
	void aRefundedTickCanBeTakenAgain() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(10L);

		budget.refund(10L);

		assertFalse(budget.spent(10L), "a refunded tick is not spent");
		assertTrue(budget.tryTake(10L), "and the next taker gets it");
	}

	@Test
	void aRefundForAnotherTickChangesNothing() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(10L);

		budget.refund(11L);

		assertTrue(budget.spent(10L), "the tick that was taken is still spent");
		assertFalse(budget.spent(11L));
	}

	@Test
	void resetGivesTheBudgetBack() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(10L);

		budget.reset();

		assertFalse(budget.spent(10L));
		assertTrue(budget.tryTake(10L));
	}

	@Test
	void aNegativeTickIsRefused() {
		var budget = new ServerCaptureBudget();

		assertThrows(IllegalArgumentException.class, () -> budget.tryTake(-1L));
	}

	@Test
	void tickZeroIsATick() {
		var budget = new ServerCaptureBudget();

		assertTrue(budget.tryTake(0L));
		assertFalse(budget.tryTake(0L));
		assertTrue(budget.spent(0L));
	}

	@Test
	void aRefusedSessionGoesFirstOnTheNextTick() {
		var budget = new ServerCaptureBudget();
		var first = new java.util.UUID(0L, 1L);
		var second = new java.util.UUID(0L, 2L);
		assertTrue(budget.tryTake(10L, first));
		assertFalse(budget.tryTake(10L, second));
		assertEquals(1, budget.waitingCount());

		assertFalse(budget.tryTake(11L, first), "the session that just captured must yield");
		assertTrue(budget.tryTake(11L, second));
		assertEquals(1, budget.waitingCount(), "the session refused this tick is still waiting");
	}

	@Test
	void noSessionWaitsForeverWhileAnotherKeepsAsking() {
		var budget = new ServerCaptureBudget();
		var greedy = new java.util.UUID(0L, 1L);
		var other = new java.util.UUID(0L, 2L);
		budget.tryTake(1L, greedy);

		int grantsForOther = 0;
		for (long tick = 2L; tick < 6L; tick++) {
			budget.tryTake(tick, greedy);
			if (budget.tryTake(tick, other)) grantsForOther++;
		}

		assertTrue(grantsForOther >= 1, "the other session was starved: " + grantsForOther);
	}

	@Test
	void aSessionAlreadyWaitingIsNotQueuedTwice() {
		var budget = new ServerCaptureBudget();
		var a = new java.util.UUID(0L, 1L);
		var b = new java.util.UUID(0L, 2L);
		budget.tryTake(1L, a);

		budget.tryTake(1L, b);
		budget.tryTake(1L, b);

		assertEquals(1, budget.waitingCount(), "a session refused twice in one tick is queued once");
	}

	@Test
	void aSessionIsRequiredWithASession() {
		var budget = new ServerCaptureBudget();
		assertThrows(IllegalArgumentException.class, () -> budget.tryTake(1L, null));
		assertTrue(budget.tryTake(0L, new java.util.UUID(0L, 7L)), "tick zero is a tick for a session too");
		assertThrows(IllegalArgumentException.class, () -> budget.tryTake(-1L, new java.util.UUID(0L, 1L)));
	}

	@Test
	void resetClearsTheWaitingQueue() {
		var budget = new ServerCaptureBudget();
		budget.tryTake(1L, new java.util.UUID(0L, 1L));
		budget.tryTake(1L, new java.util.UUID(0L, 2L));

		budget.reset();

		assertEquals(0, budget.waitingCount());
	}

	@Test
	void releasingASessionLetsTheNextOneTakeTheTick() {
		var budget = new ServerCaptureBudget();
		var gone = new java.util.UUID(0L, 1L);
		var next = new java.util.UUID(0L, 2L);
		budget.tryTake(1L, gone);
		budget.tryTake(1L, next);

		budget.release(gone);

		assertEquals(1, budget.waitingCount(), "the other session is still waiting for its turn");
		assertTrue(budget.tryTake(2L, next), "the next session takes the tick once the gone one released");
		assertFalse(budget.tryTake(2L, next), "and that tick's budget is then spent");
	}

	@Test
	void aWaitingSessionThatStopsAskingLosesItsPlace() {
		var budget = new ServerCaptureBudget();
		var quiet = new java.util.UUID(0L, 1L);
		var busy = new java.util.UUID(0L, 2L);
		budget.tryTake(1L, quiet);
		budget.tryTake(1L, busy);

		// quiet never asks again; busy keeps asking and must not be blocked forever.
		assertTrue(budget.tryTake(2L + ServerCaptureBudget.ASK_GRACE_TICKS, busy));
		assertEquals(0, budget.waitingCount());
	}

	@Test
	void releasingAnUnknownSessionChangesNothing() {
		var budget = new ServerCaptureBudget();
		budget.release(null);
		budget.release(new java.util.UUID(0L, 3L));

		assertEquals(0, budget.waitingCount());
	}

	@Test
	void releasingAWaitingSessionFreesTheQueue() {
		var budget = new ServerCaptureBudget();
		var granted = new java.util.UUID(0L, 1L);
		var waiting = new java.util.UUID(0L, 2L);
		var later = new java.util.UUID(0L, 3L);
		assertTrue(budget.tryTake(1L, granted));
		assertFalse(budget.tryTake(1L, waiting));

		budget.release(waiting);

		assertEquals(0, budget.waitingCount());
		assertTrue(budget.tryTake(2L, later), "a released session must not keep the head");
	}

	@Test
	void aWaitingSessionKeepsItsPlaceUpToTheGraceAndLosesItAfter() {
		var budget = new ServerCaptureBudget();
		var granted = new java.util.UUID(0L, 1L);
		var quiet = new java.util.UUID(0L, 2L);
		assertTrue(budget.tryTake(1L, granted));
		assertFalse(budget.tryTake(1L, quiet));

		// The quiet session has not asked since tick 1: at exactly the grace it still holds the head.
		assertFalse(budget.tryTake(1L + ServerCaptureBudget.ASK_GRACE_TICKS, granted),
			"the quiet session still holds its place at the grace boundary");
		// One tick later it has stopped asking and the other session must get through.
		assertTrue(budget.tryTake(2L + ServerCaptureBudget.ASK_GRACE_TICKS, granted));
		assertEquals(0, budget.waitingCount());
	}

	@Test
	void resetForgetsWhichSessionsAsked() {
		var budget = new ServerCaptureBudget();
		var session = new java.util.UUID(0L, 1L);
		budget.tryTake(1L, session);
		assertTrue(budget.tracked(session), "a session that asked is known");

		budget.reset();

		assertFalse(budget.tracked(session));
	}

	@Test
	void refundingTickZeroIsAllowedAndDoesNotUnspendAnotherTick() {
		var budget = new ServerCaptureBudget();
		assertTrue(budget.tryTake(10L));

		budget.refund(0L);

		assertTrue(budget.spent(10L), "a refund for a tick the budget never reached un-spent this one");
		assertThrows(IllegalArgumentException.class, () -> budget.refund(-1L));
	}

}
