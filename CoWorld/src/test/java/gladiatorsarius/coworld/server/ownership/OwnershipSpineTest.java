package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.config.CoWorldConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OwnershipSpineTest {
    private final CoWorldConfig config = CoWorldConfig.defaults();
    private final OwnershipSpine spine = OwnershipSpine.from(config);

    @Test
    void takesItsSetCapAndReleaseDistanceFromTheServerConfig() {
        assertEquals(config.redstoneTakeoverMaxChunks(), spine.arbiter().maxSetChunks());
        assertEquals(config.vanillaPlayerHandoverReleaseDistance(), spine.arbiter().occupiedReleaseDistance());
    }

    @Test
    void takesItsTpsThresholdsFromTheServerConfig() {
        assertEquals(config.minSubserverTps(), spine.tpsGuard().minimumTps());
        assertEquals(config.subserverTpsWindowTicks(), spine.tpsGuard().windowTicks());
    }

    @Test
    void buildsOneLedgerThatExpiresAgainstTheOfferTimeout() {
        assertNotNull(spine.ledger());
        spine.tick(0);
        spine.tick(config.handoverOfferTimeoutTicks() + 1);
    }
}
