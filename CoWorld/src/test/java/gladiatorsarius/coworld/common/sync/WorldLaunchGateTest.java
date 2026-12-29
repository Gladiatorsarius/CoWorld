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
			WorldLaunchGate.decide(ClientTransferStatus.NONE, false, false, 0, DEADLINE));
	}

	/**
	 * A session the server offers its world to has no transfer status until the manifest arrives, so the launch
	 * waits for it instead of starting a child on a world the server is about to replace.
	 */
	@Test
	void aLaunchThatExpectsAWorldWaitsForItsManifest() {
		assertEquals(WorldLaunchGate.Decision.WAIT,
			WorldLaunchGate.decide(ClientTransferStatus.NONE, true, false, 0, DEADLINE));
	}

	/**
	 * A server that never offers its world, because it could not build one, must not cost this client its child:
	 * past the deadline the launch goes ahead on what the client has.
	 */
	@Test
	void aLaunchThatWaitedForAWorldItNeverGotStillStartsAtTheDeadline() {
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(ClientTransferStatus.NONE, true, false, DEADLINE, DEADLINE));
	}

	@Test
	void anInstalledWorldLaunches() {
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(ClientTransferStatus.INSTALLED, true, true, 0, DEADLINE));
	}

	@Test
	void aTransferStillReceivingWaits() {
		assertEquals(WorldLaunchGate.Decision.WAIT,
			WorldLaunchGate.decide(ClientTransferStatus.RECEIVING, true, false, 10, DEADLINE));
	}

	@Test
	void aCompleteTransferLaunchesWithoutWaitingForTheDeadline() {
		assertEquals(WorldLaunchGate.Decision.LAUNCH,
			WorldLaunchGate.decide(ClientTransferStatus.RECEIVING, true, true, 0, DEADLINE));
	}

	@Test
	void aTransferThatOutlastsTheDeadlineIsRefused() {
		assertEquals(WorldLaunchGate.Decision.REFUSE,
			WorldLaunchGate.decide(ClientTransferStatus.RECEIVING, true, false, DEADLINE, DEADLINE));
	}

	@Test
	void aRefusedTransferStopsTheLaunchAtOnce() {
		assertEquals(WorldLaunchGate.Decision.REFUSE,
			WorldLaunchGate.decide(ClientTransferStatus.REFUSED, true, false, 0, DEADLINE));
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
