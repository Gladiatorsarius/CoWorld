package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The scheduler observation a capture refuses on.
 *
 * <p>A capture names a completed tick of a running simulation, so it is refused when the observation says there is no
 * running simulation to name: off the server thread, a chunk the level no longer holds, a level that is not running
 * scheduled ticks. A chunk outside scheduled dispatch range is captured, because offload covers chunks the server does
 * not simulate.
 */
class ServerChunkCapturesEligibilityTest {
	@Test
	void anEligibleChunkIsCaptured() {
		assertTrue(ServerChunkCaptures.captureAllowed(NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH));
	}

	@Test
	void aChunkOutsideDispatchRangeIsCaptured() {
		assertTrue(ServerChunkCaptures.captureAllowed(NativeSchedulerEligibility.CHUNK_NOT_TICKING_WITH_ENTITIES_LOADED),
			"offload covers chunks the server does not simulate, so a chunk the scheduler is not ticking still captures");
	}

	@Test
	void aCaptureOffTheServerThreadIsRefused() {
		assertFalse(ServerChunkCaptures.captureAllowed(NativeSchedulerEligibility.WRONG_THREAD));
	}

	@Test
	void aChunkTheLevelNoLongerHoldsIsRefused() {
		assertFalse(ServerChunkCaptures.captureAllowed(NativeSchedulerEligibility.NOT_RESIDENT));
	}

	@Test
	void aLevelNotRunningScheduledTicksIsRefused() {
		assertFalse(ServerChunkCaptures.captureAllowed(NativeSchedulerEligibility.LEVEL_NOT_RUNNING_SCHEDULED_TICKS),
			"a frozen server has no completed tick to name, so it captures nothing");
	}
}
