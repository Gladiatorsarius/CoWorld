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
}
