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
    /** The bound this book is installed with in these tests; the server passes the ledger's own offer timeout. */
    private static final int MAX_TICKS = 40;

    @BeforeEach
    void install() {
        PistonMoveDeferrals.install(MAX_TICKS);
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

        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(DIMENSION, MAX_TICKS - 1),
            "the tick before the bound still asks it again");
        assertTrue(PistonMoveDeferrals.due(DIMENSION, MAX_TICKS).isEmpty(),
            "the move is given up on when its deferral runs out, and the boundary is inclusive");
        // An empty answer alone would also be a hold that is merely not due yet: the interval just consumed hides a
        // bound that ends the deferral a few ticks later. Giving up drops the hold, so the book itself has to be empty.
        assertTrue(PistonMoveDeferrals.empty(), "giving up on the move drops it from the book");
        assertTrue(PistonMoveDeferrals.due(DIMENSION, MAX_TICKS + 50).isEmpty(),
            "and a given-up piston is not held again by itself");
    }

    @Test
    void aRenewedHoldKeepsTheTickItWasFirstDeferredAt() {
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 20));

        // A book that restarted the clock on renewal would keep this piston to tick 60, so the tick before the
        // original bound still has to ask it and the bound itself still has to drop it.
        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(DIMENSION, MAX_TICKS - 1),
            "renewing a hold does not restart its clock");
        assertTrue(PistonMoveDeferrals.due(DIMENSION, MAX_TICKS).isEmpty(),
            "the original deferral tick is still the one the bound counts from");
        // Not-due and given-up answer the same empty list, so the assertion above holds either way; only the book
        // itself tells them apart, and a clock restarted on renewal would still be holding this piston here.
        assertTrue(PistonMoveDeferrals.empty(), "a renewed hold is still given up at the tick it was first held at");
    }

    @Test
    void aBookWithHoldsIsNotEmpty() {
        assertTrue(PistonMoveDeferrals.empty());
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));

        assertFalse(PistonMoveDeferrals.empty(), "a held piston means the tick loop has work");
    }

    @Test
    void anotherDimensionsPistonsAreNotAsked() {
        assertTrue(PistonMoveDeferrals.defer(NETHER, PISTON, Direction.EAST, 0));

        assertTrue(PistonMoveDeferrals.due(DIMENSION, 20).isEmpty());
        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(NETHER, 20));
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
    void theBoundIsTheOneTheBookWasInstalledWith() {
        PistonMoveDeferrals.install(25);
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));

        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(DIMENSION, 24), "inside the bound it is still asked");
        assertTrue(PistonMoveDeferrals.due(DIMENSION, 25).isEmpty(), "the installed bound is the one that ends it");
        // The interval consumed at tick 24 hides a book on a longer bound of its own, so the book has to be empty for
        // the installed bound to be the one that ended the hold.
        assertTrue(PistonMoveDeferrals.empty(), "the book counts the bound it was installed with");
    }

    @Test
    void aDimensionThatStoppedBeingOffloadedKeepsNoHolds() {
        assertTrue(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));
        assertTrue(PistonMoveDeferrals.defer(NETHER, PISTON, Direction.EAST, 0));

        PistonMoveDeferrals.releaseDimensionsNotIn(java.util.Set.of(DIMENSION));

        assertTrue(PistonMoveDeferrals.due(NETHER, 20).isEmpty(), "a level no session owns a chunk in holds nothing");
        assertEquals(List.of(PISTON), PistonMoveDeferrals.due(DIMENSION, 20));
    }

    @Test
    void aBookRefusesToBeInstalledWithoutABound() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
            () -> PistonMoveDeferrals.install(0));
    }

    @Test
    void withoutABookNothingIsHeld() {
        PistonMoveDeferrals.clear();

        assertFalse(PistonMoveDeferrals.defer(DIMENSION, PISTON, Direction.EAST, 0));
        assertTrue(PistonMoveDeferrals.due(DIMENSION, 0).isEmpty());
        assertTrue(PistonMoveDeferrals.empty(), "a cleared book holds nothing");
    }
}
