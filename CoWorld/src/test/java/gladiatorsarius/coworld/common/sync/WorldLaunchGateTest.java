package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
	void aTransferStillOwedPartsAsksAgainOnItsCadence() {
		assertTrue(WorldLaunchGate.shouldAskAgain(false, 20, 20), "a stalled transfer asks again on the cadence");
		assertFalse(WorldLaunchGate.shouldAskAgain(false, 19, 20), "and not between two fires");
		assertFalse(WorldLaunchGate.shouldAskAgain(false, 0, 20), "a transfer that just started is not asked for");
		assertFalse(WorldLaunchGate.shouldAskAgain(true, 20, 20), "a complete transfer has nothing to ask for");
	}

	@Test
	void aRetryIntervalThatCannotElapseIsRefused() {
		assertThrows(IllegalArgumentException.class, () -> WorldLaunchGate.shouldAskAgain(false, 1, 0));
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
