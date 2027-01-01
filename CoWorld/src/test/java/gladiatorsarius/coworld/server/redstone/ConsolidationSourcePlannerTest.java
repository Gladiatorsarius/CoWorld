package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationReservations;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationOccupancy;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.MemberView;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ReservationStatus;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.UnitView;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage.COMPLETE;
import static gladiatorsarius.coworld.server.redstone.RedstoneSetGraph.*;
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
    void theCornerEntryPointRefusesAProposalTheGraphHasNotStaged() {
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, FIRST_OWNER);
        var graph = graph(revisions, Set.of(AB, BC));
        var decision = new TopologyChangeDecision(WORLD, graph, ledger, 4);
        var first = new BorderProposal(AB, summary(AB, AB.first(), revisions.get(AB.first()), true),
                band(AB, AB.second(), revisions.get(AB.second())));
        var second = new BorderProposal(BC, summary(BC, BC.first(), revisions.get(BC.first()), true),
                band(BC, BC.second(), revisions.get(BC.second())));

        var plan = ConsolidationSourcePlanner.plan(decision, first, second, revisions, 5);

        assertEquals(STALE_SAMPLE, plan.outcome());
        assertTrue(plan.consolidations().isEmpty());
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

    @Test
    void reservesTransitiveMixedSourceUnitWithoutChangingOwnershipOrPublishingTopology() {
        transfer(unit(A, C, D), INSTANCE, ALICE, 1, 0);
        transfer(unit(B), INSTANCE, BOB, 4, 0);
        transfer(unit(C, D), ALICE, INSTANCE, 7, 1);
        transfer(unit(C), INSTANCE, ALICE, 10, 2);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, THIRD_OWNER, D, SECOND_OWNER);
        var graph = graph(revisions, Set.of(BC, CD));
        var full = unit(A, B, C, D);
        var before = ledger.view(full, 14);

        reserve(reservations(graph, 4), full, revisions, true, 14).orElseThrow();

        var after = ledger.view(full, 14);
        assertEquals(held(before, A), after.members().get(pos(A)));
        assertEquals(held(before, B), after.members().get(pos(B)));
        assertEquals(held(before, C), after.members().get(pos(C)));
        assertEquals(held(before, D), after.members().get(pos(D)));
        assertEquals(Set.of(A), graph.component(A).chunks());
        assertEquals(Set.of(B, C, D), graph.component(D).chunks());
    }

    @Test
    void oversizedUnitWithOneOffloadedOwnerCanBeHeld() {
        var pair = unit(A, B);
        transfer(pair, INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER);
        var reservations = reservations(graph(revisions, Set.of()), 1);

        assertTrue(reserve(reservations, pair, revisions, true, 5).isPresent());
    }

    @Test
    void oneOffloadedOwnerAtTheCapDoesNotRequireAReservation() {
        var pair = unit(A, B);
        transfer(pair, INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER);
        var reservations = reservations(graph(revisions, Set.of()), 2);

        assertTrue(reserve(reservations, pair, revisions, true, 5).isEmpty());
    }

    @Test
    void allLocalOversizedUnitDoesNotRequireAReservation() {
        var revisions = Map.of(A, INITIAL, B, INITIAL);
        var reservations = reservations(graph(revisions, Set.of()), 1);

        assertTrue(reserve(reservations, unit(A, B), revisions, true, 1).isEmpty());
    }

    @Test
    void refusesToHoldOneOfTwoRequiredUnitsForTheSameOperation() {
        transfer(unit(A, B, C, D), INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, FIRST_OWNER, D, FIRST_OWNER);
        var reservations = reservations(graph(revisions, Set.of(AB, BC, CD)), 1);
        var before = ledger.view(unit(A, B, C, D), 5);

        var hold = reservations.reserve(unit(A, B), BC, band(BC, B, FIRST_OWNER), band(BC, C, FIRST_OWNER), revisions, 5);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(unit(A, B, C, D), 5));
    }

    @Test
    void refusesAnyTargetOtherThanTheExactDimensionAndRoster() {
        var revisions = mixedPair();
        var reservations = reservations(graph(revisions, Set.of()), 2);
        var before = ledger.view(unit(A, B, C), 5);
        var wrongDimension = new TransferUnit(Identifier.withDefaultNamespace("the_nether"), unit(A, B).chunks());

        assertTrue(reserve(reservations, unit(A), revisions, true, 5).isEmpty());
        assertTrue(reserve(reservations, unit(A, B, C), revisions, true, 5).isEmpty());
        assertTrue(reserve(reservations, wrongDimension, revisions, true, 5).isEmpty());
        assertEquals(before, ledger.view(unit(A, B, C), 5));
    }

    @Test
    void refusedSampleDoesNotAddFences() {
        var revisions = mixedPair();
        var graph = graph(revisions, Set.of());
        var reservations = reservations(graph, 2);
        var pair = unit(A, B);
        var before = ledger.view(pair, 5);

        assertTrue(reserve(reservations, pair, Map.of(A, INITIAL), true, 5).isEmpty());
        assertTrue(reserve(reservations, pair, Map.of(A, INITIAL, B, FIRST_OWNER, C, INITIAL), true, 5).isEmpty());
        assertTrue(reserve(reservations, pair, Map.of(A, INITIAL, B, INITIAL), true, 5).isEmpty());
        graph.observe(C, new Revision(0, 1));
        assertTrue(reserve(reservations, pair, revisions, true, 5).isEmpty());
        assertEquals(before, ledger.view(pair, 5));
    }

    @Test
    void reservesOnlyTheRequiredUnitAfterAResolvedSplit() {
        transfer(unit(A, B, C), INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, FIRST_OWNER);
        var reservations = reservations(graph(revisions, Set.of(AB, BC)), 1);
        var full = unit(A, B, C);
        var before = ledger.view(full, 5);

        reserve(reservations, unit(B, C), revisions, false, 5).orElseThrow();

        var after = ledger.view(full, 5);
        assertEquals(before.members().get(pos(A)), after.members().get(pos(A)));
        assertEquals(held(before, B), after.members().get(pos(B)));
        assertEquals(held(before, C), after.members().get(pos(C)));
    }

    @ParameterizedTest
    @EnumSource(ReservationStatus.class)
    void ordinaryReservationOnNonconsolidatingSiblingStillBlocks(ReservationStatus status) {
        transfer(unit(A, B, C), INSTANCE, ALICE, 1, 0);
        var revisions = Map.of(A, FIRST_OWNER, B, FIRST_OWNER, C, FIRST_OWNER);
        var reservations = reservations(graph(revisions, Set.of(AB, BC)), 1);
        var offer = ledger.offer(unit(A), ALICE, INSTANCE, 5).orElseThrow();
        var tick = ordinaryStatus(offer, status);
        var full = unit(A, B, C);
        var before = ledger.view(full, tick);

        var hold = reserve(reservations, unit(B, C), revisions, false, tick);

        assertTrue(hold.isEmpty());
        assertEquals(before, ledger.view(full, tick));
    }

    @Test
    void holdBlocksOrdinaryOffersOnLocalMembersButNotUnrelatedChunks() {
        var revisions = mixedPair();
        var reservations = reservations(graph(revisions, Set.of()), 2);
        reserve(reservations, unit(A, B), revisions, true, 5).orElseThrow();
        var otherDimension = new TransferUnit(Identifier.withDefaultNamespace("the_nether"), unit(A).chunks());

        assertTrue(ledger.offer(unit(A), INSTANCE, BOB, 5).isEmpty());
        assertTrue(ledger.offer(unit(C), INSTANCE, BOB, 5).isPresent());
        assertTrue(ledger.offer(otherDimension, INSTANCE, BOB, 5).isPresent());
    }

    @Test
    void ordinaryRetirementCannotRemoveConsolidationOccupancy() {
        var revisions = mixedPair();
        var reservations = reservations(graph(revisions, Set.of()), 2);
        var expired = ledger.offer(unit(A), INSTANCE, BOB, 5).orElseThrow();
        assertEquals(expired, ledger.expire(15).getFirst().offer());
        var pair = unit(A, B);
        reserve(reservations, pair, revisions, true, 15).orElseThrow();
        var before = ledger.view(pair, 25);

        assertTrue(ledger.expire(25).isEmpty());
        assertTrue(ledger.abort(expired).isEmpty());
        assertFalse(ledger.abortApplied(expired, INSTANCE));
        assertEquals(before, ledger.view(pair, 25));
    }

    @Test
    void explicitRetirementReleasesEveryMemberButCannotRetireReplacement() {
        var revisions = mixedPair();
        var reservations = reservations(graph(revisions, Set.of()), 2);
        var pair = unit(A, B);
        var unreserved = ledger.view(pair, 5);
        var first = reserve(reservations, pair, revisions, true, 5).orElseThrow();

        assertTrue(reservations.retire(first));
        assertEquals(unreserved, ledger.view(pair, 5));
        var replacement = reserve(reservations, pair, revisions, true, 5).orElseThrow();
        assertFalse(reservations.retire(first));
        assertEquals(held(unreserved, A), ledger.view(pair, 5).members().get(pos(A)));
        assertEquals(held(unreserved, B), ledger.view(pair, 5).members().get(pos(B)));
        assertTrue(reservations.retire(replacement));
    }

    @Test
    void sameRosterHoldFromAnotherLedgerCannotRetireThisHold() {
        var revisions = mixedPair();
        var otherLedger = new OwnershipLedger(10);
        transfer(otherLedger, unit(B), INSTANCE, ALICE, 1, 0);
        var pair = unit(A, B);
        var first = reservations(graph(revisions, Set.of()), 2);
        var second = new ConsolidationReservations(WORLD, graph(revisions, Set.of()), otherLedger, 2);
        var foreign = reserve(second, pair, revisions, true, 5).orElseThrow();
        var local = reserve(first, pair, revisions, true, 5).orElseThrow();
        var before = ledger.view(pair, 5);
        var nether = new ConsolidationReservations(Identifier.withDefaultNamespace("the_nether"),
                graph(revisions, Set.of()), ledger, 2);

        assertFalse(nether.retire(local));
        assertFalse(first.retire(foreign));
        assertEquals(before, ledger.view(pair, 5));
        assertTrue(first.retire(local));
    }

    private Map<Chunk, Revision> mixedPair() {
        transfer(unit(B), INSTANCE, ALICE, 1, 0);
        return Map.of(A, INITIAL, B, FIRST_OWNER);
    }

    private long ordinaryStatus(Offer offer, ReservationStatus status) {
        return switch (status) {
            case ACTIVE -> 5;
            case EXPIRED_PENDING_RETIREMENT -> 15;
            case CANCELING -> {
                assertTrue(ledger.ready(offer, INSTANCE, frontier(offer.unit(), 1), 6));
                assertTrue(ledger.requestStop(offer, true, 7));
                assertTrue(ledger.abort(offer).orElseThrow().cancelStop());
                yield 7;
            }
        };
    }

    private static MemberView held(UnitView before, Chunk member) {
        return new MemberView(before.members().get(pos(member)).ownership(), Optional.of(ConsolidationOccupancy.HELD));
    }

    private ConsolidationReservations reservations(RedstoneSetGraph graph, int cap) {
        return new ConsolidationReservations(WORLD, graph, ledger, cap);
    }

    private static Optional<ConsolidationHold> reserve(ConsolidationReservations reservations, TransferUnit target,
                                                     Map<Chunk, Revision> revisions, boolean link, long tick) {
        return reservations.reserve(target, AB, summary(AB, A, revisions.getOrDefault(A, INITIAL), link),
                band(AB, B, revisions.getOrDefault(B, INITIAL)), revisions, tick);
    }

    private ConsolidationSourcePlanner.Plan plan(RedstoneSetGraph graph, int cap, Map<Chunk, Revision> revisions,
                                                  boolean link, long tick) {
        return ConsolidationSourcePlanner.plan(new TopologyChangeDecision(WORLD, graph, ledger, cap),
                AB, summary(AB, AB.first(), revisions.get(AB.first()), link),
                band(AB, AB.second(), revisions.get(AB.second())), revisions, tick);
    }

    private void transfer(TransferUnit unit, Owner from, Owner to, long tick, long previous) {
        transfer(ledger, unit, from, to, tick, previous);
    }

    private static void transfer(OwnershipLedger ledger, TransferUnit unit, Owner from, Owner to, long tick, long previous) {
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
