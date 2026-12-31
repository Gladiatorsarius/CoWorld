package gladiatorsarius.coworld.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClaimRoundCadenceTest {
    /**
     * A round is due on its cadence whatever the capture queue holds. Waiting for the queue to drain stopped the
     * round for good on a server a player was moving on - a tracked world has thousands of boundaries and the driver
     * reads four a tick - so the round never ran again and no unit was ever offered. The round itself now holds back
     * only the components that touch a queued seam, which is the same guarantee per unit.
     */
    @Test
    void ranksOnTheCadenceWhateverTheCaptureQueueHolds() {
        assertTrue(CoWorldServer.claimRoundDue(0));
        assertTrue(CoWorldServer.claimRoundDue(CoWorldServer.CLAIM_ROUND_INTERVAL_TICKS));
        assertTrue(CoWorldServer.claimRoundDue(CoWorldServer.CLAIM_ROUND_INTERVAL_TICKS * 1_000L),
            "a round stays due on its cadence however long the capture queue has been busy");
        assertFalse(CoWorldServer.claimRoundDue(1), "an off-cadence tick does not rank");
        assertFalse(CoWorldServer.claimRoundDue(CoWorldServer.CLAIM_ROUND_INTERVAL_TICKS - 1));
    }
}
