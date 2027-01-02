package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Footprint;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Move;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static gladiatorsarius.coworld.server.redstone.VanillaPistonMoveRule.DeferralOutcome.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaPistonMoveRuleTest {
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, D);
    // A's east seam column is local x 15 (world -17), B's west seam column is local x 0 (world -16).
    private static final Position BASE = new Position(-19, 3, -24);
    private static final Position HEAD = new Position(-18, 3, -24);
    private static final Position SEAM = new Position(-17, 3, -24);
    private static final Position ACROSS = new Position(-16, 3, -24);
    private static final Position INSIDE_B = new Position(-15, 3, -24);
    // The shared corner cell is in A's band for both boundaries.
    private static final Position CORNER = new Position(-17, 3, -17);
    private static final Position CORNER_ACROSS_Z = new Position(-17, 3, -16);
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final Detection NO_MATCH = new Detection(Status.RESOLVED, List.of(), false);
    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);
    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void publishesTheMoveEdgeForAMoveAcrossTheBoundary() {
        var result = detect(X, footprint(List.of(new Move(SEAM, ACROSS)), List.of(), BASE, HEAD), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(move(SEAM, ACROSS)), true), result);
    }

    @Test
    void aMoveAtTheMinimumBuildHeightIsStillInsideTheBand() {
        var low = new Position(-17, -64, -24);
        var lowAcross = new Position(-16, -64, -24);

        var result = detect(X, footprint(List.of(new Move(low, lowAcross)), List.of(), BASE, HEAD), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(move(low, lowAcross)), true), result);
    }

    @Test
    void aMoveAtTheExclusiveBuildHeightIsOutsideTheBand() {
        var high = new Position(-17, 320, -24);
        var highAcross = new Position(-16, 320, -24);

        var result = detect(X, footprint(List.of(new Move(high, highAcross)), List.of(), BASE, HEAD), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void publishesNoEdgeForAMoveInsideOneChunk() {
        var result = detect(X, footprint(List.of(new Move(SEAM, new Position(-17, 3, -23))), List.of(), BASE, HEAD),
                Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void publishesNoEdgeForAMoveThatCrossesAnotherBoundary() {
        var proposal = footprint(Set.of(X, Z), List.of(new Move(CORNER, CORNER_ACROSS_Z)), List.of(), BASE, HEAD);

        var result = detect(X, proposal, Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void keepsTheProposalOrderOfEveryCrossingMove() {
        var first = new Move(SEAM, ACROSS);
        var second = new Move(new Position(-17, 4, -24), new Position(-16, 4, -24));

        var result = detect(X, footprint(List.of(first, second), List.of(), BASE, HEAD), Map.of());

        assertEquals(List.of(move(SEAM, ACROSS), move(second.source(), second.destination())),
                result.dependencies());
    }

    @Test
    void publishesTheHeadEdgeWhenTheHeadSitsAcrossTheSeam() {
        var result = detect(X, footprint(List.of(), List.of(), SEAM, ACROSS), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(move(SEAM, ACROSS)), true), result);
    }

    @Test
    void publishesNoHeadEdgeWhenTheBaseAndHeadShareAChunk() {
        var result = detect(X, footprint(List.of(), List.of(), BASE, HEAD), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void publishesTheObserverInputOfAMovedSourceToAStationaryObserverAcrossTheSeam() {
        var result = detect(X, footprint(List.of(new Move(SEAM, new Position(-17, 3, -23))), List.of(), BASE, HEAD),
                Map.of(ACROSS, "observer-west"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(SEAM, ACROSS)), true), result);
    }

    @Test
    void publishesTheObserverInputOfADestinationToAStationaryObserverAcrossTheSeam() {
        var result = detect(X, footprint(List.of(new Move(INSIDE_B, ACROSS)), List.of(), BASE, HEAD),
                Map.of(SEAM, "observer-east"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(ACROSS, SEAM)), true), result);
    }

    @Test
    void publishesTheObserverInputOfADestroyedCellAcrossTheSeam() {
        var result = detect(X, footprint(List.of(), List.of(ACROSS), BASE, HEAD), Map.of(SEAM, "observer-east"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(ACROSS, SEAM)), true), result);
    }

    @Test
    void publishesTheObserverInputOfTheBaseToAStationaryObserverAcrossTheSeam() {
        var result = detect(X, footprint(List.of(), List.of(), SEAM, HEAD), Map.of(ACROSS, "observer-west"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(SEAM, ACROSS)), true), result);
    }

    @Test
    void publishesTheObserverInputOfTheHeadCellToAStationaryObserverAcrossTheSeam() {
        var result = detect(X, footprint(List.of(), List.of(), HEAD, SEAM), Map.of(ACROSS, "observer-west"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(SEAM, ACROSS)), true), result);
    }

    @Test
    void anObserverAtTheMinimumBuildHeightStillWatchesTheMovedCell() {
        var watched = new Position(-17, -64, -23);
        var observer = new Position(-16, -64, -23);

        var result = detect(X, footprint(List.of(new Move(SEAM, watched)), List.of(), BASE, HEAD),
                Map.of(observer, "observer-west"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(watched, observer)), true), result);
    }

    @Test
    void anObserverSouthOfTheMovedCellAcrossTheZBoundaryWatchesIt() {
        // The observer's own step is the one that leaves the band here, so the z arithmetic is what finds it.
        var watched = new Position(-24, 3, -17);
        var observer = new Position(-24, 3, -16);

        var result = detect(Z, footprint(Set.of(Z), List.of(new Move(new Position(-24, 3, -18), watched)),
                List.of(), BASE, HEAD), Map.of(observer, "observer-north"));

        assertDetection(new Detection(Status.RESOLVED, List.of(watch(watched, observer)), true), result);
    }

    @Test
    void publishesNoObserverInputWhenTheObserverWatchesAnotherCell() {
        var result = detect(X, footprint(List.of(new Move(SEAM, new Position(-17, 3, -23))), List.of(), BASE, HEAD),
                Map.of(ACROSS, "observer-north"));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void publishesNoObserverInputForAnObserverInsideTheProposal() {
        var result = detect(X, footprint(List.of(new Move(ACROSS, INSIDE_B)), List.of(SEAM), BASE, HEAD),
                Map.of(ACROSS, "observer-west"));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void leavesAnObserverInAPerpendicularChunkToItsOwnBoundary() {
        var perpendicular = new Position(-17, 3, -16);
        var result = detect(X, footprint(List.of(), List.of(CORNER), BASE, HEAD), Map.of(perpendicular, "observer-south"));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void refusesWhenAnObserverTokenDoesNotResolve() {
        var result = detect(X, footprint(List.of(), List.of(SEAM), BASE, HEAD), Map.of(ACROSS, "unknown-fixture"));

        assertEquals(REFUSED, result);
    }

    @Test
    void ignoresATokenThatIsNotAnObserver() {
        var result = detect(X, footprint(List.of(), List.of(SEAM), BASE, HEAD), Map.of(ACROSS, "stone"));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void refusesAnIncompleteProposalRatherThanPublishingAPartialOne() {
        var result = detect(X, footprint(List.of(), List.of(), null, HEAD), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesABoundaryTheProposalDoesNotName() {
        var proposal = footprint(Set.of(Z), List.of(), List.of(), BASE, HEAD);

        var result = detect(X, proposal, Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void publishesNothingForAnEmptyProposalInsideOneChunk() {
        var result = detect(X, footprint(List.of(), List.of(), BASE, HEAD), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void aServerOwnedProposalProceeds() {
        var result = VanillaPistonMoveRule.deferral(WORLD, ledger, 1, footprint(
                List.of(new Move(SEAM, ACROSS)), List.of(), BASE, HEAD));

        assertEquals(new VanillaPistonMoveRule.Deferral(PROCEED, Set.of(A, B), Set.of(INSTANCE)), result);
    }

    @Test
    void aTickZeroIsAccepted() {
        // The guard refuses a negative tick, and tick zero is a real tick: a server that has just started asks here.
        var result = VanillaPistonMoveRule.deferral(WORLD, ledger, 0, footprint(
                List.of(new Move(SEAM, ACROSS)), List.of(), BASE, HEAD));

        assertEquals(new VanillaPistonMoveRule.Deferral(PROCEED, Set.of(A, B), Set.of(INSTANCE)), result);
    }

    @Test
    void joiningASubServerAndTheServerDefersTheOperation() {
        offload(unit(A), ALICE);

        var result = VanillaPistonMoveRule.deferral(WORLD, ledger, 5, footprint(
                List.of(new Move(SEAM, ACROSS)), List.of(), BASE, HEAD));

        assertEquals(new VanillaPistonMoveRule.Deferral(DEFER, Set.of(A, B), Set.of(INSTANCE, ALICE)), result);
    }

    @Test
    void aProposalWhoseBaseSitsInTheOtherChunkStillCountsThatChunk() {
        offload(unit(A), ALICE);

        var result = VanillaPistonMoveRule.deferral(WORLD, ledger, 5, footprint(
                List.of(), List.of(), ACROSS, INSIDE_B));

        assertEquals(new VanillaPistonMoveRule.Deferral(PROCEED, Set.of(B), Set.of(INSTANCE)), result);
    }

    @Test
    void anActiveReservationOnATouchedChunkIsUnresolved() {
        ledger.offer(unit(A), INSTANCE, ALICE, 1).orElseThrow();

        var result = VanillaPistonMoveRule.deferral(WORLD, ledger, 2, footprint(
                List.of(new Move(SEAM, ACROSS)), List.of(), BASE, HEAD));

        assertEquals(new VanillaPistonMoveRule.Deferral(UNRESOLVED, Set.of(), Set.of()), result);
    }

    @Test
    void rejectsANegativeServerTick() {
        var proposal = footprint(List.of(), List.of(), BASE, HEAD);

        assertThrows(IllegalArgumentException.class,
                () -> VanillaPistonMoveRule.deferral(WORLD, ledger, -1, proposal));
    }

    @Test
    void refusesAnIncompleteProposalToTheDeferral() {
        var proposal = footprint(List.of(), List.of(), BASE, null);

        assertThrows(VanillaPistonMoveRule.IncompleteProposal.class,
                () -> VanillaPistonMoveRule.deferral(WORLD, ledger, 1, proposal));
    }

    private static Footprint footprint(List<Move> moves, List<Position> destroyed, Position base, Position head) {
        return footprint(Set.of(X), moves, destroyed, base, head);
    }

    private static Footprint footprint(Set<Boundary> boundaries, List<Move> moves, List<Position> destroyed,
                                       Position base, Position head) {
        return new Footprint(base, head, moves, destroyed,
                boundaries.stream().collect(Collectors.toMap(boundary -> boundary, boundary -> Set.<Position>of())));
    }

    private Detection detect(Boundary boundary, Footprint proposal, Map<Position, String> states) {
        var rule = new VanillaPistonMoveRule(tokens()::get);
        // Exercise only this rule, with the pending proposal bound to it.
        return new BorderBandIndex(DIMENSION, -64, 320,
                new DependencyRuleRegistry(ID, Reach.BOUNDED, Set.of(rule.family()),
                        Set.of(rule.family()),
                        List.of(bands -> rule.dependencies(bands, proposal))))
                .evaluateValidated(summary(boundary, boundary.first(), states),
                        summary(boundary, boundary.second(), states));
    }

    private void offload(TransferUnit unit, SubServer target) {
        var offer = ledger.offer(unit, INSTANCE, target, 1).orElseThrow();
        var ready = new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(chunk -> chunk, chunk -> new Frontier(0, 0))));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(chunk -> chunk, chunk -> 0L)),
                new OwnershipLedger.Boundary(unit.chunks().stream()
                        .collect(Collectors.toMap(chunk -> chunk, chunk -> new Frontier(1, 1)))),
                new UUID(0, offer.id()));
        assertTrue(ledger.ready(offer, target, ready, 2));
        assertTrue(ledger.requestStop(offer, true, 3));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 4));
        ledger.destinationInstalled(offer, target, stopped, 4).orElseThrow();
    }

    private static TransferUnit unit(Chunk chunk) {
        return new TransferUnit(WORLD, Set.of(new ChunkPos(chunk.x(), chunk.z())));
    }

    private static Map<String, BlockState> tokens() {
        return Map.ofEntries(
                Map.entry("stone", Blocks.STONE.defaultBlockState()),
                Map.entry("observer-west", observer(Direction.WEST)),
                Map.entry("observer-east", observer(Direction.EAST)),
                Map.entry("observer-north", observer(Direction.NORTH)),
                Map.entry("observer-south", observer(Direction.SOUTH)),
                Map.entry("observer-down", observer(Direction.DOWN)));
    }

    private static BlockState observer(Direction facing) {
        return Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, facing);
    }

    private static Dependency move(Position source, Position destination) {
        return new Dependency(Kind.MOVEMENT, List.of(Node.block(source), Node.block(destination)));
    }

    private static Dependency watch(Position watched, Position observer) {
        return new Dependency(Kind.UPDATE, List.of(Node.block(watched), Node.block(observer)));
    }

    /** Compares status, the connected flag and the dependency set; edge order is not significant. */
    private static void assertDetection(Detection expected, Detection actual) {
        assertEquals(expected.status(), actual.status());
        assertEquals(expected.connected(), actual.connected());
        assertEquals(Set.copyOf(expected.dependencies()), Set.copyOf(actual.dependencies()));
    }
}
