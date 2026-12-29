package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The piston move family is bound to one proposal, so a boundary is evaluated with it only when the evaluation was
 * handed the layer its capture carried.
 *
 * <p>docs/redstone.md keeps that family out of the band-summary rules and gives it the resolved proposal beside the two
 * bands. The layer is data: it arrives with the summary, a boundary the proposal does not name refuses rather than
 * publishing a partial footprint, and the hold keeps it readable past the release so the capture that follows can
 * carry it.
 */
class PistonBoundFamilyWiringTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Boundary OTHER = new Boundary(B, C);

    @AfterEach
    void clearHold() {
        PistonProposalHold.clear();
    }

    @Test
    void anEvaluationBindsTheProposalLayerItsCaptureCarried() {
        var dependency = cross(EAST).getFirst();

        var result = detectWithBoundRule(EAST, (bands, proposal) -> List.of(dependency), footprint(EAST));

        assertEquals(Status.RESOLVED, result.status());
        assertEquals(List.of(dependency), result.dependencies());
        assertTrue(result.connected(), "a dependency that crosses the boundary has to read as connected");
    }

    @Test
    void aCaptureWithoutAProposalDoesNotConsultTheBoundFamily() {
        var result = detectWithBoundRule(EAST, (bands, proposal) -> fail("the bound family was consulted"), null);

        assertEquals(Status.RESOLVED, result.status());
        assertTrue(result.dependencies().isEmpty());
    }

    @Test
    void theRealRuleRefusesAProposalThatDoesNotNameThisBoundary() {
        var rule = new VanillaPistonMoveRule(token -> null);
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, Set.of(),
                Set.of(Family.PISTONS_MOVING_BLOCKS), List.of(), List.of(rule::dependencies));
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry);

        var result = index.evaluate(EAST, FIRST, FIRST,
                band(EAST, EAST.first(), FIRST, List.of(footprint(OTHER))),
                band(EAST, EAST.second(), FIRST, List.of()));

        assertEquals(Status.UNSUPPORTED, result.status());
        assertTrue(result.dependencies().isEmpty());
    }

    @Test
    void theProposalStaysReadableUntilAnEvaluationConsumesIt() {
        PistonProposalHold.install(new PistonProposalHold());
        var footprint = footprint(EAST);
        PistonProposalHold.proven(DIMENSION, footprint, 10);

        assertEquals(List.of(footprint), PistonProposalHold.proposalsFor(DIMENSION, EAST));
        assertTrue(PistonProposalHold.proposalsFor(DIMENSION, OTHER).isEmpty(), "another boundary has none");

        PistonProposalHold.consumed(DIMENSION, EAST);

        assertTrue(PistonProposalHold.proposalsFor(DIMENSION, EAST).isEmpty(), "a consumed layer is spent");
    }

    @Test
    void twoProposalsOnOneBoundaryAreBothKept() {
        PistonProposalHold.install(new PistonProposalHold());
        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);
        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);

        // Two pistons resolving on one border in one tick are ordinary, so the second must not overwrite the first.
        assertEquals(2, PistonProposalHold.proposalsFor(DIMENSION, EAST).size());
    }

    @Test
    void aBoundaryWhoseProposalsOverflowedRefuses() {
        PistonProposalHold.install(new PistonProposalHold());
        for (int i = 0; i < PistonProposalHold.MAX_PROPOSALS; i++) {
            PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);
        }
        assertFalse(PistonProposalHold.overflowed(DIMENSION, EAST));

        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);

        assertTrue(PistonProposalHold.overflowed(DIMENSION, EAST), "the proposal that did not fit is not kept");
        var result = detectWithBoundRule(EAST, (bands, proposal) -> List.of(), null);
        assertEquals(Status.UNSUPPORTED, result.status(), "a move the evaluation cannot see refuses the boundary");

        var released = PistonProposalHold.installed().advance(10 + PistonProposalHold.PROPOSAL_TICKS);

        assertFalse(PistonProposalHold.overflowed(DIMENSION, EAST), "the marker expires with the proposals");
        assertTrue(released.contains(new PistonProposalHold.Held(DIMENSION, EAST)),
                "the expired overflow is released so the caller recaptures it");
        assertEquals(Status.RESOLVED, detectWithBoundRule(EAST, (bands, proposal) -> List.of(), null).status(),
                "the boundary resolves again once the overflow has expired");
    }

    @Test
    void aProposalExpiresOnItsOwn() {
        PistonProposalHold.install(new PistonProposalHold());
        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);
        PistonProposalHold.installed().advance(10 + PistonProposalHold.HOLD_TICKS);

        assertFalse(PistonProposalHold.proposalsFor(DIMENSION, EAST).isEmpty(), "the release capture still reads it");

        PistonProposalHold.installed().advance(10 + PistonProposalHold.PROPOSAL_TICKS);

        assertTrue(PistonProposalHold.proposalsFor(DIMENSION, EAST).isEmpty(), "an unread proposal does not sit");
    }

    private static Detection detectWithBoundRule(Boundary boundary, BoundRule bound,
                                                 VanillaPistonMoveFootprint.Footprint proposal) {
        var proposals = proposal == null ? List.<VanillaPistonMoveFootprint.Footprint>of() : List.of(proposal);
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, Set.of(),
                Set.of(Family.PISTONS_MOVING_BLOCKS), List.of(), List.of(bound));
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry);
        return index.evaluate(boundary, FIRST, FIRST,
                band(boundary, boundary.first(), FIRST, proposals), band(boundary, boundary.second(), FIRST,
                        List.of()));
    }

    private static Summary band(Boundary boundary, Chunk chunk, Revision revision,
                                List<VanillaPistonMoveFootprint.Footprint> proposals) {
        return new Summary(DIMENSION, boundary, chunk, revision, ID, -64, 320, Map.of(), BandFacts.NONE, proposals);
    }

    /** One proposal whose footprint names exactly this boundary, with the base and head on both sides of it. */
    private static VanillaPistonMoveFootprint.Footprint footprint(Boundary boundary) {
        boolean xAxis = boundary.first().x() != boundary.second().x();
        var base = new Position(boundary.first().x() * 16 + (xAxis ? 15 : 8), 3,
                boundary.first().z() * 16 + (xAxis ? 8 : 15));
        var head = new Position(base.x() + (xAxis ? 1 : 0), 3, base.z() + (xAxis ? 0 : 1));
        return VanillaPistonMoveFootprint.restore(-64, 320, base, head,
                List.of(new VanillaPistonMoveFootprint.Move(head, new Position(head.x() + (xAxis ? 1 : 0), 3,
                        head.z() + (xAxis ? 0 : 1)))), List.of());
    }
}
