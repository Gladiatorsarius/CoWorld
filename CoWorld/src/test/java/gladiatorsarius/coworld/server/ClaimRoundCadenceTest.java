package gladiatorsarius.coworld.server;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ClaimRoundCadenceTest {
    @Test
    void ranksOnTheCadenceAndNeverWhileABandIsQueued() {
        assertTrue(CoWorldServer.claimRoundDue(0, 0));
        assertTrue(CoWorldServer.claimRoundDue(CoWorldServer.CLAIM_ROUND_INTERVAL_TICKS, 0));
        assertFalse(CoWorldServer.claimRoundDue(1, 0), "an off-cadence tick does not rank");
        assertFalse(CoWorldServer.claimRoundDue(0, 1), "a queued band means the sample cannot be attested");
    }
}
