package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Reservation;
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

class TopologyChangeDecisionTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final Boundary AB = new Boundary(A, B);
    private static final Boundary BC = new Boundary(B, C);
    private static final TransferUnit A_ONLY = unit(A);
    private static final TransferUnit B_ONLY = unit(B);
    private static final TransferUnit PAIR = unit(A, B);
    private static final TransferUnit TRIPLE = unit(A, B, C);
    private static final Revision INITIAL = new Revision(0, 0);
    private static final Revision OFFLOADED = new Revision(1, 1);
    private static final Map<Chunk, Revision> REAL_PAIR = Map.of(A, INITIAL, B, INITIAL);
    private static final Map<Chunk, Revision> OFFLOADED_PAIR = Map.of(A, OFFLOADED, B, OFFLOADED);
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @Test
    void joiningDifferentSubServersClassifiesTheCompleteTransitiveSet() {
        offload(A_ONLY, ALICE);
        offload(unit(B, C), BOB, 4);
        var revisions = Map.of(A, OFFLOADED, B, OFFLOADED, C, OFFLOADED);
        var graph = graph(revisions, Set.of(BC));

        var result = classify(graph, 3, true, revisions, revisions, 8);

        assertEquals(new TopologyChangeDecision.Result(CLASSIFIED, Set.of(TRIPLE), Set.of(TRIPLE)), result);
    }

    @Test
    void joiningServerAndSubServerRequiresConsolidation() {
        offload(A_ONLY, ALICE);
        var revisions = Map.of(A, OFFLOADED, B, INITIAL);
        var graph = graph(revisions, Set.of());

        var result = classify(graph, 2, true, revisions, revisions, 5);

        assertEquals(Set.of(PAIR), result.requiresConsolidation());
    }

    @Test
    void singleSubServerAtTheCapDoesNotRequireConsolidation() {
        offload(PAIR, ALICE);
        var graph = graph(OFFLOADED_PAIR, Set.of());

        var result = classify(graph, 2, true, OFFLOADED_PAIR, OFFLOADED_PAIR, 5);

        assertEquals(new TopologyChangeDecision.Result(CLASSIFIED, Set.of(PAIR), Set.of()), result);
    }

    @Test
    void singleSubServerAboveTheCapRequiresConsolidation() {
        offload(PAIR, ALICE);
        var graph = graph(OFFLOADED_PAIR, Set.of());

        var result = classify(graph, 1, true, OFFLOADED_PAIR, OFFLOADED_PAIR, 5);

        assertEquals(new TopologyChangeDecision.Result(CLASSIFIED, Set.of(PAIR), Set.of(PAIR)), result);
    }

    @Test
    void oversizedRealServerSetDoesNotRequireConsolidation() {
        var graph = graph(REAL_PAIR, Set.of());

        var result = classify(graph, 1, true, REAL_PAIR, REAL_PAIR, 5);

        assertEquals(new TopologyChangeDecision.Result(CLASSIFIED, Set.of(PAIR), Set.of()), result);
    }

    @Test
    void appliesTheCapToEachResultingComponentAfterASplit() {
        offload(PAIR, ALICE);
        var graph = graph(OFFLOADED_PAIR, Set.of(AB));

        var result = classify(graph, 1, false, OFFLOADED_PAIR, OFFLOADED_PAIR, 5);

        assertEquals(new TopologyChangeDecision.Result(CLASSIFIED, Set.of(A_ONLY, B_ONLY), Set.of()), result);
    }

    @Test
    void incompleteOtherBordersRefuseEvenWithBothSeedRevisions() {
        var graph = emptyGraph();
        graph.observe(A, INITIAL);
        graph.observe(B, INITIAL);
        // C is tracked, so B's border with it is an unproven seam rather than the edge of the tracked region.
        graph.observe(C, INITIAL);
        graph.update(AB, summary(AB, A, INITIAL, false), band(AB, B, INITIAL));

        var result = classify(graph, 2, true, REAL_PAIR, REAL_PAIR, 5);

        assertRefused(UNRESOLVED_TOPOLOGY, result);
    }

    @Test
    void refusesASampleMissingATransitiveMember() {
        var revisions = Map.of(A, INITIAL, B, INITIAL, C, INITIAL);
        var graph = graph(revisions, Set.of(BC));

        var result = classify(graph, 3, true, revisions, REAL_PAIR, 5);

        assertRefused(INCOMPLETE_SAMPLE, result);
    }

    @Test
    void refusesASampleWithAnUnrelatedMember() {
        var graph = graph(REAL_PAIR, Set.of());

        var result = classify(graph, 2, true, REAL_PAIR, Map.of(A, INITIAL, B, INITIAL, D, INITIAL), 5);

        assertRefused(INCOMPLETE_SAMPLE, result);
    }

    @Test
    void refusesAnOutdatedVersionEvenForANonSeedMember() {
        var revisions = Map.of(A, INITIAL, B, INITIAL, C, new Revision(0, 2));
        var graph = graph(revisions, Set.of(BC));

        var result = classify(graph, 3, true, revisions, Map.of(A, INITIAL, B, INITIAL, C, INITIAL), 5);

        assertRefused(STALE_SAMPLE, result);
    }

    @Test
    void refusesStaleProposedBaseRevisions() {
        var graph = graph(REAL_PAIR, Set.of());
        var proposal = Map.of(A, new Revision(0, 1), B, INITIAL);

        var result = classify(graph, 2, true, proposal, REAL_PAIR, 5);

        assertRefused(STALE_SAMPLE, result);
    }

    @Test
    void refusesARevisionFromAnOlderCommittedOwnerGeneration() {
        offload(B_ONLY, ALICE);
        var graph = graph(REAL_PAIR, Set.of());

        var result = classify(graph, 2, true, REAL_PAIR, REAL_PAIR, 5);

        assertRefused(STALE_SAMPLE, result);
    }

    @Test
    void refusesAGraphBoundToADifferentDimensionThanTheLedgerRead() {
        var graph = graph(REAL_PAIR, Set.of());
        var wrongWorld = Identifier.withDefaultNamespace("overworld");

        var result = new TopologyChangeDecision(wrongWorld, graph, ledger, 2).classify(
                AB, summary(AB, A, INITIAL, true), band(AB, B, INITIAL), REAL_PAIR, 5);

        assertRefused(STALE_SAMPLE, result);
    }

    @Test
    void refusesAnActiveReservationOnThePartBeingSplitOff() {
        var graph = graph(REAL_PAIR, Set.of(AB));
        ledger.offer(A_ONLY, INSTANCE, ALICE, 1).orElseThrow();

        var result = classify(graph, 1, false, REAL_PAIR, REAL_PAIR, 5);

        assertRefused(RESERVED, result);
    }

    @Test
    void refusesAnExpiredButUnretiredReservationWithoutRetiringIt() {
        var graph = graph(REAL_PAIR, Set.of());
        var offer = ledger.offer(B_ONLY, INSTANCE, ALICE, 1).orElseThrow();
        var before = ledger.view(PAIR, 20);

        var result = classify(graph, 2, true, REAL_PAIR, REAL_PAIR, 20);

        assertRefused(RESERVED, result);
        assertEquals(before, ledger.view(PAIR, 20));
        assertEquals(offer, ((Reservation) ledger.view(PAIR, 20).members().get(pos(B)).reservation().orElseThrow()).offer());
    }

    @Test
    void refusesACancelingReservationUntilTheSourceAcknowledges() {
        var graph = graph(REAL_PAIR, Set.of());
        var offer = ledger.offer(B_ONLY, INSTANCE, ALICE, 1).orElseThrow();
        var ready = new OwnershipLedger.Boundary(Map.of(pos(B), new Frontier(0, 0)));
        assertTrue(ledger.ready(offer, ALICE, ready, 2));
        assertTrue(ledger.requestStop(offer, true, 3));
        ledger.abort(offer).orElseThrow();

        var result = classify(graph, 2, true, REAL_PAIR, REAL_PAIR, 5);

        assertRefused(RESERVED, result);
    }

    @Test
    void classificationDoesNotPublishTopologyOrReserveOrChangeOwnership() {
        offload(A_ONLY, ALICE);
        var revisions = Map.of(A, OFFLOADED, B, INITIAL);
        var graph = graph(revisions, Set.of());
        var before = ledger.view(PAIR, 5);

        var result = classify(graph, 2, true, revisions, revisions, 5);

        assertEquals(Set.of(PAIR), result.requiresConsolidation());
        assertEquals(Set.of(A), graph.component(A).chunks());
        assertEquals(Set.of(B), graph.component(B).chunks());
        assertEquals(before, ledger.view(PAIR, 5));
    }

    private TopologyChangeDecision.Result classify(RedstoneSetGraph graph, int cap, boolean connect,
                                                    Map<Chunk, Revision> proposal, Map<Chunk, Revision> sample, long tick) {
        return new TopologyChangeDecision(WORLD, graph, ledger, cap).classify(
                AB, summary(AB, A, proposal.get(A), connect), band(AB, B, proposal.get(B)), sample, tick);
    }

    private static void assertRefused(TopologyChangeDecision.Outcome expected, TopologyChangeDecision.Result result) {
        assertEquals(new TopologyChangeDecision.Result(expected, Set.of(), Set.of()), result);
    }

    private void offload(TransferUnit unit, SubServer target) {
        offload(unit, target, 1);
    }

    private void offload(TransferUnit unit, SubServer target, long tick) {
        var offer = ledger.offer(unit, INSTANCE, target, tick).orElseThrow();
        var ready = new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(chunk -> chunk, chunk -> new Frontier(0, 0))));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(chunk -> chunk, chunk -> 0L)),
                new OwnershipLedger.Boundary(unit.chunks().stream()
                        .collect(Collectors.toMap(chunk -> chunk, chunk -> new Frontier(1, 1)))), new UUID(0, offer.id()));
        assertTrue(ledger.ready(offer, target, ready, tick + 1));
        assertTrue(ledger.requestStop(offer, true, tick + 2));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, tick + 3));
        ledger.destinationInstalled(offer, target, stopped, tick + 3).orElseThrow();
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(TopologyChangeDecisionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }

    private static RedstoneSetGraph graph(Map<Chunk, Revision> revisions, Set<Boundary> links) {
        var graph = emptyGraph();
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

    private static RedstoneSetGraph emptyGraph() {
        return new RedstoneSetGraph(new BorderBandIndex(DIMENSION, -64, 320, registry(COMPLETE, bands -> {
            var dependencies = cross(bands.boundary());
            return "test:link".equals(bands.stateAt(linkCell(bands.boundary()))) ? dependencies : List.of();
        })));
    }

    private static Summary summary(Boundary boundary, Chunk chunk, Revision revision, boolean link) {
        return link ? new Summary(DIMENSION, boundary, chunk, revision, ID, -64, 320,
                Map.of(linkCell(boundary), "test:link")) : band(boundary, chunk, revision);
    }

    private static Position linkCell(Boundary boundary) {
        return cross(boundary).getFirst().path().getLast().position();
    }
}
