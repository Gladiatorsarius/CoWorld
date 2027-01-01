package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BandChangeTriggerTest {
    private static final Chunk CHUNK = new Chunk(-2, -2);
    private static final int ORIGIN_X = -32;
    private static final int ORIGIN_Z = -32;

    @Test
    void anInteriorCellTouchesNoBandColumn() {
        assertFalse(BandChangeTrigger.touchesBand(8, 8));
        assertFalse(BandChangeTrigger.touchesBand(2, 8));
        assertFalse(BandChangeTrigger.touchesBand(13, 13));
    }

    @Test
    void theFirstTwoAndLastTwoColumnsTouchABand() {
        for (int local : new int[]{0, 1, 14, 15}) {
            assertTrue(BandChangeTrigger.touchesBand(local, 8), "column " + local + " on x");
            assertTrue(BandChangeTrigger.touchesBand(8, local), "column " + local + " on z");
        }
    }

    @Test
    void aCornerCellTouchesBothOfItsBands() {
        assertTrue(BandChangeTrigger.touchesBand(0, 0));
        assertTrue(BandChangeTrigger.touchesBand(15, 15));
    }

    /**
     * The allocation-free test is the one the changed-block path runs, and the boundary test is the rule it stands
     * for, so the two agree on every cell of a chunk: a cell is in a band exactly when one of its two local columns
     * is one of the four band columns.
     */
    @Test
    void agreesWithTheBoundaryRuleOnEveryCellOfAChunk() {
        for (int localX = 0; localX < 16; localX++) {
            for (int localZ = 0; localZ < 16; localZ++) {
                assertEquals(touchedByBoundaryRule(localX, localZ).isEmpty(), !BandChangeTrigger.touchesBand(localX, localZ),
                    "cell " + localX + "," + localZ);
            }
        }
    }

    private static List<Boundary> touchedByBoundaryRule(int localX, int localZ) {
        var cell = new Position(ORIGIN_X + localX, 3, ORIGIN_Z + localZ);
        var boundaries = new ArrayList<Boundary>(2);
        for (var boundary : Boundary.around(CHUNK)) {
            if (boundary.includes(CHUNK, cell)) {
                boundaries.add(boundary);
            }
        }
        return boundaries;
    }

    /**
     * The marking path itself. The chunk is tracked first, so the question is what the change does to it and not
     * whether a boundary could be queued at all: a cell in the interior revises nothing, and a cell in a band column
     * revises the chunk whose bands it changes.
     */
    @Test
    void aCellInTheChunkInteriorRevisesNothing() {
        var driver = trackedDriver();
        var before = driver.topology().revision(DIMENSION, CHUNK);

        new BandChangeTrigger(driver).changed(DIMENSION, CHUNK.x(), CHUNK.z(), ORIGIN_X + 8, 64, ORIGIN_Z + 8);

        assertEquals(before, driver.topology().revision(DIMENSION, CHUNK), "an interior cell revised its chunk");
    }

    @Test
    void aCellInABandColumnRevisesItsChunk() {
        var driver = trackedDriver();
        var before = driver.topology().revision(DIMENSION, CHUNK);

        new BandChangeTrigger(driver).changed(DIMENSION, CHUNK.x(), CHUNK.z(), ORIGIN_X, 64, ORIGIN_Z + 8);

        assertNotEquals(before, driver.topology().revision(DIMENSION, CHUNK),
            "a band column did not revise the chunk whose bands it changed");
    }

    private static final String DIMENSION = "test:world";
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;

    private BorderBandCaptureDriver trackedDriver() {
        var topology = new BorderTopology(
            TestRuleSets.complete(new Identity("test-game", "test-mods", 1), bands -> List.of()));
        var driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.empty(), (server, dimension, chunk) -> true);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, CHUNK);
        return driver;
    }
}
