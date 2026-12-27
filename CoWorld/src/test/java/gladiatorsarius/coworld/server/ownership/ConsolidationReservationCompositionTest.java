package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.HistoryBoundary;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.Observation;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.PreparedRoster;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.Receipt;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.MemberView;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationOccupancy.HELD;
import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status.RESOLVED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationReservationCompositionTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(A, B));
    private static final Boundary JOIN = new Boundary(WEST, EAST);
    private static final Position WEST_PIN = new Position(15, 64, 8);
    private static final Position EAST_PIN = new Position(16, 64, 8);
    private static final Dependency CROSSING = new Dependency(Kind.SIGNAL,
            List.of(Node.block(WEST_PIN), Node.block(EAST_PIN)));
    private static final Identity RULES = new Identity("test", "none", 1);
    private static final Revision INITIAL = new Revision(0, 0);
    private static final Map<Chunk, Revision> REVISIONS = Map.of(WEST, new Revision(1, 2), EAST, new Revision(1, 3));
    private static final long CURRENT_TICK = 10;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private static final Map<History, HistoryBoundary> ALICE_READY = Map.of(
            new History(WORLD.toString(), ALICE.sessionId()), new HistoryBoundary(1, 4, Map.of(A, 2L)));
    private static final Map<History, HistoryBoundary> BOB_READY = Map.of(
            new History(WORLD.toString(), BOB.sessionId()), new HistoryBoundary(1, 7, Map.of(B, 3L)));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final ConsolidationReservations reservations =
            new ConsolidationReservations(WORLD, disconnectedGraph(), ledger, 2);

    @Test
    void reclassifiedJoinHoldsBothMembersWithTheirExistingOwners() {
        var hold = reserveJoin();

        assertEquals(UNIT, hold.unit());
        assertEquals(Map.of(A, new MemberView(new Ownership(ALICE, 1), Optional.of(HELD)),
                B, new MemberView(new Ownership(BOB, 1), Optional.of(HELD))), ledger.view(UNIT, CURRENT_TICK).members());
    }

    @Test
    void reclassifiedHoldHasNoProposalWithOnlyOnePreparedSource() {
        var hold = reserveJoin();
        var readiness = ledger.bindConsolidationReadiness(hold).orElseThrow();
        assertTrue(readiness.recordPrepared(receipt(hold, ALICE, ALICE_READY)));

        assertTrue(ledger.proposeConsolidationStop(hold).isEmpty());
    }

    @Test
    void completePreparationProposesEvidenceForTheExactReclassifiedHold() {
        var hold = preparedJoin();

        var proposal = ledger.proposeConsolidationStop(hold).orElseThrow();

        assertSame(hold, proposal.hold());
        assertEquals(new PreparedRoster(UNIT, Map.of(), Map.of(ALICE, ALICE_READY, BOB, BOB_READY)), proposal.roster());
    }

    @Test
    void retiredReclassifiedHoldNoLongerHasAProposal() {
        var hold = preparedJoin();
        assertTrue(ledger.proposeConsolidationStop(hold).isPresent());

        assertTrue(reservations.retire(hold));

        assertTrue(ledger.proposeConsolidationStop(hold).isEmpty());
    }

    @Test
    void timedJoinExpiresAtOriginalGrantDeadlineDespiteAnotherRequest() {
        seedOwner(A, ALICE, 0, 4, 2);
        seedOwner(B, BOB, 5, 7, 3);
        var before = ledger.view(UNIT, CURRENT_TICK);
        var hold = reserveTimedJoin(CURRENT_TICK).orElseThrow();

        assertTrue(reserveTimedJoin(CURRENT_TICK + 6).isEmpty());
        assertTrue(ledger.expireConsolidation(hold, CURRENT_TICK + 9).isEmpty());
        assertEquals(Optional.of(List.of()), ledger.expireConsolidation(hold, CURRENT_TICK + 10));
        assertTrue(ledger.expireConsolidation(hold, CURRENT_TICK + 10).isEmpty());
        assertEquals(before, ledger.view(UNIT, CURRENT_TICK + 10));
    }

    @Test
    void timedJoinCannotBeRetiredByUntimedPath() {
        seedOwner(A, ALICE, 0, 4, 2);
        seedOwner(B, BOB, 5, 7, 3);
        var hold = reserveTimedJoin(CURRENT_TICK).orElseThrow();

        assertFalse(reservations.retire(hold));
        assertEquals(Map.of(A, new MemberView(new Ownership(ALICE, 1), Optional.of(HELD)),
                B, new MemberView(new Ownership(BOB, 1), Optional.of(HELD))), ledger.view(UNIT, CURRENT_TICK).members());
    }

    private Optional<ConsolidationHold> reserveTimedJoin(long tick) {
        return reservations.reserveTimed(UNIT, JOIN, band(JOIN, WEST, Map.of(WEST_PIN, "test:link")),
                band(JOIN, EAST, Map.of()), REVISIONS, tick);
    }

    private ConsolidationHold preparedJoin() {
        var hold = reserveJoin();
        var readiness = ledger.bindConsolidationReadiness(hold).orElseThrow();
        assertTrue(readiness.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(readiness.recordPrepared(receipt(hold, BOB, BOB_READY)));
        return hold;
    }

    private ConsolidationHold reserveJoin() {
        seedOwner(A, ALICE, 0, 4, 2);
        seedOwner(B, BOB, 5, 7, 3);
        return reservations.reserve(UNIT, JOIN, band(JOIN, WEST, Map.of(WEST_PIN, "test:link")),
                band(JOIN, EAST, Map.of()), REVISIONS, CURRENT_TICK).orElseThrow();
    }

    private void seedOwner(ChunkPos chunk, SubServer owner, long serverTick, long completedTick, long version) {
        var offer = ledger.offer(new TransferUnit(WORLD, Set.of(chunk)), INSTANCE, owner, serverTick).orElseThrow();
        assertTrue(ledger.ready(offer, owner, frontier(chunk, completedTick - 1, version), serverTick + 1));
        assertTrue(ledger.requestStop(offer, true, serverTick + 2));
        var installed = new FinalState(Map.of(chunk, completedTick - 1), frontier(chunk, completedTick, version),
                new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, installed, serverTick + 3));
        ledger.destinationInstalled(offer, owner, installed, serverTick + 4).orElseThrow();
    }

    private static OwnershipLedger.Boundary frontier(ChunkPos chunk, long completedTick, long version) {
        return new OwnershipLedger.Boundary(Map.of(chunk, new Frontier(completedTick, version)));
    }

    // Model two separate attestations without simulating source or destination state.
    private static Receipt receipt(ConsolidationHold hold, SubServer source, Map<History, HistoryBoundary> histories) {
        return new Receipt(new Observation(hold, source, histories), new Observation(hold, source, histories));
    }

    private static RedstoneSetGraph disconnectedGraph() {
        var rules = TestRuleSets.complete(RULES, (bands ->
                JOIN.equals(bands.boundary()) && "test:link".equals(bands.stateAt(WEST_PIN)) ? List.of(CROSSING) : List.of()));
        var graph = new RedstoneSetGraph(new BorderBandIndex(WORLD.toString(), -64, 320, rules));
        var borders = Stream.concat(Boundary.around(WEST).stream(), Boundary.around(EAST).stream()).distinct().toList();
        for (var border : borders) {
            graph.observe(border.first(), REVISIONS.getOrDefault(border.first(), INITIAL));
            graph.observe(border.second(), REVISIONS.getOrDefault(border.second(), INITIAL));
        }
        for (var border : borders) {
            assertEquals(RESOLVED, graph.update(border, band(border, border.first(), Map.of()),
                    band(border, border.second(), Map.of())).status());
        }
        return graph;
    }

    private static Summary band(Boundary boundary, Chunk chunk, Map<Position, String> states) {
        return new Summary(WORLD.toString(), boundary, chunk, REVISIONS.getOrDefault(chunk, INITIAL),
                RULES, -64, 320, states);
    }
}
