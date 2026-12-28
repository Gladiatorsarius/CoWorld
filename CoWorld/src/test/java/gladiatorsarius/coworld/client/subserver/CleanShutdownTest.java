package gladiatorsarius.coworld.client.subserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CleanShutdownTest {
	private final List<String> ran = new ArrayList<>();
	private final CleanShutdown shutdown = new CleanShutdown(5);

	private Runnable close(String name) {
		return () -> ran.add(name);
	}

	@Test
	void theFirstCloseIsHeldAndRunsWhenTheReplyArrives() {
		assertEquals(CleanShutdown.Hold.HOLD, shutdown.hold(close("disconnect")));
		assertTrue(shutdown.waiting());
		assertTrue(ran.isEmpty(), "a held close does not run");

		assertTrue(shutdown.replied(), "the reply ended the wait");
		shutdown.release();

		assertEquals(List.of("disconnect"), ran);
		assertFalse(shutdown.waiting());
	}

	@Test
	void aTimeoutClosesAnywaySoQuittingNeverHangs() {
		assertEquals(CleanShutdown.Hold.HOLD, shutdown.hold(close("disconnect")));
		for (int tick = 1; tick < 5; tick++) {
			assertFalse(shutdown.tick(), "the wait is not over yet");
		}

		assertTrue(shutdown.tick(), "the last tick ends the wait");
		shutdown.release();

		assertEquals(List.of("disconnect"), ran);
	}

	@Test
	void aSecondCloseEndsTheWaitAtOnceAndBothClosesRun() {
		assertEquals(CleanShutdown.Hold.HOLD, shutdown.hold(close("disconnect")));

		assertEquals(CleanShutdown.Hold.RELEASE_NOW, shutdown.hold(close("close")));
		shutdown.release();

		assertEquals(List.of("disconnect", "close"), ran, "the closes run in the order they were asked for");
	}

	@Test
	void aCloseAskedForWhileTheHeldOnesRunGoesStraightThrough() {
		shutdown.hold(close("disconnect"));
		var reentered = new ArrayList<CleanShutdown.Hold>();

		var reentrant = close("reentrant");
		shutdown.hold(() -> {
			var decision = shutdown.hold(reentrant);
			reentered.add(decision);
			// PASS is the gate's answer to "run it yourself", so the resumed close runs here.
			if (decision == CleanShutdown.Hold.PASS) reentrant.run();
		});
		shutdown.release();

		assertEquals(List.of(CleanShutdown.Hold.PASS), reentered, "resuming must not start a new wait");
		assertEquals(List.of("disconnect", "reentrant"), ran);
	}

	@Test
	void nothingIsHeldOnceTheWaitIsOver() {
		shutdown.hold(close("disconnect"));
		shutdown.replied();
		shutdown.release();

		assertFalse(shutdown.tick(), "no wait is running");
		assertFalse(shutdown.replied());
		assertEquals(CleanShutdown.Hold.HOLD, shutdown.hold(close("next")));
	}
}
