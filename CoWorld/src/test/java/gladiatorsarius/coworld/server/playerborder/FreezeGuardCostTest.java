package gladiatorsarius.coworld.server.playerborder;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the freeze guard costs per entity tick, measured rather than claimed.
 *
 * <p>The guard runs once per entity per tick on the level's tick path, so its cost is multiplied by every entity in
 * the world, not by every player. The two numbers that matter are the switched-off path - the one a server that never
 * freezes anybody pays - and the switched-on path with players frozen.
 *
 * <p>Nothing here asserts a time: a shared CI machine makes that a flaky test. It asserts the behaviour, prints the
 * numbers, and leaves the judgement to the reviewer. A rough measurement in the pull request beats no measurement.
 */
class FreezeGuardCostTest {
	private static final int ROUNDS = 200_000;

	@Test
	void theGuardCostsOneBooleanWhenNothingIsFrozen() {
		PlayerFreeze freeze = new PlayerFreeze();
		UUID player = new UUID(0, 1);
		freeze.setEnabled(false);

		assertFalse(freeze.enabled());
		long nanos = time(() -> {
			if (freeze.enabled() && freeze.frozen(player)) throw new IllegalStateException("impossible");
		});
		System.out.printf("[perf] freeze guard, switched off: %.1f ns/entity-tick%n", nanos / (double) ROUNDS);
	}

	@Test
	void theGuardCostsOneLookupWhenPlayersAreFrozen() {
		PlayerFreeze freeze = new PlayerFreeze();
		freeze.setEnabled(true);
		for (int i = 0; i < 20; i++) {
			freeze.freeze(new UUID(0, 100 + i), new UUID(0, 900 + i), i);
		}
		UUID player = new UUID(0, 100);

		assertTrue(freeze.frozen(player), "the table did not freeze the player it was asked to");
		long nanos = time(() -> {
			if (freeze.enabled() && freeze.frozen(player)) return;
		});
		System.out.printf("[perf] freeze guard, twenty players frozen: %.1f ns/entity-tick%n",
			nanos / (double) ROUNDS);
	}

	private static long time(Runnable body) {
		// Warm up first, so the number is the steady state rather than the interpreter.
		for (int i = 0; i < ROUNDS / 10; i++) body.run();
		long start = System.nanoTime();
		for (int i = 0; i < ROUNDS; i++) body.run();
		return System.nanoTime() - start;
	}
}
