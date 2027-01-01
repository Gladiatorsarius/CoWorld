package gladiatorsarius.coworld.server.arbitration;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Proposal;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.MemberSample;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.ConsolidationReservations;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class LedgerBackedArbitrationTest {
    private static final Identifier DIMENSION = Identifier.withDefaultNamespace("overworld");
    private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final TransferUnit UNIT = new TransferUnit(DIMENSION, Set.of(A, B));
    private static final TransferUnit WEST_ONLY = new TransferUnit(DIMENSION, Set.of(A));
    private static final Boundary LINK = new Boundary(WEST, EAST);
    private static final Identity RULES = new Identity("test", "none", 1);
    private static final Revision FIRST = new Revision(0, 0);
    private static final Revision NEXT = new Revision(0, 1);
    private static final Revision TRANSFERRED = new Revision(1, 0);
    private static final BorderBandIndex.Position LEFT_PIN = new BorderBandIndex.Position(15, 64, 8);
    private static final BorderBandIndex.Position RIGHT_PIN = new BorderBandIndex.Position(16, 64, 8);
    private static final Dependency CROSSING = new Dependency(Kind.SIGNAL, List.of(Node.block(LEFT_PIN), Node.block(RIGHT_PIN)));
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private static final Claimant NEAR = claimant(ALICE, 8, true);
    private static final Claimant FAR = claimant(BOB, 42, true);
    private static final Map<ChunkPos, MemberSample> FREE = Map.of(A, new MemberSample(FIRST, false), B, new MemberSample(FIRST, false));
    private static final OwnershipLedger.Boundary READY = new OwnershipLedger.Boundary(Map.of(A, new Frontier(0, 0), B, new Frontier(0, 0)));
    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final RedstoneSetGraph graph = graph(DIMENSION);
    private final LedgerBackedArbitration adapter = new LedgerBackedArbitration(DIMENSION, graph, ledger, new ClaimArbiter(4, 12));

    @Test
    void firstRoundRanksEligibleClaimantsForTheSameWholeComponent() {
        assertEquals(List.of(
            new Proposal(UNIT, ClaimArbiter.Owner.REAL_SERVER, ALICE.sessionId()),
            new Proposal(UNIT, ClaimArbiter.Owner.REAL_SERVER, BOB.sessionId())), adapter.rank(B, sample(100)));
    }

    @Test
    void laterRoundCannotDisplaceExistingReservation() {
        reserve(BOB);

        assertTrue(adapter.rank(A, sample(101)).isEmpty());
    }

    @Test
    void exactOwnRecheckKeepsChosenDestinationEvenWhenAnotherClaimantIsCloser() {
        var offer = reserve(BOB);
        assertTrue(ledger.ready(offer, BOB, READY, 101));
        var before = ledger.view(UNIT, 101);

        assertTrue(adapter.recheck(A, sample(101), offer));
        assertEquals(before, ledger.view(UNIT, 101));
        assertTrue(adapter.rank(A, sample(101)).isEmpty());
    }

    @Test
    void recheckSurvivesAMemberCapturedAgainAfterTheRound() {
        var offer = reserve(BOB);
        assertTrue(ledger.ready(offer, BOB, READY, 101));
        refreshWest(NEXT, true);

        assertTrue(adapter.recheck(A, sample(101), offer));
    }

    @Test
    void recheckRefusesAMemberWhoseBandWentBackwards() {
        var offer = reserve(BOB);
        assertTrue(ledger.ready(offer, BOB, READY, 101));

        assertFalse(adapter.recheck(A, new Sample(101, UNIT,
            Map.of(A, new MemberSample(NEXT, false), B, new MemberSample(FIRST, false)), Map.of(), List.of(FAR, NEAR),
            readySessions()), offer));
    }

    @Test
    void forgedDestinationCannotUseTheSameAttemptId() {
        var offer = reserve(BOB);
        var forged = new Offer(offer.id(), UNIT, INSTANCE, ALICE, offer.sourceGenerations(), offer.offeredAt());

        assertFalse(adapter.recheck(A, sample(101), forged));
    }

    @Test
    void retiredAttemptCannotUseReplacementReservationForTheSameDestination() {
        var stale = reserve(BOB);
        ledger.abort(stale).orElseThrow();
        ledger.offer(UNIT, INSTANCE, BOB, 101).orElseThrow();

        assertFalse(adapter.recheck(A, sample(102), stale));
    }

    @Test
    void elapsedReservationStillBlocksRankingAndCannotBeMasked() {
        var offer = reserve(BOB);

        assertFalse(adapter.recheck(A, sample(110), offer));
        assertTrue(adapter.rank(A, sample(110)).isEmpty());
    }

    @Test
    void cancelingReservationStillBlocksRankingAndCannotBeMasked() {
        var offer = reserve(BOB);
        assertTrue(ledger.ready(offer, BOB, READY, 101));
        assertTrue(ledger.requestStop(offer, true, 101));
        assertTrue(ledger.abort(offer).orElseThrow().cancelStop());

        assertFalse(adapter.recheck(A, sample(102), offer));
        assertTrue(adapter.rank(A, sample(102)).isEmpty());
    }

    @Test
    void consolidationFenceBlocksRankingAndCannotBeMaskedByARetiredOffer() {
        commitWestToAlice();
        refreshWest(TRANSFERRED, false);
        var east = new TransferUnit(DIMENSION, Set.of(B));
        var current = new Sample(104, east, Map.of(B, new MemberSample(FIRST, false)), Map.of(), List.of(FAR), readySessions());
        var old = ledger.offer(east, INSTANCE, BOB, 103).orElseThrow();
        ledger.abort(old).orElseThrow();
        assertFalse(adapter.rank(B, current).isEmpty());
        var reservations = new ConsolidationReservations(DIMENSION, graph, ledger, 4);
        var first = new Summary(DIMENSION.toString(), LINK, WEST, TRANSFERRED, RULES, -64, 320,
                Map.of(LEFT_PIN, "test:link"));
        var second = new Summary(DIMENSION.toString(), LINK, EAST, FIRST, RULES, -64, 320, Map.of());
        var hold = reservations.reserve(UNIT, LINK, first, second, Map.of(WEST, TRANSFERRED, EAST, FIRST), 104).orElseThrow();

        assertTrue(adapter.rank(B, current).isEmpty());
        assertFalse(adapter.recheck(B, current, old));
        assertTrue(reservations.retire(hold));
        assertFalse(adapter.rank(B, current).isEmpty());
    }

    @Test
    void chosenDestinationMustStillBeRunning() {
        var offer = reserve(BOB);
        var fresh = new Sample(101, UNIT, FREE, Map.of(), List.of(NEAR, claimant(BOB, 42, false)), readySessions());

        assertFalse(adapter.recheck(A, fresh, offer));
    }

    @Test
    void chosenDestinationMustStillHaveReadinessForTheExactUnit() {
        var offer = reserve(BOB);
        var fresh = new Sample(101, UNIT, FREE, Map.of(), List.of(NEAR, FAR), Set.of(ALICE.sessionId()));

        assertFalse(adapter.recheck(A, fresh, offer));
    }

    @Test
    void occupancyOfAnotherMemberStillBlocksARealServerClaim() {
        var offer = reserve(BOB);
        var fresh = new Sample(101, UNIT, Map.of(A, new MemberSample(FIRST, false), B, new MemberSample(FIRST, true)),
            Map.of(), List.of(NEAR, FAR), readySessions());

        assertFalse(adapter.recheck(A, fresh, offer));
    }

    @Test
    void unresolvedTopologyRefusesEvenAFullSample() {
        graph.observe(WEST, NEXT);

        assertTrue(adapter.rank(A, sample(100)).isEmpty());
    }

    @Test
    void resolvedSplitRefusesRecheckWithEitherOldOrNewMembership() {
        var offer = reserve(BOB);
        refreshWest(NEXT, false);
        var singleton = new Sample(101, WEST_ONLY, Map.of(A, new MemberSample(NEXT, false)), Map.of(), List.of(FAR), readySessions());

        assertEquals(Status.RESOLVED, graph.component(WEST).status());
        assertEquals(Set.of(WEST), graph.component(WEST).chunks());
        assertFalse(adapter.recheck(A, sample(101), offer));
        assertFalse(adapter.recheck(A, singleton, offer));
    }

    @Test
    void missingOccupancyCannotDefaultToFree() {
        var partial = new Sample(100, UNIT, Map.of(A, new MemberSample(FIRST, false)), Map.of(), List.of(NEAR), readySessions());

        assertTrue(adapter.rank(A, partial).isEmpty());
    }

    @Test
    void differentDimensionCannotReuseTheComponentsSample() {
        var wrong = new TransferUnit(NETHER, Set.of(A, B));
        var other = new Sample(100, wrong, FREE, Map.of(), List.of(NEAR), readySessions());

        assertTrue(adapter.rank(A, other).isEmpty());
    }

    @Test
    void mixedCommittedOwnersCannotBeRankedAsFreeWithAlignedGenerations() {
        commitWestToAlice();
        refreshWest(TRANSFERRED, true);
        var mixed = new Sample(103, UNIT, Map.of(A, new MemberSample(TRANSFERRED, true), B, new MemberSample(FIRST, false)),
            Map.of(ALICE.sessionId(), new Position(DIMENSION, 400, 8)), List.of(FAR), readySessions());

        assertTrue(adapter.rank(A, mixed).isEmpty());
    }

    @Test
    void matchingOldSampleAndTopologyStillRefuseCurrentCommittedGeneration() {
        refreshWest(NEXT, false);
        commitWestToAlice();
        var stale = occupiedWest(NEXT, farSourcePosition());

        assertEquals(Status.RESOLVED, graph.component(WEST).status());
        assertTrue(adapter.rank(A, stale).isEmpty());
    }

    @Test
    void occupiedReleaseExceptionUsesActualCommittedSourceAndItsPosition() {
        commitWestToAlice();
        refreshWest(TRANSFERRED, false);
        var current = occupiedWest(TRANSFERRED, farSourcePosition());

        assertEquals(List.of(new Proposal(WEST_ONLY, new ClaimArbiter.Owner(ALICE.sessionId()), BOB.sessionId())),
            adapter.rank(A, current));
    }

    @Test
    void missingSourcePositionCannotSatisfyOccupiedReleaseException() {
        commitWestToAlice();
        refreshWest(TRANSFERRED, false);

        assertTrue(adapter.rank(A, occupiedWest(TRANSFERRED, Map.of())).isEmpty());
    }

    @Test
    void duplicateAuthoritativeSessionIsNotARoundSample() {
        var duplicate = new Sample(100, UNIT, FREE, Map.of(), List.of(NEAR, NEAR), readySessions());

        assertTrue(adapter.rank(A, duplicate).isEmpty());
    }

    @Test
    void resolvedGraphAtPreviousOwnerGenerationCannotQualifyCurrentSource() {
        refreshWest(NEXT, false);
        commitWestToAlice();
        var current = occupiedWest(TRANSFERRED, farSourcePosition());

        assertEquals(Status.RESOLVED, graph.component(WEST).status());
        assertTrue(adapter.rank(A, current).isEmpty());
    }

    @Test
    void sameGenerationOldTopologyVersionCannotQualifyOwnOfferOrRanking() {
        var newer = Map.of(A, new MemberSample(NEXT, false), B, new MemberSample(FIRST, false));
        var current = new Sample(100, UNIT, newer, Map.of(), List.of(FAR), readySessions());
        assertTrue(adapter.rank(A, current).isEmpty());
        var offer = reserve(BOB);
        assertTrue(ledger.ready(offer, BOB, READY, 100));

        assertEquals(Status.RESOLVED, graph.component(WEST).status());
        assertFalse(adapter.recheck(A, current, offer));
        refreshWest(NEXT, true);
        assertTrue(adapter.recheck(A, current, offer));
    }

    @Test
    void resolvedGraphInAnotherDimensionCannotSupplyTopology() {
        var foreign = graph(NETHER);
        var wrong = new LedgerBackedArbitration(DIMENSION, foreign, ledger, new ClaimArbiter(4, 12));
        assertEquals(Status.RESOLVED, foreign.component(WEST).status());
        assertTrue(wrong.rank(A, sample(100)).isEmpty());
        var offer = reserve(BOB);

        assertFalse(wrong.recheck(A, sample(100), offer));
    }

    @Test
    void aSampleAtTickZeroIsRanked() {
        assertEquals(2, adapter.rank(B, sample(0)).size());
        assertThrows(IllegalArgumentException.class, () -> sample(-1));
    }

    @Test
    void aMemberBeyondTheBandIndexIsRefusedOnBothPaths() {
        var offer = reserve(BOB);
        var unrepresentable = new ChunkPos(Integer.MAX_VALUE, 0);

        assertTrue(adapter.rank(unrepresentable, sample(100)).isEmpty());
        assertFalse(adapter.recheck(unrepresentable, sample(100), offer));
    }

    @Test
    void aComponentOfExactlyTheLargestAllowedSizeIsMeasured() {
        var small = new LedgerBackedArbitration(DIMENSION, graph, ledger, new ClaimArbiter(2, 12));
        assertEquals(2, small.rank(B, sample(100)).size());

        var offer = ledger.offer(UNIT, INSTANCE, BOB, 100).orElseThrow();
        assertTrue(ledger.ready(offer, BOB, READY, 101));
        assertTrue(small.recheck(A, sample(101), offer));
    }

    @Test
    void aSampleWhoseCandidatesOmitTheChosenDestinationIsRefused() {
        var offer = reserve(BOB);
        var onlyAlice = new Sample(101, UNIT, FREE, Map.of(), List.of(NEAR), readySessions());

        assertFalse(adapter.recheck(A, onlyAlice, offer));
    }

    @Test
    void aMissingMemberIsAProgrammingErrorOnBothPaths() {
        var offer = reserve(BOB);

        assertThrows(NullPointerException.class, () -> adapter.rank(null, sample(100)));
        assertThrows(NullPointerException.class, () -> adapter.recheck(null, sample(100), offer));
    }

    @Test
    void aSampleAtTickZeroCanStillRecheck() {
        var offer = ledger.offer(UNIT, INSTANCE, BOB, 0).orElseThrow();
        assertTrue(ledger.ready(offer, BOB, READY, 0));

        assertTrue(adapter.recheck(A, sample(0), offer));
        assertThrows(IllegalArgumentException.class, () -> sample(-1));
    }

    @Test
    void aGenerationTheLedgerNoLongerHoldsCannotBeProjected() {
        refreshWest(TRANSFERRED, false);
        var offer = ledger.offer(WEST_ONLY, INSTANCE, BOB, 103).orElseThrow();
        var ready = new OwnershipLedger.Boundary(Map.of(A, new Frontier(0, 0)));
        assertTrue(ledger.ready(offer, BOB, ready, 104));
        var stale = new Sample(104, WEST_ONLY, Map.of(A, new MemberSample(TRANSFERRED, false)),
            Map.of(), List.of(FAR, NEAR), readySessions());

        assertFalse(adapter.recheck(A, stale, offer));
    }

    @Test
    void anAwayClaimIsHonouredOnlyWhenTheSampleSaysSo() {
        var offer = reserve(BOB);
        var away = claimant(BOB, 100, true);
        var withAway = new Sample(101, UNIT, FREE, Map.of(), List.of(away), readySessions(), Set.of(BOB.sessionId()));
        var withoutAway = new Sample(101, UNIT, FREE, Map.of(), List.of(away), readySessions(), Set.of());

        assertTrue(adapter.recheck(A, withAway, offer));
        assertFalse(adapter.recheck(A, withoutAway, offer));
    }

    @Test
    void aComponentWithAChunkTheUnitDoesNotHoldIsRefused() {
        var extra = new ChunkPos(0, 1);
        var split = new TransferUnit(DIMENSION, Set.of(A, extra));
        var members = Map.of(A, new MemberSample(FIRST, false), extra, new MemberSample(FIRST, false));
        var offer = ledger.offer(split, INSTANCE, BOB, 100).orElseThrow();
        var boundary = new OwnershipLedger.Boundary(Map.of(A, new Frontier(0, 0), extra, new Frontier(0, 0)));
        assertTrue(ledger.ready(offer, BOB, boundary, 101));
        var sample = new Sample(101, split, members, Map.of(), List.of(FAR, NEAR), readySessions());

        assertFalse(adapter.recheck(A, sample, offer));
    }

    @Test
    void aChunkTheBandIndexCannotHoldIsRefusedOnBothPaths() {
        var beyond = new ChunkPos((Integer.MAX_VALUE >> 4) + 1, 0);
        var unit = new TransferUnit(DIMENSION, Set.of(beyond));
        var members = Map.of(beyond, new MemberSample(FIRST, false));
        var offer = ledger.offer(unit, INSTANCE, BOB, 100).orElseThrow();
        var boundary = new OwnershipLedger.Boundary(Map.of(beyond, new Frontier(0, 0)));
        assertTrue(ledger.ready(offer, BOB, boundary, 101));
        var near = claimant(BOB, 16.0 * ((Integer.MAX_VALUE >> 4) + 1) + 8, true);
        var sample = new Sample(101, unit, members, Map.of(), List.of(near), readySessions());

        assertTrue(adapter.rank(beyond, sample).isEmpty());
        assertFalse(adapter.recheck(beyond, sample, offer));
    }

    private static Map<UUID, Position> farSourcePosition() {
        return Map.of(ALICE.sessionId(), new Position(DIMENSION, 400, 8));
    }

    private static Sample occupiedWest(Revision revision, Map<UUID, Position> ownerPositions) {
        return new Sample(103, WEST_ONLY, Map.of(A, new MemberSample(revision, true)), ownerPositions, List.of(FAR), readySessions());
    }

    private void commitWestToAlice() {
        var offer = ledger.offer(WEST_ONLY, INSTANCE, ALICE, 100).orElseThrow();
        var ready = new OwnershipLedger.Boundary(Map.of(A, new Frontier(0, 0)));
        var ended = new OwnershipLedger.Boundary(Map.of(A, new Frontier(1, 0)));
        var stopped = new FinalState(Map.of(A, 0L), ended, new UUID(0, 3));
        assertTrue(ledger.ready(offer, ALICE, ready, 101));
        assertTrue(ledger.requestStop(offer, true, 101));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 102));
        ledger.destinationInstalled(offer, ALICE, stopped, 102).orElseThrow();
    }

    private Offer reserve(SubServer destination) {
        return ledger.offer(UNIT, INSTANCE, destination, 100).orElseThrow();
    }

    private static Sample sample(long tick) {
        return new Sample(tick, UNIT, FREE, Map.of(), List.of(FAR, NEAR), readySessions());
    }

    private static Set<UUID> readySessions() {
        return Set.of(ALICE.sessionId(), BOB.sessionId());
    }

    private static Claimant claimant(SubServer server, double x, boolean running) {
        return new Claimant(server.sessionId(), new UUID(1, server.sessionId().getLeastSignificantBits()),
            new Position(DIMENSION, x, 8), 3, true, running);
    }

    private static RedstoneSetGraph graph(Identifier dimension) {
        var rules = TestRuleSets.complete(RULES, (bands -> LINK.equals(bands.boundary()) && "test:link".equals(bands.stateAt(LEFT_PIN)) ? List.of(CROSSING) : List.of()));
        var result = new RedstoneSetGraph(new BorderBandIndex(dimension.toString(), -64, 320, rules));
        var borders = Stream.concat(Boundary.around(WEST).stream(), Boundary.around(EAST).stream()).distinct().toList();
        borders.forEach(border -> {
            result.observe(border.first(), FIRST);
            result.observe(border.second(), FIRST);
        });
        borders.forEach(border -> publish(result, dimension, border, LINK.equals(border), FIRST));
        return result;
    }

    private void refreshWest(Revision revision, boolean retainLink) {
        graph.observe(WEST, revision);
        Boundary.around(WEST).forEach(border -> publish(graph, DIMENSION, border, retainLink && LINK.equals(border), revision));
    }

    private static void publish(RedstoneSetGraph graph, Identifier dimension, Boundary border, boolean linked, Revision revision) {
        graph.update(border,
            new Summary(dimension.toString(), border, border.first(), border.first().equals(WEST) ? revision : FIRST,
                RULES, -64, 320, linked ? Map.of(LEFT_PIN, "test:link") : Map.of()),
            new Summary(dimension.toString(), border, border.second(), border.second().equals(WEST) ? revision : FIRST,
                RULES, -64, 320, Map.of()));
    }
}
