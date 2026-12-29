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
 * The piston move family is bound to one pending operation, so a boundary is evaluated with it only while the proposal
 * it was bound to is in hand.
 *
 * <p>docs/redstone.md keeps that family out of the band-summary rules and gives it the resolved proposal beside the two
 * bands. The proof here is the seam: a proven proposal that names the boundary publishes the family's dependencies, and
 * with no proposal the family is never consulted, so a boundary is resolved exactly as it was before the wiring.
 */
class PistonBoundFamilyWiringTest {
    private static final Boundary EAST = new Boundary(A, B);

    @AfterEach
    void clearHold() {
        PistonProposalHold.clear();
    }

    @Test
    void aProvenProposalPublishesTheBoundFamilysDependencies() {
        PistonProposalHold.install(new PistonProposalHold());
        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);
        var dependency = cross(EAST).getFirst();

        var result = detectWithBoundRule(EAST, (bands, proposal) -> List.of(dependency));

        assertEquals(Status.RESOLVED, result.status());
        assertEquals(List.of(dependency), result.dependencies());
        assertTrue(result.connected(), "a dependency that crosses the boundary has to read as connected");
    }

    @Test
    void withoutAProposalTheBoundFamilyIsNotConsulted() {
        PistonProposalHold.install(new PistonProposalHold());

        var result = detectWithBoundRule(EAST, (bands, proposal) -> fail("the bound family was consulted"));

        assertEquals(Status.RESOLVED, result.status());
        assertTrue(result.dependencies().isEmpty());
    }

    @Test
    void aProposalForAnotherBoundaryLeavesThisOneAlone() {
        PistonProposalHold.install(new PistonProposalHold());
        PistonProposalHold.proven(DIMENSION, footprint(new Boundary(B, C)), 10);

        var result = detectWithBoundRule(EAST, (bands, proposal) -> fail("the bound family was consulted"));

        assertEquals(Status.RESOLVED, result.status());
    }

    @Test
    void twoProposalsInOneDimensionKeepTheirOwnBoundaries() {
        PistonProposalHold.install(new PistonProposalHold());
        var other = new Boundary(B, C);
        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);
        PistonProposalHold.proven(DIMENSION, footprint(other), 10);
        var dependency = cross(other).getFirst();

        var result = detectWithBoundRule(other, (bands, proposal) -> List.of(dependency));

        assertEquals(Status.RESOLVED, result.status());
        assertEquals(List.of(dependency), result.dependencies());
    }

    @Test
    void anExpiredProposalIsNotConsulted() {
        PistonProposalHold.install(new PistonProposalHold());
        PistonProposalHold.proven(DIMENSION, footprint(EAST), 10);
        PistonProposalHold.installed().advance(10 + PistonProposalHold.HOLD_TICKS);

        var result = detectWithBoundRule(EAST, (bands, proposal) -> fail("an expired proposal was consulted"));

        assertEquals(Status.RESOLVED, result.status());
    }

    private static Detection detectWithBoundRule(Boundary boundary, BoundRule bound) {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, Set.of(),
                Set.of(Family.PISTONS_MOVING_BLOCKS), List.of(), List.of(bound));
        return new BorderBandIndex(DIMENSION, -64, 320, registry).evaluate(boundary, FIRST, FIRST,
                band(boundary, boundary.first(), FIRST), band(boundary, boundary.second(), FIRST));
    }

    /** One proposal whose footprint names exactly this boundary, with the base and head on both sides of it. */
    private static VanillaPistonMoveFootprint.Footprint footprint(Boundary boundary) {
        boolean xAxis = boundary.first().x() != boundary.second().x();
        var base = new Position(boundary.first().x() * 16 + (xAxis ? 15 : 8), 3,
                boundary.first().z() * 16 + (xAxis ? 8 : 15));
        var head = new Position(base.x() + (xAxis ? 1 : 0), 3, base.z() + (xAxis ? 0 : 1));
        return new VanillaPistonMoveFootprint.Footprint(base, head,
                List.of(new VanillaPistonMoveFootprint.Move(base, head)), List.of(),
                Map.of(boundary, Set.of(base, head)));
    }
}
