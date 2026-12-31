package gladiatorsarius.coworld.server.redstone.capture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the deferral book holds, how often it asks again, and when it gives up. */
class PistonMoveDeferralsTest {
    private static final String DIMENSION = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final BlockPos PISTON = new BlockPos(3, 64, -2);

    @BeforeEach
    void install() {
        PistonMoveDeferrals.install();
    }

    @AfterEach
    void clear() {
        PistonMoveDeferrals.clear();
    }

    @Test
    void aHeldPistonIsAskedAgainOnlyAfterItsInterval() {
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 100));

        assertTrue(PistonMoveDeferrals.due(DIMENSION, 100).isEmpty(), "not on the tick it was held");
        assertTrue(PistonMoveDeferrals.due(DIMENSION, 109).isEmpty(), "not before its interval is up");
        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(DIMENSION, 110));
        assertTrue(PistonMoveDeferrals.due(DIMENSION, 111).isEmpty(), "one attempt consumes the interval");
        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(DIMENSION, 120));
    }

    @Test
    void aDeferralThatRunsOutIsDroppedAndNeverAskedAgain() {
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));

        assertTrue(PistonMoveDeferrals.due(DIMENSION, PistonMoveDeferrals.MAX_DEFERRAL_TICKS).isEmpty(),
            "the move is given up on when its deferral runs out");
        assertTrue(PistonMoveDeferrals.due(DIMENSION, PistonMoveDeferrals.MAX_DEFERRAL_TICKS + 50).isEmpty(),
            "and a given-up piston is not held again by itself");
    }

    @Test
    void aRenewedHoldKeepsTheTickItWasFirstDeferredAt() {
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 50));

        assertTrue(PistonMoveDeferrals.due(DIMENSION, PistonMoveDeferrals.MAX_DEFERRAL_TICKS).isEmpty(),
            "renewing a hold does not restart its clock");
    }

    @Test
    void anotherDimensionsPistonsAreNotAsked() {
        assertTrue(PistonMoveDeferrals.defer(NETHER, PISTON, Direction.EAST, 0));

        assertTrue(PistonMoveDeferrals.due(DIMENSION, 100).isEmpty());
        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(NETHER, 100));
    }

    @Test
    void theBookIsBounded() {
        for (int x = 0; x < PistonMoveDeferrals.MAX_DEFERRALS; x++) {
            assertTrue(PistonMoveDeferrals.defer(DIMENSION, new BlockPos(x, 64, 0), Direction.EAST, 0));
        }

        assertFalse(PistonMoveDeferrals.defer(DIMENSION, new BlockPos(-1, 64, 0), Direction.EAST, 0),
            "a full book lets the move through instead of growing without bound");
    }

    @Test
    void withoutABookNothingIsHeld() {
        PistonMoveDeferrals.clear();

        assertFalse(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));
        assertTrue(PistonMoveDeferrals.due(DIMENSION, 0).isEmpty());
        assertFalse(PistonMoveDeferrals.installed());
    }
}
