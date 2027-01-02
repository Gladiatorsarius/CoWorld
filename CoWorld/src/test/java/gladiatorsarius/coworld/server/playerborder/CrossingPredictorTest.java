package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CrossingPredictorTest {
    @Test
    void preparesAtTheInclusivePredictionHorizon() {
        var position = new Position("world", 6, 0);

        String destination = CrossingPredictor.destination(position, 0.25, 0, 40, "source",
                (dimension, x, z) -> new Assignment<>(x >= 1 ? "destination" : "source", 1));

        assertEquals("destination", destination);
    }

    @Test
    void doesNotPrepareBeyondThePredictionHorizon() {
        var position = new Position("world", 5.75, 0);

        String destination = CrossingPredictor.destination(position, 0.25, 0, 40, "source",
                (dimension, x, z) -> new Assignment<>(x >= 1 ? "destination" : "source", 1));

        assertNull(destination);
    }

    @Test
    void negativeEdgeBelongsToChunkBeginningThereUntilActuallyEntered() {
        var position = new Position("world", -6, 0);

        String destination = CrossingPredictor.destination(position, -0.25, 0, 40, "source",
                (dimension, x, z) -> new Assignment<>(x < -1 ? "destination" : "source", 1));

        assertNull(destination);
    }

    @Test
    void headingNegativeFromAnExactBorderPredictsEntry() {
        var position = new Position("world", -16, 0);

        String destination = CrossingPredictor.destination(position, -0.25, 0, 1, "source",
                (dimension, x, z) -> new Assignment<>(x < -1 ? "destination" : "source", 1));

        assertEquals("destination", destination);
    }

    @Test
    void aZeroHorizonPredictsNothing() {
        var position = new Position("world", 6, 0);

        assertNull(CrossingPredictor.destination(position, 0.25, 0, 0, "source",
                (dimension, x, z) -> new Assignment<>(x >= 1 ? "destination" : "source", 1)));
    }

    @Test
    void aPositionOutsideTheChunkRangeIsRefusedOnEitherAxis() {
        double lowest = 16.0 * Integer.MIN_VALUE;
        double highest = 16.0 * (Integer.MAX_VALUE + 1L);

        var atTheEnds = new Position("world", lowest, highest - 1);
        assertEquals(Integer.MIN_VALUE, atTheEnds.chunkX());
        assertEquals(Integer.MAX_VALUE, atTheEnds.chunkZ());
        assertThrows(IllegalArgumentException.class, () -> new Position("world", lowest - 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Position("world", 0, lowest - 1));
        assertThrows(IllegalArgumentException.class, () -> new Position("world", highest, 0));
        assertThrows(IllegalArgumentException.class, () -> new Position("world", 0, highest));
    }

    @Test
    void aDiagonalCornerIsJudgedAtTheIncreasingAxesStep() {
        var position = new Position("world", 15, 17);

        String destination = CrossingPredictor.destination(position, 0.5, -0.5, 4, "source",
                (dimension, x, z) -> new Assignment<>(x == 1 && z == 1 ? "corner" : "source", 1));

        assertEquals("corner", destination);
    }

    @Test
    void headingAlongTheOtherAxisPredictsItsCrossing() {
        var position = new Position("world", 0, 6);

        String destination = CrossingPredictor.destination(position, 0, 0.25, 40, "source",
                (dimension, x, z) -> new Assignment<>(z >= 1 ? "destination" : "source", 1));

        assertEquals("destination", destination);
    }

    @Test
    void aFastNegativeCrossingIsOrderedByItsRealTime() {
        var position = new Position("world", 15.5, 12);

        String destination = CrossingPredictor.destination(position, -2, 0.25, 16, "source",
                (dimension, x, z) -> new Assignment<>(x == -1 ? "xFirst" : z == 1 ? "zFirst" : "source", 1));

        assertEquals("xFirst", destination);
    }

    @Test
    void aDiagonalCornerIsJudgedAtTheIncreasingAxesStepOnEitherAxis() {
        var position = new Position("world", 17, 15);

        String destination = CrossingPredictor.destination(position, -0.5, 0.5, 4, "source",
                (dimension, x, z) -> new Assignment<>(x == 1 && z == 1 ? "corner" : "source", 1));

        assertEquals("corner", destination);
    }

    @Test
    void floorsTinyNegativeCoordinates() {
        assertEquals(-1, new Position("world", -Double.MIN_VALUE, 0).chunkX());
    }

    @Test
    void findsTheFirstAssignedBorderEvenWhenTheProjectionReturnsToSource() {
        var position = new Position("world", 8, 0);

        String destination = CrossingPredictor.destination(position, 2, 0, 20, "source",
                (dimension, x, z) -> new Assignment<>(x == 1 ? "other sub-server" : "source", 1));

        assertEquals("other sub-server", destination);
    }

    @Test
    void mixedDirectionCornerIncludesTheExactPositionBeforeSteppingBothAxes() {
        var position = new Position("world", 8, 8);

        String destination = CrossingPredictor.destination(position, 1, -1, 9, "source",
                (dimension, x, z) -> new Assignment<>(x == 1 && z == 0 ? "corner" : "source", 1));

        assertEquals("corner", destination);
    }

    @Test
    void excessiveLookaheadStopsAtTheAdvisoryWorkBudget() {
        var position = new Position("world", 8, 0);
        var lookups = new AtomicInteger();

        String destination = CrossingPredictor.destination(position, 1, 0, 1_000_000, "source",
                (dimension, x, z) -> new Assignment<>(lookups.incrementAndGet() > 256 ? "destination" : "source", 1));

        assertNull(destination);
        assertEquals(256, lookups.get());
    }

    @Test
    void projectionOutsideChunkRangeSkipsWarmup() {
        var position = new Position("world", 8, 0);

        String destination = CrossingPredictor.destination(position, Double.MAX_VALUE, 0, 40, "source",
                (dimension, x, z) -> new Assignment<>("destination", 1));

        assertNull(destination);
    }

    @Test
    void diagonalCornerDoesNotPredictAChunkThePositionNeverOccupies() {
        var position = new Position("world", 8, 8);

        String destination = CrossingPredictor.destination(position, 1, 1, 8, "source",
                (dimension, x, z) -> new Assignment<>(x != z ? "side" : "source", 1));

        assertNull(destination);
    }
}
