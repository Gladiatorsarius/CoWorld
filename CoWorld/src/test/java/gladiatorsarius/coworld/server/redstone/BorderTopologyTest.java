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

    private static Summary band(Boundary boundary, Chunk chunk, Revision revision) {
        return new Summary(DIMENSION, boundary, chunk, revision, ID, MIN_Y, MIN_Y + HEIGHT, Map.of());
    }
}
