package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BorderTopologyTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;

    private final BorderTopology topology = new BorderTopology(
            registry(Coverage.COMPLETE, bands -> cross(bands.boundary())));

    @Test
    void reportsMissingUntilBothSidesAreAccepted() {
        var first = observe(A);
        var second = observe(B);

        assertEquals(Status.MISSING, topology.accept(band(EAST, A, first)));
        assertEquals(Status.RESOLVED, topology.accept(band(EAST, B, second)));
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, EAST));
    }

    @Test
    void reportsAConnectedBoundaryFromTheAcceptedBands() {
        topology.accept(band(EAST, A, observe(A)));
        topology.accept(band(EAST, B, observe(B)));

        assertEquals(Status.RESOLVED, topology.status(DIMENSION, EAST));
        assertEquals(List.of(EAST), topology.tracked(DIMENSION));
    }

    @Test
    void answersATrackedChunksFourSidesFromTheTrackedSet() {
        observe(A);

        assertEquals(Boundary.around(A), topology.boundaries(DIMENSION, A));
    }

    @Test
    void answersNoSidesForAChunkItDoesNotTrack() {
        assertNull(topology.boundaries(DIMENSION, A));

        observe(A);
        topology.retire(DIMENSION, A);

        assertNull(topology.boundaries(DIMENSION, A), "a retired chunk's sides go with it");
    }

    @Test
    void aBlockChangeKeepsTheTrackedBoundaryListTheClaimRoundReads() {
        // The claim round asks for this list every round over a world that changes constantly, so a revision must not
        // throw the cached list away: the tracked set did not change, only a chunk's revision did.
        observe(A);
        observe(B);
        var before = topology.tracked(DIMENSION);

        assertNotNull(topology.revise(DIMENSION, A));
        var after = topology.tracked(DIMENSION);

        assertEquals(before, after);
        assertTrue(before == after, "a revision must not rebuild the tracked boundary list");
    }

    @Test
    void trackingAChunkRebuildsTheTrackedBoundaryList() {
        observe(A);
        assertTrue(topology.tracked(DIMENSION).isEmpty());

        observe(B);

        assertEquals(List.of(EAST), topology.tracked(DIMENSION));
    }

    @Test
    void dropsASummaryOfAnUntrackedChunk() {
        observe(A);

        assertEquals(Status.MISSING, topology.accept(band(EAST, B, FIRST)));
        assertEquals(Status.MISSING, topology.status(DIMENSION, EAST));
    }

    @Test
    void dropsASummaryFromAnOlderRevision() {
        observe(A);
        var second = observe(B);

        assertEquals(Status.STALE, topology.accept(band(EAST, B, NEXT)));
        assertEquals(Status.MISSING, topology.accept(band(EAST, A, observe(A))));
        assertEquals(Status.RESOLVED, topology.accept(band(EAST, B, second)));
    }

    @Test
    void refusesABoundaryWhoseSummaryCarriesAnotherIdentity() {
        var first = observe(A);
        var second = observe(B);
        var foreign = new DependencyRuleRegistry.Identity("test-game", "other-mods", 1);

        topology.accept(band(EAST, A, first));
        var status = topology.accept(new Summary(DIMENSION, EAST, B, second, foreign, MIN_Y, MIN_Y + HEIGHT, Map.of()));

        assertEquals(Status.UNSUPPORTED, status);
    }

    @Test
    void forgetsABoundaryOnceAChunkIsRetired() {
        topology.accept(band(EAST, A, observe(A)));
        topology.accept(band(EAST, B, observe(B)));

        topology.retire(DIMENSION, B);

        assertNull(topology.revision(DIMENSION, B));
        assertEquals(Status.MISSING, topology.status(DIMENSION, EAST));
        assertEquals(List.of(), topology.tracked(DIMENSION));
    }

    @Test
    void givesAReloadedChunkAFreshRevision() {
        var first = observe(A);
        topology.retire(DIMENSION, A);

        assertNotNull(topology.observe(DIMENSION, MIN_Y, HEIGHT, A));
        assertEquals(Status.STALE, topology.accept(band(EAST, A, first)));
    }

    @Test
    void refusesADifferentBuildHeightForATrackedDimension() {
        observe(A);

        assertThrows(IllegalArgumentException.class, () -> topology.observe(DIMENSION, MIN_Y, HEIGHT - 16, A));
    }

    @Test
    void trackingANeighbourAddsItsBoundariesAndRetiringItTakesThemBack() {
        observe(A);
        observe(B);
        var before = topology.tracked(DIMENSION);
        assertEquals(List.of(EAST), before);

        observe(C);
        var withNeighbour = topology.tracked(DIMENSION);
        assertTrue(withNeighbour.contains(new Boundary(B, C)), "the neighbour's own border is tracked too");
        assertTrue(withNeighbour.size() > before.size());

        topology.retire(DIMENSION, C);

        assertEquals(before, topology.tracked(DIMENSION), "the cached list is rebuilt when the tracked set changes");
    }

    private Revision observe(Chunk chunk) {
        return topology.observe(DIMENSION, MIN_Y, HEIGHT, chunk);
    }

    /** A topology whose revisions are stamped from these generations, the way the server stamps them from its ledger. */
    private BorderTopology ownedBy(Map<Chunk, Long> generations) {
        var owned = new BorderTopology(registry(Coverage.COMPLETE, bands -> cross(bands.boundary())));
        owned.generation((dimension, chunk) -> generations.getOrDefault(chunk, 0L));
        return owned;
    }

    @Test
    void stampsEveryRevisionWithTheGenerationTheOwnershipAnswers() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        generations.put(A, 3L);

        assertEquals(3L, owned.observe(DIMENSION, MIN_Y, HEIGHT, A).generation(),
            "a chunk that starts being tracked is stamped with the generation it is held at");

        generations.put(A, 4L);
        assertEquals(4L, owned.revise(DIMENSION, A).generation(),
            "a block change reads the generation too, so the capture after it is read under the same owner");
    }

    @Test
    void reStampsAChunkWhoseOwnerMovedAndDropsWhatItsBandsDecided() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        var first = owned.observe(DIMENSION, MIN_Y, HEIGHT, A);
        var second = owned.observe(DIMENSION, MIN_Y, HEIGHT, B);
        owned.accept(band(EAST, A, first));
        assertEquals(Status.RESOLVED, owned.accept(band(EAST, B, second)));

        generations.put(A, 1L);
        var moved = owned.ownershipMoved(DIMENSION, A);

        assertEquals(1L, moved.generation());
        assertNull(owned.summary(DIMENSION, EAST, A), "a band read under the previous owner is not evidence now");
        assertEquals(Status.MISSING, owned.status(DIMENSION, EAST), "its boundary waits for both sides again");
        assertNotNull(owned.summary(DIMENSION, EAST, B), "the side that did not move keeps its band");
    }

    @Test
    void answersAChunkWhoseOwnerDidNotMoveUnchanged() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        owned.observe(DIMENSION, MIN_Y, HEIGHT, A);
        var second = owned.observe(DIMENSION, MIN_Y, HEIGHT, B);
        generations.put(A, 1L);
        var moved = owned.ownershipMoved(DIMENSION, A);
        owned.accept(band(EAST, A, moved));
        owned.accept(band(EAST, B, second));

        assertEquals(moved, owned.ownershipMoved(DIMENSION, A),
            "a chunk the ledger still holds at this generation pays no revision for the ask");
        assertEquals(Status.RESOLVED, owned.status(DIMENSION, EAST), "the evidence it just accepted stays");
    }

    @Test
    void aBlockChangeThatStampsBelowTheGraphLeavesTheBoundaryStale() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        generations.put(A, 2L);
        var second = owned.observe(DIMENSION, MIN_Y, HEIGHT, B);
        owned.observe(DIMENSION, MIN_Y, HEIGHT, A);

        // The ledger answers behind the stamp and a block change re-stamps at that lower generation. The store takes
        // the lower revision while the graph keeps the newer one, so the band read after the block change can never be
        // accepted: the boundary stays unresolved, and nothing about the chunk heals it by itself.
        generations.put(A, 1L);
        var revised = owned.revise(DIMENSION, A);
        assertEquals(1L, revised.generation(), "a block change stamps the generation the ledger answers");

        assertEquals(Status.MISSING, owned.accept(band(EAST, A, revised)),
            "one side alone decides nothing, and the band is stored as the store's revision says");
        assertEquals(Status.STALE, owned.accept(band(EAST, B, second)),
            "the graph holds a newer stamp for A, so the band read after the block change is not evidence");
        assertEquals(Status.STALE, owned.status(DIMENSION, EAST), "the boundary keeps refusing the same side");

        // The next block change in that chunk surfaces it again and reaches the same answer, because the stamp it
        // writes is still the one the graph already moved past.
        var again = owned.revise(DIMENSION, A);
        owned.accept(band(EAST, A, again));
        assertEquals(Status.STALE, owned.status(DIMENSION, EAST),
            "the refusal is reported again rather than the boundary silently resolving");
    }

    @Test
    void answersNoRevisionForAChunkItDoesNotTrack() {
        assertNull(topology.ownershipMoved(DIMENSION, A));
    }

    @Test
    void keepsTheNewerStampWhenTheAnswerWouldMoveItBackwards() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        generations.put(A, 2L);
        var observed = owned.observe(DIMENSION, MIN_Y, HEIGHT, A);

        generations.put(A, 1L);

        assertEquals(observed, owned.ownershipMoved(DIMENSION, A),
            "the graph keeps the newer stamp, so a revision below it would leave the two disagreeing");
        assertEquals(observed, owned.ownershipMoved(DIMENSION, A),
            "a repeated answer behind the stamp keeps it too, and is reported once rather than on every ask");

        generations.put(A, 3L);
        var moved = owned.ownershipMoved(DIMENSION, A);
        assertEquals(3L, moved.generation(), "an answer ahead of the stamp is a move and re-stamps the chunk");

        generations.put(A, 2L);
        assertEquals(moved, owned.ownershipMoved(DIMENSION, A),
            "a new episode behind the new stamp keeps the newer one as well");
    }

    @Test
    void reportsAnAnswerBehindTheStampOnceAndAgainAfterAReStamp() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        generations.put(A, 2L);
        owned.observe(DIMENSION, MIN_Y, HEIGHT, A);
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            generations.put(A, 1L);
            owned.ownershipMoved(DIMENSION, A);

            // CoWorldLog.debug emits at INFO: the level is gated by the configured debug switch, not by the event
            // level, which is what keeps a debug line visible without depending on the backend's own filtering.
            assertEquals("INFO", capture.only("[redstone] ownership answer behind the stamp"));
            var line = capture.lines().getFirst().message();
            assertTrue(line.contains("dimension=" + DIMENSION), line);
            assertTrue(line.contains("chunk=" + A.x() + "," + A.z()), line);
            assertTrue(line.contains("stamp=2"), line);
            assertTrue(line.contains("answer=1"), line);

            owned.ownershipMoved(DIMENSION, A);
            assertEquals(1, capture.lines().size(), "the same episode is not reported twice: " + capture.lines());

            generations.put(A, 3L);
            owned.ownershipMoved(DIMENSION, A);
            assertEquals(1, capture.lines().size(), "an answer ahead of the stamp is a move, not a refusal: "
                + capture.lines());

            generations.put(A, 2L);
            owned.ownershipMoved(DIMENSION, A);
            assertEquals(2, capture.lines().size(), "a re-stamp starts a new episode, and it is reported: "
                + capture.lines());
        } finally {
            gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
        }
    }

    @Test
    void reportsAgainWhenAChunkIsTrackedAgainAfterBeingRetired() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        generations.put(A, 2L);
        owned.observe(DIMENSION, MIN_Y, HEIGHT, A);
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            generations.put(A, 1L);
            owned.ownershipMoved(DIMENSION, A);
            assertEquals(1, capture.lines().size(), "the first episode is reported: " + capture.lines());

            // A retired chunk is not tracked, so the episode it was in goes with it: tracked again, the same answer
            // is a new episode and is reported again.
            owned.retire(DIMENSION, A);
            owned.observe(DIMENSION, MIN_Y, HEIGHT, A);
            generations.put(A, 0L);
            owned.ownershipMoved(DIMENSION, A);

            assertEquals(2, capture.lines().size(), "a chunk tracked again is a new episode: " + capture.lines());
        } finally {
            gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
        }
    }

    @Test
    void reportsNothingWhenTheAnswerIsAheadOfTheStamp() {
        var generations = new java.util.HashMap<Chunk, Long>();
        var owned = ownedBy(generations);
        owned.observe(DIMENSION, MIN_Y, HEIGHT, A);
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");

        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            generations.put(A, 1L);
            owned.ownershipMoved(DIMENSION, A);

            assertEquals(0, capture.lines().size(), "nothing was behind the stamp, so nothing is reported: "
                + capture.lines());
        } finally {
            gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
        }
    }

    private static Summary band(Boundary boundary, Chunk chunk, Revision revision) {
        return new Summary(DIMENSION, boundary, chunk, revision, ID, MIN_Y, MIN_Y + HEIGHT, Map.of());
    }
}
