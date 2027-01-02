package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ReservationStatus;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnershipSpineTest {
    private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos WEST = new ChunkPos(-1, 3);
    private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST));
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
        var offer = spine.ledger().offer(UNIT, RealServer.INSTANCE, new SubServer(new UUID(0L, 1L)), 0).orElseThrow();
        long timeout = config.handoverOfferTimeoutTicks();

        spine.tick(timeout - 1);
        assertEquals(ReservationStatus.ACTIVE, reservation(offer, timeout - 1).orElseThrow().status(),
            "the attempt still holds its reservation one tick before the configured timeout");

        spine.tick(timeout);
        assertTrue(reservation(offer, timeout).isEmpty(),
            "the tick retires the attempt at exactly the configured timeout");
        assertTrue(spine.ledger().offer(UNIT, RealServer.INSTANCE, new SubServer(new UUID(0L, 2L)), timeout).isPresent(),
            "the retired attempt no longer blocks a new one");
    }

    private Optional<OwnershipLedger.Reservation> reservation(OwnershipLedger.Offer offer, long now) {
        var view = spine.ledger().view(UNIT, now);
        return view.members().get(WEST).reservation().map(OwnershipLedger.Reservation.class::cast)
            .filter(reservation -> reservation.offer().equals(offer));
    }

    @Test
    void theTickThatRetiresAnAttemptSaysHowManyItRetired() {
        spine.ledger().offer(UNIT, RealServer.INSTANCE, new SubServer(new UUID(0L, 3L)), 0).orElseThrow();
        long timeout = config.handoverOfferTimeoutTicks();
        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = CapturedLog.attach("CoWorldServer")) {
            spine.tick(timeout);

            assertEquals(java.util.List.of("INFO [ownership] attempts expired count=1"),
                capture.lines().stream().map(Object::toString).toList(),
                "the tick that retired an attempt did not say so: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }
}
