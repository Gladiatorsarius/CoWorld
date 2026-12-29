package gladiatorsarius.coworld.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClaimRoundCadenceTest {
    @Test
    void ranksOnTheCadenceWhateverTheCaptureQueueHolds() {
        // The queue is paced at four captures a tick and stays busy while a player stands in a loaded world, so a
        // round gated on it being empty never ran again after the first seconds of a session. A queued boundary is
        // answered per component by the round itself, which skips the components that capture may still join.
        assertTrue(CoWorldServer.claimRoundDue(0));
        assertTrue(CoWorldServer.claimRoundDue(CoWorldServer.CLAIM_ROUND_INTERVAL_TICKS));
        assertFalse(CoWorldServer.claimRoundDue(1), "an off-cadence tick does not rank");
    }
}
