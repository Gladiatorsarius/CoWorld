package gladiatorsarius.coworld.server.playerborder;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChildPositionSenderTest {
	private final List<byte[]> frames = new ArrayList<>();

	@Test
	void aChildSimulatingNobodyWritesNothing() {
		var sender = new ChildPositionSender();

		assertFalse(sender.simulating());
		assertFalse(sender.tick(1L, frames::add), "a frame was produced with no player simulated");
		assertTrue(frames.isEmpty(), "the link was written to with no player simulated");
		assertTrue(sender.simulated().isEmpty());
	}

	@Test
	void stoppingSimulationLeavesNothingToSend() {
		var sender = new ChildPositionSender();
		sender.stop(frames::add);

		assertFalse(sender.simulating());
		assertFalse(sender.tick(1L, frames::add), "a frame went out after the player went home");
		assertTrue(frames.isEmpty(), "a child simulating nobody sent the link something when it stopped");
	}

	@Test
	void stoppingWithoutAPlayerSendsNothing() {
		var sender = new ChildPositionSender();
		sender.stop(frames::add);

		assertTrue(frames.isEmpty(), "a stop with no player simulated wrote to the link");
	}
}
