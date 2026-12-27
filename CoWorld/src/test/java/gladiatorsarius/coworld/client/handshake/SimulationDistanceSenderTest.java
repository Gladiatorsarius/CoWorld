package gladiatorsarius.coworld.client.handshake;

import gladiatorsarius.coworld.common.simdistance.SimulationDistanceUpdate;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationDistanceSenderTest {
	private static final UUID SESSION = new UUID(3L, 4L);

	@Test
	void sendsNothingBeforeAccept() {
		SimulationDistanceSender sender = new SimulationDistanceSender();
		sender.hello(12);

		assertTrue(sender.poll(12).isEmpty());
	}

	@Test
	void sendsNothingWhileTheDistanceIsUnchanged() {
		SimulationDistanceSender sender = accepted(12);

		assertTrue(sender.poll(12).isEmpty());
	}

	@Test
	void sendsTheChangedDistanceOnTheAcceptedSession() {
		SimulationDistanceSender sender = accepted(12);

		SimulationDistanceUpdate update = sender.poll(10).orElseThrow();

		assertEquals(SESSION, update.sessionId());
		assertEquals(10L, update.simulationDistance());
		assertEquals(1L, update.sequence());
	}

	@Test
	void countsTheSequenceUpOncePerChange() {
		SimulationDistanceSender sender = accepted(12);
		sender.poll(10);
		sender.poll(10);

		SimulationDistanceUpdate update = sender.poll(6).orElseThrow();

		assertEquals(6L, update.simulationDistance());
		assertEquals(2L, update.sequence());
	}

	@Test
	void reportsAChangeMadeDuringTheHandshake() {
		SimulationDistanceSender sender = new SimulationDistanceSender();
		sender.hello(12);
		sender.accept(SESSION);

		SimulationDistanceUpdate update = sender.poll(10).orElseThrow();

		assertEquals(10L, update.simulationDistance());
		assertEquals(1L, update.sequence());
	}

	@Test
	void stopsAfterDisconnect() {
		SimulationDistanceSender sender = accepted(12);
		sender.disconnect();

		assertTrue(sender.poll(6).isEmpty());
	}

	@Test
	void aNewSessionRestartsTheSequence() {
		SimulationDistanceSender sender = accepted(12);
		sender.poll(10);
		UUID nextSession = UUID.randomUUID();
		sender.accept(nextSession);

		SimulationDistanceUpdate update = sender.poll(8).orElseThrow();

		assertEquals(nextSession, update.sessionId());
		assertEquals(1L, update.sequence());
	}

	private static SimulationDistanceSender accepted(int helloDistance) {
		SimulationDistanceSender sender = new SimulationDistanceSender();
		sender.hello(helloDistance);
		sender.accept(SESSION);
		return sender;
	}
}
