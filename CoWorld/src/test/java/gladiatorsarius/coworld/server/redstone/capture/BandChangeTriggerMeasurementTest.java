package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.management.ManagementFactory;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What one changed block costs the border path, measured on the path a block write actually takes.
 *
 * <p>Every block state change in a resident chunk runs through {@link BandChangeTrigger}: a cell in the chunk
 * interior marks nothing, and a cell in one of the four band columns revises its chunk and queues that chunk's four
 * boundaries. That is the whole per-changed-block cost of the border capture, so it is what this measures: the
 * interior path, and the edge path a contraption beside a border pays on every block it moves.
 *
 * <p>The measurement is taken through the trigger's own package-private entry point with a real topology and a
 * driver whose capture is a stub, so it measures the marking path and not a level read. Timings are printed, not
 * asserted: the assertions are the answers the path has to give - an interior cell queues nothing, an edge cell
 * queues the four boundaries of its chunk exactly once - so a slow machine cannot fail the test.
 */
class BandChangeTriggerMeasurementTest {
    private static final String DIMENSION = "test:world";
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final int WARMUP = 100_000;
    private static final int ITERATIONS = 500_000;

    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> java.util.List.of()));
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
        (server, request, tokens) -> Optional.empty(), (server, dimension, chunk) -> true);

    @AfterEach
    void stop() {
        BandChangeTrigger.clear();
    }

    @Test
    void measuresTheInteriorAndEdgePathsOfAChangedBlock() {
        for (int chunkX = -2; chunkX <= 0; chunkX++) {
            for (int chunkZ = -2; chunkZ <= 0; chunkZ++) {
                driver.observe(DIMENSION, MIN_Y, HEIGHT, new Chunk(chunkX, chunkZ));
            }
        }
        var trigger = new BandChangeTrigger(driver);
        BandChangeTrigger.install(driver);
        int queuedAfterObserve = driver.queued();

        long interior = measure(trigger, 8, 8);
        int queuedAfterInterior = driver.queued();
        long edge = measure(trigger, 0, 8);
        int queuedAfterEdge = driver.queued();

        assertEquals(queuedAfterObserve, queuedAfterInterior, "an interior cell queues no boundary");
        assertEquals(queuedAfterEdge, driver.queued(), "an edge cell leaves its chunk's boundaries queued once");
        assertEquals(queuedAfterObserve, queuedAfterEdge, "the chunk's four boundaries were already queued");
        System.out.printf(
            "changed block: interior %d ns/op, band edge %d ns/op, average over %d iterations each%n", interior, edge,
            ITERATIONS);
    }

    /** One path's cost per changed block, with the queue state the measurement leaves behind. */
    private long measure(BandChangeTrigger trigger, int localX, int localZ) {
        for (int iteration = 0; iteration < WARMUP; iteration++) {
            trigger.changed(DIMENSION, 0, 0, localX, 64, localZ);
        }
        long started = System.nanoTime();
        for (int iteration = 0; iteration < ITERATIONS; iteration++) {
            trigger.changed(DIMENSION, 0, 0, localX, 64, localZ);
        }
        return (System.nanoTime() - started) / ITERATIONS;
    }
}
