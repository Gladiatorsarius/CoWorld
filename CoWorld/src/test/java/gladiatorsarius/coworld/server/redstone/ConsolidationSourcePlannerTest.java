package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage.COMPLETE;
import static gladiatorsarius.coworld.server.redstone.TopologyChangeDecision.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;

class ConsolidationSourcePlannerTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final Boundary AB = new Boundary(A, B);
    private static final Boundary BC = new Boundary(B, C);
    private static final Boundary CD = new Boundary(C, D);
    private static final Revision INITIAL = new Revision(0, 0);
    private static final Revision FIRST_OWNER = new Revision(1, 1);
    private static final Revision SECOND_OWNER = new Revision(2, 2);
    private static final Revision THIRD_OWNER = new Revision(3, 3);
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @Test
    void joinKeepsTransitiveMembersWithExactSessionsGenerationsAndLocalRole() {
        transfer(unit(A, C, D), INSTANCE, ALICE, 1, 0);
        transfer(unit(B), INSTANCE, BOB, 4, 0);
        transfer(unit(C, D), ALICE, INSTANCE, 7, 1);
        transfer(unit(C), INSTANCE, ALICE, 10, 2);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, THIRD_OWNER, D, SECOND_OWNER);
        var graph = graph(revisions, Set.of(BC, CD));
        var full = unit(A, B, C, D);
        var before = ledger.view(full, 14);

        var plan = plan(graph, 4, revisions, true, 14);

        assertEquals(CLASSIFIED, plan.outcome());
        assertEquals(Set.of(full), plan.resultingUnits());
        assertEquals(Map.of(full, new ConsolidationSourcePlanner.UnitSources(
                Map.of(ALICE, Map.of(pos(A), 1L, pos(C), 3L), BOB, Map.of(pos(B), 1L)),
                Map.of(pos(D), 2L))), plan.consolidations());
        assertEquals(Set.of(A), graph.component(A).chunks());
        assertEquals(before, ledger.view(full, 14));
    }

    @Test
    void oversizedUnitWithOneOffloadedOwnerKeepsAllSourceMembers() {
        var pair = unit(A, B);
        transfer(pair, INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER);
        var graph = graph(revisions, Set.of());

        var plan = plan(graph, 1, revisions, true, 5);

        assertEquals(Set.of(pair), plan.resultingUnits());
        assertEquals(Map.of(pair, new ConsolidationSourcePlanner.UnitSources(
                Map.of(ALICE, Map.of(pos(A), 1L, pos(B), 1L)), Map.of())), plan.consolidations());
    }

    @Test
    void splitKeepsBothResultingUnitsButOnlyPartitionsTheOversizedOne() {
        transfer(unit(A, B, C), INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, FIRST_OWNER);
        var graph = graph(revisions, Set.of(AB, BC));
        var pair = unit(B, C);

        var plan = plan(graph, 1, revisions, false, 5);

        assertEquals(Set.of(unit(A), pair), plan.resultingUnits());
        assertEquals(Map.of(pair, new ConsolidationSourcePlanner.UnitSources(
                Map.of(ALICE, Map.of(pos(B), 1L, pos(C), 1L)), Map.of())), plan.consolidations());
    }

    @Test
    void rejectsOldCommittedGenerationWithoutReturningAnyMembers() {
        transfer(unit(B), INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, INITIAL, B, INITIAL);
        var graph = graph(revisions, Set.of());

        var plan = plan(graph, 2, revisions, true, 5);

        assertEquals(new ConsolidationSourcePlanner.Plan(STALE_SAMPLE, Set.of(), Map.of()), plan);
    }

    @Test
    void refusesWhenAnExpiredOfferStillReservesEvenTheNonConsolidatingUnit() {
        transfer(unit(A, B, C), INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, FIRST_OWNER);
        var graph = graph(revisions, Set.of(AB, BC));
        ledger.offer(unit(A), ALICE, INSTANCE, 5).orElseThrow();
        var before = ledger.view(unit(A, B, C), 15);

        var plan = plan(graph, 1, revisions, false, 15);

        assertEquals(new ConsolidationSourcePlanner.Plan(RESERVED, Set.of(), Map.of()), plan);
        assertEquals(before, ledger.view(unit(A, B, C), 15));
    }

    private ConsolidationSourcePlanner.Plan plan(RedstoneSetGraph graph, int cap, Map<Chunk, Revision> revisions,
                                                  boolean link, long tick) {
        return ConsolidationSourcePlanner.plan(new TopologyChangeDecision(WORLD, graph, ledger, cap),
                AB, summary(AB, AB.first(), revisions.get(AB.first()), link),
                band(AB, AB.second(), revisions.get(AB.second())), revisions, tick);
    }

    private void transfer(TransferUnit unit, Owner from, Owner to, long tick, long previous) {
        var offer = ledger.offer(unit, from, to, tick).orElseThrow();
        assertTrue(ledger.ready(offer, to, frontier(unit, previous), tick + 1));
        assertTrue(ledger.requestStop(offer, true, tick + 2));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(pos -> pos, pos -> previous)),
                frontier(unit, previous + 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, from, stopped, tick + 3));
        ledger.destinationInstalled(offer, to, stopped, tick + 3).orElseThrow();
    }

    private static OwnershipLedger.Boundary frontier(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(pos -> pos, pos -> new Frontier(completed, completed))));
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationSourcePlannerTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }

    private static RedstoneSetGraph graph(Map<Chunk, Revision> revisions, Set<Boundary> links) {
        var graph = new RedstoneSetGraph(new BorderBandIndex(DIMENSION, -64, 320, registry(COMPLETE, bands ->
                "test:link".equals(bands.stateAt(linkCell(bands.boundary()))) ? cross(bands.boundary()) : List.of())));
        var borders = revisions.keySet().stream().flatMap(chunk -> Boundary.around(chunk).stream()).distinct().toList();
        for (var border : borders) {
            graph.observe(border.first(), revisions.getOrDefault(border.first(), INITIAL));
            graph.observe(border.second(), revisions.getOrDefault(border.second(), INITIAL));
        }
        for (var border : borders) {
            var first = border.first();
            var second = border.second();
            assertEquals(Status.RESOLVED, graph.update(border,
                    summary(border, first, revisions.getOrDefault(first, INITIAL), links.contains(border)),
                    band(border, second, revisions.getOrDefault(second, INITIAL))).status());
        }
        return graph;
    }

    private static Summary summary(Boundary boundary, Chunk chunk, Revision revision, boolean link) {
        return link ? new Summary(DIMENSION, boundary, chunk, revision, ID, -64, 320,
                Map.of(linkCell(boundary), "test:link")) : band(boundary, chunk, revision);
    }

    private static Position linkCell(Boundary boundary) {
        return cross(boundary).getFirst().path().getLast().position();
    }
}
