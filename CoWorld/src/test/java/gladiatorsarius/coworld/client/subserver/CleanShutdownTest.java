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
	void theCloseIsHeldAndRunsWhenTheReplyArrives() {
		assertTrue(shutdown.hold(close("disconnect")));
		assertTrue(ran.isEmpty(), "a held close does not run");

		assertTrue(shutdown.waiting(), "the wait is running");
		shutdown.release();

		assertEquals(List.of("disconnect"), ran);
	}

	@Test
	void aTimeoutClosesAnywaySoALeaveNeverHangs() {
		shutdown.hold(close("disconnect"));
		for (int tick = 1; tick < 5; tick++) {
			assertFalse(shutdown.tick(), "the wait is not over yet");
		}

		assertTrue(shutdown.tick(), "the last tick ends the wait");
		shutdown.release();

		assertEquals(List.of("disconnect"), ran);
	}

	@Test
	void aCloseAskedForWhileTheHeldOneRunsGoesStraightThrough() {
		shutdown.hold(() -> {
			assertFalse(shutdown.hold(close("reentrant")), "resuming must not start a new wait");
			ran.add("held");
		});
		shutdown.release();

		assertEquals(List.of("held"), ran, "the resumed close is the caller's to run");
	}

	@Test
	void nothingIsHeldOnceTheWaitIsOver() {
		shutdown.hold(close("disconnect"));
		shutdown.release();

		assertFalse(shutdown.tick(), "no wait is running");
		assertFalse(shutdown.waiting());
		assertTrue(shutdown.hold(close("next")), "a later leave waits again");
		assertFalse(shutdown.tick(), "with a fresh wait of its own");
		assertEquals(List.of("disconnect"), ran, "and holds its own close");
	}
}
