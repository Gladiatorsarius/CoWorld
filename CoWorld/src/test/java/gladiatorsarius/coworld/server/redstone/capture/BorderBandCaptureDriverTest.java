package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BorderBandCaptureDriverTest {
    private static final String DIMENSION = "test:world";
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk A = new Chunk(-2, -2);
    private static final Chunk B = new Chunk(-1, -2);
    private static final Chunk C = new Chunk(-2, -1);
    private static final Chunk D = new Chunk(-1, -1);
    private static final Boundary EAST = new Boundary(A, B);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;

    private final List<BorderBandCaptureDriver.Request> requests = new ArrayList<>();
    private BorderTopology topology;
    private BorderBandCaptureDriver driver;
    private boolean refuse;

    @BeforeEach
    void start() {
        topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
        driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(), (server, request, tokens) -> {
            requests.add(request);
            return refuse ? Optional.empty() : Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT, Map.of()));
        });
    }

    @Test
    void reMarksARefusedBoundaryOnceWhenTheMissingSideBecomesResident() {
        var resident = new java.util.concurrent.atomic.AtomicBoolean(false);
        var counts = new java.util.ArrayList<BorderBandCaptureDriver.Request>();
        driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> {
                counts.add(request);
                return refuse ? Optional.empty() : Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT, Map.of()));
            },
            (server, dimension, chunk) -> resident.get() || chunk.equals(A));
        refuse = true;
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);
        int afterRefusal = counts.size();
        driver.tick(null);

        assertEquals(afterRefusal, counts.size(), "no retry while the missing side is not resident");

        resident.set(true);
        refuse = false;
        driver.tick(null);

        assertTrue(counts.size() > afterRefusal, "the boundary is re-marked once the missing side is resident");
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, EAST));
    }

    @Test
    void doesNotReMarkARefusedBoundaryWhoseSidesAreBothResident() {
        refuse = true;
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);
        int afterRefusal = requests.size();
        driver.tick(null);

        assertEquals(afterRefusal, requests.size(), "a band the rules refuse is not retried by the driver");
    }

    @Test
    void refusesABandThatIsNotTheLevels() {
        assertTrue(BorderBandCaptureDriver.bandMatchesLevel(-64, 384, -64, 384));
        assertFalse(BorderBandCaptureDriver.bandMatchesLevel(192, 16, -64, 384),
            "the resident capture reads the level's column, so another band cannot be published");
        assertFalse(BorderBandCaptureDriver.bandMatchesLevel(-64, 384, 0, 256));
    }

    @Test
    void capturesBothSidesAndResolvesTheBoundary() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);

        assertEquals(2, requests.size());
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, EAST));
        assertEquals(0, driver.queued());
    }

    @Test
    void skipsASideThatAlreadyHoldsItsCurrentRevision() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);
        driver.tick(null);

        driver.markDirty(DIMENSION, A);
        driver.tick(null);

        assertEquals(2, requests.size());
    }

    @Test
    void spendsAtMostOneTicksBudget() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, C);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, D);

        driver.tick(null);

        assertEquals(BorderBandCaptureDriver.CAPTURES_PER_TICK, requests.size());
        assertTrue(driver.queued() > 0);
    }

    @Test
    void dropsARefusedBoundaryUntilSomethingMarksItAgain() {
        refuse = true;
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);
        int afterFirstTick = requests.size();
        driver.tick(null);
        driver.markDirty(DIMENSION, A);
        driver.tick(null);

        assertEquals(2, afterFirstTick);
        assertEquals(4, requests.size());
        assertEquals(Status.MISSING, topology.status(DIMENSION, EAST));
    }

    @Test
    void doesNotQueueABoundaryWhoseOtherSideIsNotTracked() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);

        driver.tick(null);

        assertEquals(0, requests.size());
        assertEquals(List.of(), topology.tracked(DIMENSION));
    }

    @Test
    void forgetsABoundaryWhenItsOtherSideIsRetired() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.retire(DIMENSION, B);
        driver.markDirty(DIMENSION, A);
        driver.tick(null);

        assertEquals(0, requests.size());
        assertEquals(List.of(), topology.tracked(DIMENSION));
    }
}
