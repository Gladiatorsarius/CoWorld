package gladiatorsarius.coworld.server.deltasync;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerInputActionTest {
	@Test
	void aWriteIsAPlayersOnlyWhileItsActionRuns() {
		assertFalse(PlayerInputAction.active(), "no action is in progress outside one");

		PlayerInputAction.begin();
		try {
			assertTrue(PlayerInputAction.active());
		} finally {
			PlayerInputAction.end();
		}

		assertFalse(PlayerInputAction.active(), "the mark does not outlive the action it was set for");
	}

	@Test
	void anotherThreadsActionDoesNotMarkThisThreadsWrites() throws Exception {
		var seen = new AtomicBoolean(true);
		var thread = new Thread(() -> {
			PlayerInputAction.begin();
			try {
				seen.set(PlayerInputAction.active());
			} finally {
				PlayerInputAction.end();
			}
		});
		thread.start();
		thread.join();

		assertTrue(seen.get(), "the action's own thread sees the mark");
		assertFalse(PlayerInputAction.active(), "a write on this thread is not that action's");
	}
}
