package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Footprint;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Move;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveRule.DeferralOutcome;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static org.junit.jupiter.api.Assertions.*;

/** The ownership verdict a resolved piston proposal records for the boundaries its cells touch. */
class PistonMoveDeferralTest {
    private static final Chunk A = new Chunk(-2, -2);
    private static final Chunk B = new Chunk(-1, -2);
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, new Chunk(-2, -1));
    // A's east seam column is local x 15 (world -17), B's west seam column is local x 0 (world -16).
    private static final Position BASE = new Position(-19, 3, -24);
    private static final Position HEAD = new Position(-18, 3, -24);
    private static final Position SEAM = new Position(-17, 3, -24);
    private static final Position ACROSS = new Position(-16, 3, -24);
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final String DIMENSION = WORLD.toString();
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @AfterEach
    void forgetTheBook() {
        PistonMoveDeferral.clear();
    }

    @Test
    void recordsTheVerdictOnEveryBoundaryTheProposalNames() {
        PistonMoveDeferral.install(ledger);
        var proposal = footprint(Set.of(X), List.of(new Move(SEAM, ACROSS)));

        var outcome = PistonMoveDeferral.classify(DIMENSION, proposal, 5);

        assertEquals(DeferralOutcome.PROCEED, outcome);
        assertEquals(DeferralOutcome.PROCEED, PistonMoveDeferral.verdict(DIMENSION, X, 5));
        // A boundary this proposal does not name gets no verdict from it.
        assertNull(PistonMoveDeferral.verdict(DIMENSION, Z, 5));
    }

    @Test
    void aMoveThatJoinsASubServerDefersTheOperation() {
        PistonMoveDeferral.install(ledger);
        offload(unit(A), ALICE);
        var proposal = footprint(Set.of(X), List.of(new Move(SEAM, ACROSS)));

        assertEquals(DeferralOutcome.DEFER, PistonMoveDeferral.classify(DIMENSION, proposal, 5));
        assertEquals(DeferralOutcome.DEFER, PistonMoveDeferral.verdict(DIMENSION, X, 5));
    }

    @Test
    void anActiveReservationOnATouchedChunkIsUnresolved() {
        PistonMoveDeferral.install(ledger);
        ledger.offer(unit(A), INSTANCE, ALICE, 1).orElseThrow();
        var proposal = footprint(Set.of(X), List.of(new Move(SEAM, ACROSS)));

        assertEquals(DeferralOutcome.UNRESOLVED, PistonMoveDeferral.classify(DIMENSION, proposal, 2));
        assertEquals(DeferralOutcome.UNRESOLVED, PistonMoveDeferral.verdict(DIMENSION, X, 2));
    }

    @Test
    void aProposalThisRuleCannotReadIsUnresolved() {
        PistonMoveDeferral.install(ledger);
        var incomplete = new Footprint(BASE, null, List.of(), List.of(), Map.of(X, Set.of()));

        assertEquals(DeferralOutcome.UNRESOLVED, PistonMoveDeferral.classify(DIMENSION, incomplete, 5));
    }

    @Test
    void withoutABookNothingIsClassifiedOrRecorded() {
        var proposal = footprint(Set.of(X), List.of(new Move(SEAM, ACROSS)));

        assertEquals(DeferralOutcome.UNRESOLVED, PistonMoveDeferral.classify(DIMENSION, proposal, 5));
        assertNull(PistonMoveDeferral.verdict(DIMENSION, X, 5));
    }

    @Test
    void aVerdictStopsBeingReadableWithTheProposalLayerItDescribes() {
        PistonMoveDeferral.install(ledger);
        var proposal = footprint(Set.of(X), List.of(new Move(SEAM, ACROSS)));
        PistonMoveDeferral.classify(DIMENSION, proposal, 100);

        assertNotNull(PistonMoveDeferral.verdict(DIMENSION, X, 100 + PistonMoveDeferral.VERDICT_TICKS - 1));
        assertNull(PistonMoveDeferral.verdict(DIMENSION, X, 100 + PistonMoveDeferral.VERDICT_TICKS));
    }

    private static Footprint footprint(Set<Boundary> boundaries, List<Move> moves) {
        return new Footprint(BASE, HEAD, moves, List.of(),
                boundaries.stream().collect(Collectors.toMap(boundary -> boundary, boundary -> Set.<Position>of())));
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
}
