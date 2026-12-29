package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorldLaunchGateTest {
	private static final int DEADLINE = 100;

	@Test
	void aClientOfferedNoManifestLaunchesAsBefore() {
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(ClientTransferStatus.NONE, false, 0, DEADLINE));
	}

	@Test
	void anInstalledWorldLaunches() {
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(ClientTransferStatus.INSTALLED, true, 0, DEADLINE));
	}

	@Test
	void aTransferStillReceivingWaits() {
		assertEquals(WorldLaunchGate.Decision.WAIT,
			WorldLaunchGate.decide(ClientTransferStatus.RECEIVING, false, 10, DEADLINE));
	}

	@Test
	void aCompleteTransferLaunchesWithoutWaitingForTheDeadline() {
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(ClientTransferStatus.RECEIVING, true, 0, DEADLINE));
	}

	@Test
	void aTransferThatOutlastsTheDeadlineIsRefused() {
		assertEquals(WorldLaunchGate.Decision.REFUSE,
			WorldLaunchGate.decide(ClientTransferStatus.RECEIVING, false, DEADLINE, DEADLINE));
	}

	@Test
	void aRefusedTransferStopsTheLaunchAtOnce() {
		assertEquals(WorldLaunchGate.Decision.REFUSE,
			WorldLaunchGate.decide(ClientTransferStatus.REFUSED, false, 0, DEADLINE));
	}

	@Test
	void aRefusalKeepsTheReasonTheTransferGave() {
		assertEquals("bytes did not match",
			WorldLaunchGate.reason(ClientTransferStatus.REFUSED, "bytes did not match"));
	}

	@Test
	void aRefusalWithoutAReasonStillSaysWhatHappened() {
		assertEquals("world transfer did not finish in time",
			WorldLaunchGate.reason(ClientTransferStatus.REFUSED, null));
	}
}
