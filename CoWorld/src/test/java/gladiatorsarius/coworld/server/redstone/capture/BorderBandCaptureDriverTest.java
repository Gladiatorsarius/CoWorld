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
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void theTrackedSquareIsTheClaimSquarePlusOneRing() {
        var centre = new net.minecraft.world.level.ChunkPos(4, -7);
        // A claim is the square around a player measured per axis, and tracking adds one ring so a boundary has both of
        // its sides tracked: the diagonal corner of the ring is still inside.
        assertTrue(BorderBandCaptureDriver.withinSquare(centre, new Chunk(4, -7), 9));
        assertTrue(BorderBandCaptureDriver.withinSquare(centre, new Chunk(13, -16), 9));
        assertFalse(BorderBandCaptureDriver.withinSquare(centre, new Chunk(14, -7), 9));
        assertFalse(BorderBandCaptureDriver.withinSquare(centre, new Chunk(4, -17), 9));
        // Nothing is tracked for a radius that reaches nothing.
        assertFalse(BorderBandCaptureDriver.withinSquare(centre, new Chunk(5, -7), 0));
    }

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
    void aChunkWhoseBandsCannotBeReadBecauseItIsNotLoadedStopsBeingTracked() {
        driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> {
                requests.add(request);
                ResidentBorderBandCapture.noteRefusal("resident: the chunk is not loaded on this server");
                return Optional.empty();
            },
            (server, dimension, chunk) -> true);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);

        assertNull(topology.revision(DIMENSION, A),
            "a chunk whose bands this server cannot read must not stay tracked, or every seam around it keeps "
                + "no verdict and holds its whole component out of arbitration");
    }

    @Test
    void aBoundaryWhoseSideStoppedBeingTrackedBeforeTheVisitWaitsInsteadOfDropping() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);
        // B stops being tracked between the mark and the visit, which is what a chunk unload does, and the
        // entry stays queued because only the driver's own retire drops it.
        topology.retire(DIMENSION, B);

        driver.tick(null);
        assertEquals(Status.MISSING, topology.status(DIMENSION, EAST),
            "the boundary cannot resolve while one side is not tracked");

        // B is tracked again without going through the driver, so nothing marks the boundary dirty a second
        // time: the only way it is ever read is if the visit kept it waiting instead of dropping it.
        topology.observe(DIMENSION, MIN_Y, HEIGHT, B);
        driver.tick(null);

        assertEquals(Status.RESOLVED, topology.status(DIMENSION, EAST),
            "the boundary keeps its place instead of being dropped with no verdict for the life of the server");
    }

    @Test
    void reReadsASideWhoseRevisionMovedBeforeTheAccept() {
        var moved = new java.util.concurrent.atomic.AtomicBoolean();
        driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(), (server, request, tokens) -> {
            requests.add(request);
            var summary = new Summary(request.dimension(), request.boundary(), request.chunk(), request.revision(),
                request.rules(), MIN_Y, MIN_Y + HEIGHT, Map.of());
            if (moved.compareAndSet(false, true)) {
                // The chunk's revision moves while its band is being read, so this side is stale on accept.
                topology.retire(DIMENSION, request.chunk());
                topology.observe(DIMENSION, MIN_Y, HEIGHT, request.chunk());
            }
            return Optional.of(summary);
        });
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);
        driver.tick(null);

        assertEquals(Status.RESOLVED, topology.status(DIMENSION, EAST),
            "a side whose revision moved before the accept is read again instead of leaving the seam without a "
                + "verdict for the life of the server");
    }

    @Test
    void reportsAThrowOncePerBoundarySideAndModFrame() {
        var tracked = new BorderBandCaptureDriver.Tracked(DIMENSION, EAST);

        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)), "the first throw reports");
        assertFalse(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)), "the same failure stays quiet");
        assertTrue(driver.recordsFirstThrow(tracked, B, thrownAt("one", 10)),
            "the same failure on the other side of the boundary is its own line");
        assertTrue(driver.recordsFirstThrow(tracked, A, new UnsupportedOperationException("other class")),
            "another exception class is a different failure");
    }

    @Test
    void aNewModFrameOrLineOfTheSameExceptionClassStillReports() {
        var tracked = new BorderBandCaptureDriver.Tracked(DIMENSION, EAST);

        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)), "the first failure reports");
        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("two", 20)),
            "the same class from another mod frame is a new failure");
        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("two", 21)),
            "the same method at another line is a new failure, since one method can throw from several places");
    }

    @Test
    void clearingABoundarysRecordsLetsItsNextThrowReportAgain() {
        var tracked = new BorderBandCaptureDriver.Tracked(DIMENSION, EAST);
        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)));
        assertFalse(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)));

        driver.forgetBoundaryThrows(tracked);

        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)),
            "a cleared boundary reports the same failure again");
    }

    /** A throw whose stack starts inside this mod, so the frame and line in the key are the test's own. */
    /**
     * The budget is spent per side, but the queue entry is taken before the visit. A visit that runs out of budget
     * after one side drops the entry, and nothing marks that boundary again: its component then never resolves, which
     * is every component on a real server where the capture budget and the boundary count do not divide evenly.
     */
    @Test
    void aBoundaryWhoseSecondSideTheBudgetCutKeepsItsPlace() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, C);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, D);
        // One side of the first boundary is already held, so its visit spends one capture instead of two and leaves
        // an odd budget for the boundary after it.
        var held = new Summary(DIMENSION, EAST, A, topology.revision(DIMENSION, A), ID, MIN_Y, MIN_Y + HEIGHT, Map.of());
        topology.accept(held);

        for (int tick = 0; tick < 8 && driver.queued() > 0; tick++) {
            driver.tick(null);
        }

        assertEquals(0, driver.queued(), "the queue drains");
        for (var boundary : List.of(EAST, new Boundary(A, C), new Boundary(B, D), new Boundary(C, D))) {
            for (var chunk : List.of(boundary.first(), boundary.second())) {
                assertTrue(topology.summary(DIMENSION, boundary, chunk) != null,
                    "both sides of " + boundary + " were read, but " + chunk + " was dropped by the budget");
            }
        }
    }

    private static RuntimeException thrownAt(String method, int line) {
        var thrown = new IllegalStateException(method + ":" + line);
        thrown.setStackTrace(new StackTraceElement[]{
            new StackTraceElement("gladiatorsarius.coworld.Capture", method, "Capture.java", line)});
        return thrown;
    }

    @Test
    void retiringAChunkClearsTheRecordsOfItsBoundaries() {
        // retire() is public surface the server keeps, so its live behaviour keeps its test: a retired boundary must
        // not leave throw records behind for a chunk nobody tracks.
        var tracked = new BorderBandCaptureDriver.Tracked(DIMENSION, EAST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);
        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)));
        assertEquals(1, driver.distinctThrows(tracked));

        driver.retire(DIMENSION, A);

        assertEquals(0, driver.distinctThrows(tracked),
            "a retired boundary must not leave throw records behind");
    }

    @Test
    void aReadableSideDoesNotClearTheOtherSidesFailureRecord() {
        // Side A throws on every read while side B reads fine. If a success on B cleared the whole boundary, A's
        // record would be gone after the first visit and the count would be 0, which is the log stream the dedupe
        // exists to prevent. This depends on the visit order: A is boundary.first(), so it throws before B's
        // successful read in the same visit.
        driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(), (server, request, tokens) -> {
            if (request.chunk().equals(A)) {
                throw new IllegalStateException("No bounds for empty shape");
            }
            return Optional.of(new Summary(request.dimension(), request.boundary(), request.chunk(),
                request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT, Map.of()));
        });
        var tracked = new BorderBandCaptureDriver.Tracked(DIMENSION, EAST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        driver.tick(null);

        // Checked after one tick, because B is captured on the first visit and skipped afterwards: a later count would
        // be 1 under a whole-boundary clear too, and the test could not fail.
        assertEquals(1, driver.distinctThrows(tracked),
            "B's successful read must not clear A's record on the same visit");

        for (int tick = 0; tick < 2; tick++) {
            driver.markDirty(DIMENSION, EAST);
            driver.tick(null);
        }

        assertEquals(1, driver.distinctThrows(tracked),
            "and A's one failure stays one record however often the boundary is visited");
    }

    @Test
    void aSideThatReadsAgainReportsItsNextFailure() {
        var tracked = new BorderBandCaptureDriver.Tracked(DIMENSION, EAST);
        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)));

        driver.forgetSideThrows(tracked, A);

        assertEquals(0, driver.distinctThrows(tracked), "the side's record is gone");
        assertTrue(driver.recordsFirstThrow(tracked, A, thrownAt("one", 10)),
            "after a successful read the same failure reports again");
        assertEquals(1, driver.distinctThrows(tracked), "and it is still one record");
    }

    @Test
    void treatsAThrowingCaptureAsARefusalInsteadOfLettingItEscapeTheTick() {
        // The capture runs at the completed tick tail, so anything it throws reaches the server tick and stops the
        // server. An unreadable band is a refusal, which is what the capture asks for with an empty answer.
        driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> {
                throw new IllegalStateException("No bounds for empty shape");
            });
        driver.observe(DIMENSION, MIN_Y, HEIGHT, A);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, B);

        assertDoesNotThrow(() -> driver.tick(null), "a throwing capture must not escape the tick");

        assertEquals(0, driver.queued(), "a thrown capture consumes the boundary like a refusal");
        assertNotEquals(Status.RESOLVED, topology.status(DIMENSION, EAST),
            "a band that could not be read leaves the boundary unresolved");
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
    void drainsTheBorderNearestAPlayerFirst() {
        var far = new Boundary(new Chunk(40, 40), new Chunk(41, 40));
        var near = new Boundary(new Chunk(0, 0), new Chunk(1, 0));
        var entries = List.of(far, near);

        assertEquals(near, BorderBandCaptureDriver.nearest(entries, boundary -> boundary,
            List.of(new net.minecraft.world.level.ChunkPos(0, 0))),
            "the borders around a player are the ones a claim can use, so they are captured first");
    }

    @Test
    void selectsTheWholeBatchInOnePassNearestFirst() {
        var far = new Boundary(new Chunk(40, 40), new Chunk(41, 40));
        var middle = new Boundary(new Chunk(5, 0), new Chunk(6, 0));
        var near = new Boundary(new Chunk(0, 0), new Chunk(1, 0));

        assertEquals(List.of(near, middle), BorderBandCaptureDriver.nearestBatch(List.of(far, middle, near),
                boundary -> boundary, List.of(new net.minecraft.world.level.ChunkPos(0, 0)), 2),
            "the batch is the nearest entries, nearest first, chosen in one scan");
    }

    @Test
    void keepsInsertionOrderWhenNoPlayerIsConnected() {
        var first = new Boundary(new Chunk(40, 40), new Chunk(41, 40));
        var second = new Boundary(new Chunk(0, 0), new Chunk(1, 0));

        assertEquals(first, BorderBandCaptureDriver.nearest(List.of(first, second), boundary -> boundary, List.of()),
            "with nobody to measure from, the queue drains as it always did");
    }

    @Test
    void breaksATieByInsertionOrder() {
        var first = new Boundary(new Chunk(0, 0), new Chunk(1, 0));
        var second = new Boundary(new Chunk(0, -1), new Chunk(1, -1));

        assertEquals(first, BorderBandCaptureDriver.nearest(List.of(first, second), boundary -> boundary,
            List.of(new net.minecraft.world.level.ChunkPos(0, 0))), "equal distance is not a reordering");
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
    void aChangedEdgeCellMarksEveryBoundaryItsRevisionDrops() {
        // A revision is per chunk, so revising it drops that chunk's side of all four boundaries around it. Marking
        // only the boundaries the cell belongs to leaves the other three with a dropped side and no mark, and they
        // never resolve again: nothing about them changed, so nothing would mark them later.
        observeTheCorner();
        capture();

        var trigger = new BandChangeTrigger(driver);
        trigger.changed(DIMENSION, A.x(), A.z(), A.x() * 16 + 15, 5, A.z() * 16 + 8);
        capture();

        for (var boundary : CORNER) {
            assertEquals(Status.RESOLVED, topology.status(DIMENSION, boundary),
                "a change in an edge cell of one chunk must leave every boundary of that chunk resolvable, "
                    + boundary + " did not");
        }
    }

    @Test
    void anInteriorCellChangeLeavesEveryBoundaryAlone() {
        // An interior cell belongs to no band, so it cannot change what a band shows. Revising the chunk for it would
        // drop the summaries of all four boundaries with nothing to mark them, and claiming around that chunk stops.
        observeTheCorner();
        capture();
        int capturedBefore = requests.size();

        var trigger = new BandChangeTrigger(driver);
        trigger.changed(DIMENSION, A.x(), A.z(), A.x() * 16 + 8, 5, A.z() * 16 + 8);
        capture();

        assertEquals(capturedBefore, requests.size(), "an interior change must not re-read a band");
        for (var boundary : CORNER) {
            assertEquals(Status.RESOLVED, topology.status(DIMENSION, boundary),
                "an interior change must not disturb " + boundary);
        }
    }

    private static final List<Boundary> CORNER = List.of(EAST, new Boundary(A, C), new Boundary(B, D),
        new Boundary(C, D));

    /** Four chunks round a corner, so every one of them takes part in two boundaries. */
    private void observeTheCorner() {
        for (var chunk : List.of(A, B, C, D)) {
            driver.observe(DIMENSION, MIN_Y, HEIGHT, chunk);
            driver.markDirty(DIMENSION, chunk);
        }
    }

    /** Runs the capture until its queue drains, the way the server's tick does. */
    private void capture() {
        for (int pass = 0; pass < 200 && driver.queued() > 0; pass++) {
            driver.tick(null);
        }
        assertEquals(0, driver.queued(), "the capture left boundaries queued");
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
