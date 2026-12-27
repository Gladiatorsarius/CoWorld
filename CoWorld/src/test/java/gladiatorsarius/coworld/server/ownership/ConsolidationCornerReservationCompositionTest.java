package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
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
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph.BorderProposal;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationOccupancy.HELD;
import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status.RESOLVED;
import static gladiatorsarius.coworld.server.redstone.TopologyChangeDecision.Outcome.CLASSIFIED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationCornerReservationCompositionTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final Chunk CENTER = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final Chunk SOUTH = new Chunk(0, 1);
    private static final Chunk DIAGONAL = new Chunk(1, 1);
    private static final Boundary X = new Boundary(CENTER, EAST);
    private static final Boundary Z = new Boundary(CENTER, SOUTH);
    private static final Boundary SOUTH_TO_DIAGONAL = new Boundary(SOUTH, DIAGONAL);
    private static final Position CORNER = new Position(15, 0, 15);
    private static final Position SOUTH_LINK = new Position(15, 0, 16);
    private static final Identity RULES = new Identity("test", "none", 1);
    private static final String LINK = "test:link";
    private static final String X_ONLY = "test:x-only";
    private static final String AIR = "minecraft:air";
    private static final Revision INITIAL = new Revision(0, 0);
    private static final Revision CENTER_REVISION = new Revision(1, 2);
    private static final Revision EAST_REVISION = new Revision(1, 3);
    private static final Revision SOUTH_REVISION = new Revision(1, 4);
    private static final Revision DIAGONAL_REVISION = new Revision(1, 5);
    private static final Map<Chunk, Revision> GRAPH_REVISIONS = Map.of(CENTER, CENTER_REVISION, EAST, EAST_REVISION,
            SOUTH, SOUTH_REVISION, DIAGONAL, DIAGONAL_REVISION);
    private static final Map<Chunk, Revision> CORNER_REVISIONS = Map.of(CENTER, CENTER_REVISION, EAST, EAST_REVISION,
            SOUTH, SOUTH_REVISION);
    private static final long TICK = 20;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));

    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @Test
    void cornerJoinHoldsOneCompleteUnitAcrossBothOwnersWithoutPublishingTopology() {
        transfer(unit(CENTER, EAST), ALICE, 1);
        transfer(unit(SOUTH), BOB, 5);
        var graph = graph(AIR, AIR);
        var reservations = new ConsolidationReservations(WORLD, graph, ledger, 4);
        var full = unit(CENTER, EAST, SOUTH);

        var hold = reservations.reserve(full, proposal(X, LINK), proposal(Z, LINK), CORNER_REVISIONS, TICK)
                .orElseThrow();

        assertEquals(full, hold.unit());
        assertEquals(Map.of(
                pos(CENTER), new MemberView(new Ownership(ALICE, 1), Optional.of(HELD)),
                pos(EAST), new MemberView(new Ownership(ALICE, 1), Optional.of(HELD)),
                pos(SOUTH), new MemberView(new Ownership(BOB, 1), Optional.of(HELD))),
                ledger.view(full, TICK).members());
        assertEquals(Set.of(CENTER), graph.component(CENTER).chunks());
    }

    @Test
    void cornerPlanPartitionsTheResultingUnitByExistingOwner() {
        transfer(unit(CENTER, EAST), ALICE, 1);
        transfer(unit(SOUTH), BOB, 5);
        var decision = new TopologyChangeDecision(WORLD, graph(AIR, AIR), ledger, 4);
        var full = unit(CENTER, EAST, SOUTH);

        var plan = ConsolidationSourcePlanner.plan(decision, proposal(X, LINK), proposal(Z, LINK),
                CORNER_REVISIONS, TICK);

        assertEquals(CLASSIFIED, plan.outcome());
        assertEquals(Set.of(full), plan.resultingUnits());
        assertEquals(Map.of(full, new ConsolidationSourcePlanner.UnitSources(
                Map.of(ALICE, Map.of(pos(CENTER), 1L, pos(EAST), 1L), BOB, Map.of(pos(SOUTH), 1L)),
                Map.of())), plan.consolidations());
    }

    @Test
    void incompleteOrStaleCornerSampleAddsNoFences() {
        transfer(unit(CENTER, EAST), ALICE, 1);
        transfer(unit(SOUTH), BOB, 5);
        var graph = graph(AIR, AIR);
        var reservations = new ConsolidationReservations(WORLD, graph, ledger, 4);
        var full = unit(CENTER, EAST, SOUTH);
        var before = ledger.view(full, TICK);
        var stale = Map.of(CENTER, CENTER_REVISION, EAST, new Revision(1, 9), SOUTH, SOUTH_REVISION);

        assertTrue(reservations.reserve(full, proposal(X, LINK), proposal(Z, LINK),
                Map.of(CENTER, CENTER_REVISION, EAST, EAST_REVISION), TICK).isEmpty());
        assertTrue(reservations.reserve(full, proposal(X, LINK), proposal(Z, LINK), stale, TICK).isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    @Test
    void cornerEditSplittingOneSetPlansBothOversizedPairs() {
        transfer(unit(CENTER, EAST, SOUTH, DIAGONAL), ALICE, 1);
        var decision = new TopologyChangeDecision(WORLD, graph(LINK, LINK), ledger, 1);
        var east = unit(CENTER, EAST);
        var south = unit(SOUTH, DIAGONAL);

        var plan = ConsolidationSourcePlanner.plan(decision, proposal(X, X_ONLY), proposal(Z, X_ONLY),
                GRAPH_REVISIONS, TICK);

        assertEquals(CLASSIFIED, plan.outcome());
        assertEquals(Set.of(east, south), plan.resultingUnits());
        assertEquals(Set.of(east, south), plan.consolidations().keySet());
    }

    @Test
    void cornerEditNeedingTwoConsolidationsHoldsNeitherPair() {
        transfer(unit(CENTER, EAST, SOUTH, DIAGONAL), ALICE, 1);
        var graph = graph(LINK, LINK);
        var reservations = new ConsolidationReservations(WORLD, graph, ledger, 1);
        var full = unit(CENTER, EAST, SOUTH, DIAGONAL);
        var before = ledger.view(full, TICK);

        var hold = reservations.reserve(unit(CENTER, EAST), proposal(X, X_ONLY), proposal(Z, X_ONLY),
                GRAPH_REVISIONS, TICK);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    @Test
    void ordinaryReservationOnACornerMemberBlocksTheHold() {
        transfer(unit(CENTER, EAST), ALICE, 1);
        transfer(unit(SOUTH), BOB, 5);
        var graph = graph(AIR, AIR);
        var reservations = new ConsolidationReservations(WORLD, graph, ledger, 4);
        var full = unit(CENTER, EAST, SOUTH);
        ledger.offer(unit(SOUTH), BOB, INSTANCE, TICK).orElseThrow();
        var before = ledger.view(full, TICK);

        var hold = reservations.reserve(full, proposal(X, LINK), proposal(Z, LINK), CORNER_REVISIONS, TICK);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    @Test
    void timedCornerAddsOnlyItsExactReservationUntilAborted() {
        var reservations = cornerJoin();
        var full = unit(CENTER, EAST, SOUTH);
        var neighboring = unit(DIAGONAL);
        ledger.offer(neighboring, INSTANCE, BOB, TICK).orElseThrow();
        var before = ledger.view(full, TICK);
        var beforeNeighbor = ledger.view(neighboring, TICK);

        var hold = reservations.reserveTimed(full, proposal(X, LINK), proposal(Z, LINK), CORNER_REVISIONS, TICK)
                .orElseThrow();

        assertEquals(full, hold.unit());
        assertEquals(Map.of(
                pos(CENTER), new MemberView(new Ownership(ALICE, 1), Optional.of(HELD)),
                pos(EAST), new MemberView(new Ownership(ALICE, 1), Optional.of(HELD)),
                pos(SOUTH), new MemberView(new Ownership(BOB, 1), Optional.of(HELD))),
                ledger.view(full, TICK).members());
        assertEquals(beforeNeighbor, ledger.view(neighboring, TICK));
        assertEquals(Optional.of(List.of()), ledger.abortConsolidation(hold));
        assertEquals(before, ledger.view(full, TICK));
        assertEquals(beforeNeighbor, ledger.view(neighboring, TICK));
    }

    @Test
    void timedCornerRejectsWrongTargetWithoutHoldingAnyMember() {
        var reservations = cornerJoin();
        var full = unit(CENTER, EAST, SOUTH);
        var before = ledger.view(full, TICK);

        var hold = reservations.reserveTimed(unit(CENTER, EAST), proposal(X, LINK), proposal(Z, LINK),
                CORNER_REVISIONS, TICK);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    @Test
    void timedCornerRejectsIncompleteSampleWithoutHoldingAnyMember() {
        var reservations = cornerJoin();
        var full = unit(CENTER, EAST, SOUTH);
        var before = ledger.view(full, TICK);

        var hold = reservations.reserveTimed(full, proposal(X, LINK), proposal(Z, LINK),
                Map.of(CENTER, CENTER_REVISION, EAST, EAST_REVISION), TICK);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    @Test
    void timedCornerRejectsStaleSampleWithoutHoldingAnyMember() {
        var reservations = cornerJoin();
        var full = unit(CENTER, EAST, SOUTH);
        var before = ledger.view(full, TICK);
        var stale = Map.of(CENTER, CENTER_REVISION, EAST, new Revision(1, 9), SOUTH, SOUTH_REVISION);

        var hold = reservations.reserveTimed(full, proposal(X, LINK), proposal(Z, LINK), stale, TICK);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    @Test
    void timedCornerRejectsAnEditNeedingTwoConsolidationsWithoutHoldingEitherPair() {
        transfer(unit(CENTER, EAST, SOUTH, DIAGONAL), ALICE, 1);
        var reservations = new ConsolidationReservations(WORLD, graph(LINK, LINK), ledger, 1);
        var full = unit(CENTER, EAST, SOUTH, DIAGONAL);
        var before = ledger.view(full, TICK);

        var hold = reservations.reserveTimed(unit(CENTER, EAST), proposal(X, X_ONLY), proposal(Z, X_ONLY),
                GRAPH_REVISIONS, TICK);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, TICK));
    }

    private ConsolidationReservations cornerJoin() {
        transfer(unit(CENTER, EAST), ALICE, 1);
        transfer(unit(SOUTH), BOB, 5);
        return new ConsolidationReservations(WORLD, graph(AIR, AIR), ledger, 4);
    }

    private void transfer(TransferUnit unit, SubServer target, long tick) {
        var offer = ledger.offer(unit, INSTANCE, target, tick).orElseThrow();
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(pos -> pos, pos -> 0L)),
                new OwnershipLedger.Boundary(frontiers(unit, 1)), new UUID(0, offer.id()));
        assertTrue(ledger.ready(offer, target, new OwnershipLedger.Boundary(frontiers(unit, 0)), tick + 1));
        assertTrue(ledger.requestStop(offer, true, tick + 2));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, tick + 3));
        ledger.destinationInstalled(offer, target, stopped, tick + 3).orElseThrow();
    }

    private static Map<ChunkPos, Frontier> frontiers(TransferUnit unit, long completed) {
        return unit.chunks().stream().collect(Collectors.toMap(pos -> pos, pos -> new Frontier(completed, completed)));
    }

    private static RedstoneSetGraph graph(String corner, String southLink) {
        var graph = new RedstoneSetGraph(new BorderBandIndex(WORLD.toString(), -4, 4, registry()));
        var borders = List.of(CENTER, EAST, SOUTH, DIAGONAL).stream()
                .flatMap(chunk -> Boundary.around(chunk).stream()).distinct().toList();
        for (var border : borders) {
            graph.observe(border.first(), GRAPH_REVISIONS.getOrDefault(border.first(), INITIAL));
            graph.observe(border.second(), GRAPH_REVISIONS.getOrDefault(border.second(), INITIAL));
        }
        for (var border : borders) {
            assertEquals(RESOLVED, graph.update(border, band(border, border.first(), states(border, corner, southLink)),
                    band(border, border.second(), Map.of())).status());
        }
        return graph;
    }

    private static DependencyRuleRegistry registry() {
        return TestRuleSets.complete(RULES, (bands -> {
            var boundary = bands.boundary();
            Position source;
            if (boundary.equals(X) || boundary.equals(Z)) {
                source = CORNER;
            } else if (boundary.equals(SOUTH_TO_DIAGONAL)) {
                source = SOUTH_LINK;
            } else {
                return List.of();
            }
            var state = bands.stateAt(source);
            boolean connected = LINK.equals(state) || (boundary.equals(X) && X_ONLY.equals(state));
            if (!connected) {
                return List.of();
            }
            boolean xAxis = boundary.first().x() != boundary.second().x();
            int dx = xAxis ? 1 : 0;
            int dz = xAxis ? 0 : 1;
            var next = new Position(source.x() + dx, source.y(), source.z() + dz);
            if (source.equals(CORNER)) {
                var across = new Position(next.x() + dx, next.y(), next.z() + dz);
                return List.of(new Dependency(Kind.UPDATE,
                        List.of(Node.block(source), Node.block(next), Node.block(across))));
            }
            return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(source), Node.block(next))));
        }));
    }

    private static Map<Position, String> states(Boundary boundary, String corner, String southLink) {
        if (boundary.equals(X) || boundary.equals(Z)) {
            return cell(CORNER, corner);
        }
        if (boundary.equals(SOUTH_TO_DIAGONAL)) {
            return cell(SOUTH_LINK, southLink);
        }
        return Map.of();
    }

    private static Map<Position, String> cell(Position position, String state) {
        return AIR.equals(state) ? Map.of() : Map.of(position, state);
    }

    private static Summary band(Boundary boundary, Chunk chunk, Map<Position, String> states) {
        return new Summary(WORLD.toString(), boundary, chunk, GRAPH_REVISIONS.getOrDefault(chunk, INITIAL),
                RULES, -4, 4, states);
    }

    private static BorderProposal proposal(Boundary boundary, String cornerState) {
        return new BorderProposal(boundary, band(boundary, boundary.first(), cell(CORNER, cornerState)),
                band(boundary, boundary.second(), Map.of()));
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationCornerReservationCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
