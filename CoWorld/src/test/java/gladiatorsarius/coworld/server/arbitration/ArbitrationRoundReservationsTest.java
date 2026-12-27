package gladiatorsarius.coworld.server.arbitration;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ArbitrationRoundReservations.Round;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.MemberSample;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Reservation;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class ArbitrationRoundReservationsTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final TransferUnit FIRST = new TransferUnit(WORLD, Set.of(A));
    private static final TransferUnit SECOND = new TransferUnit(WORLD, Set.of(B));
    private static final TransferUnit OVERLAP = new TransferUnit(WORLD, Set.of(A, B));
    private static final Revision REVISION = new Revision(0, 1);
    private static final Revision COMMITTED = new Revision(1, 1);
    private static final Identity RULES = new Identity("test", "none", 1);
    private static final Claimant FAR = claimant(1, 1, 30);
    private static final Claimant NEAR = claimant(2, -1, 8);
    private static final Claimant TIED_LOW_UUID = claimant(3, 0, 8);
    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final RedstoneSetGraph graph = graph(WORLD, false, REVISION);
    private final ArbitrationRoundReservations rounds = new ArbitrationRoundReservations(ledger, new ClaimArbiter(4, 12), Map.of(WORLD, graph));

    @Test
    void earlierEligibleRoundKeepsItsReservationAgainstANearerLaterClaimant() {
        var first = rounds.reserve(round(100, sample(100, FIRST, FAR))).orElseThrow().getFirst();
        var later = rounds.reserve(round(101, sample(101, FIRST, NEAR))).orElseThrow();

        assertEquals(new SubServer(FAR.sessionId()), first.destination());
        assertEquals(100L, first.offeredAt());
        assertTrue(later.isEmpty());
        assertEquals(first, ((Reservation) ledger.view(FIRST, 101).members().get(A).reservation().orElseThrow()).offer());
        assertEquals(new OwnershipLedger.Ownership(INSTANCE, 0), ledger.ownership(WORLD, A));
    }

    @Test
    void exactDistanceTieUsesUnsignedPlayerIdNotSessionIdOrSubmissionOrder() {
        var offers = rounds.reserve(round(100, sample(100, FIRST, NEAR, TIED_LOW_UUID))).orElseThrow();

        assertEquals(1, offers.size());
        assertEquals(new SubServer(TIED_LOW_UUID.sessionId()), offers.getFirst().destination());
    }

    @Test
    void duplicateTickCannotRecreateAnAbortedOfferButNextRoundCanReserve() {
        var firstRound = round(100, sample(100, FIRST, NEAR));
        var first = rounds.reserve(firstRound).orElseThrow().getFirst();
        ledger.abort(first).orElseThrow();

        assertTrue(rounds.reserve(firstRound).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
        var next = rounds.reserve(round(101, sample(101, FIRST, FAR))).orElseThrow().getFirst();
        assertEquals(first.id() + 1, next.id());
    }

    @Test
    void closingAnEmptyRoundRejectsAnOlderEligibleSample() {
        assertTrue(rounds.reserve(round(101)).orElseThrow().isEmpty());

        assertTrue(rounds.reserve(round(100, sample(100, FIRST, NEAR))).isEmpty());
        assertTrue(ledger.view(FIRST, 101).members().get(A).reservation().isEmpty());
    }

    @Test
    void knownOrUnverifiedPendingTopologyJoinsRefuseEvenWithMatchingGraph() {
        assertTrue(rounds.reserve(new Round(100, false, List.of(sample(100, FIRST, NEAR)))).isEmpty());

        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
    }

    @Test
    void overlappingUnitsRejectBeforeAnyReservation() {
        var conflict = round(100, sample(100, FIRST, NEAR), sample(100, OVERLAP, NEAR));

        assertTrue(rounds.reserve(conflict).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
        assertTrue(ledger.view(SECOND, 100).members().get(B).reservation().isEmpty());
    }

    @Test
    void duplicateCompleteUnitRejectsBeforeAnyReservation() {
        var duplicate = round(100, sample(100, FIRST, NEAR), sample(100, FIRST, FAR));

        assertTrue(rounds.reserve(duplicate).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
    }

    @Test
    void wrongUnitTickRejectsBeforeAnyReservation() {
        var mixed = round(100, sample(100, FIRST, NEAR), sample(99, SECOND, FAR));

        assertTrue(rounds.reserve(mixed).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
    }

    @Test
    void repeatedSessionInLaterUnitRejectsBeforeEarlierUnitCanReserve() {
        var duplicate = claimant(2, 12, 9);
        var malformed = round(100, sample(100, FIRST, NEAR), sample(100, SECOND, NEAR, duplicate));

        assertTrue(rounds.reserve(malformed).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
    }

    @Test
    void repeatedPlayerInLaterUnitRejectsBeforeEarlierUnitCanReserve() {
        var duplicate = claimant(4, -1, 9);
        var malformed = round(100, sample(100, FIRST, NEAR), sample(100, SECOND, NEAR, duplicate));

        assertTrue(rounds.reserve(malformed).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
    }

    @Test
    void insufficientOfferIdsRejectBeforeEitherUnitReserves() throws ReflectiveOperationException {
        // Arrange an otherwise unreachable boundary without adding an ID-reset path to the ledger.
        var counter = OwnershipLedger.class.getDeclaredField("lastId");
        counter.setAccessible(true);
        counter.setLong(ledger, Long.MAX_VALUE - 1);
        var multiple = round(100, sample(100, FIRST, NEAR), sample(100, SECOND, FAR));

        assertTrue(rounds.reserve(multiple).isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
        assertTrue(ledger.view(SECOND, 100).members().get(B).reservation().isEmpty());
        var last = rounds.reserve(round(100, sample(100, FIRST, NEAR))).orElseThrow().getFirst();
        assertEquals(Long.MAX_VALUE, last.id());
    }

    @Test
    void sameCoordinatesInTwoDimensionsReserveIndependentlyInOneRound() {
        var nether = new TransferUnit(NETHER, Set.of(A));
        var netherCandidate = new Claimant(FAR.sessionId(), FAR.playerId(), new Position(NETHER, 8, 8), 3, true, true);
        var crossWorld = crossWorldRounds();

        var offers = crossWorld.reserve(round(100, sample(100, FIRST, NEAR), sample(100, nether, netherCandidate))).orElseThrow();

        assertEquals(List.of(FIRST, nether), offers.stream().map(OwnershipLedger.Offer::unit).toList());
    }

    @Test
    void closingARoundInOneDimensionRejectsAnOlderRoundInAnother() {
        var nether = new TransferUnit(NETHER, Set.of(A));
        var netherCandidate = new Claimant(FAR.sessionId(), FAR.playerId(), new Position(NETHER, 8, 8), 3, true, true);
        var crossWorld = crossWorldRounds();
        crossWorld.reserve(round(101, sample(101, FIRST, NEAR))).orElseThrow();

        assertTrue(crossWorld.reserve(round(100, sample(100, nether, netherCandidate))).isEmpty());
        assertTrue(ledger.view(nether, 101).members().get(A).reservation().isEmpty());
    }

    @Test
    void nearerClaimantDoesNotDisplaceAPrecommittedSource() {
        var incumbent = new SubServer(FAR.sessionId());
        var first = ledger.offer(FIRST, INSTANCE, incumbent, 98).orElseThrow();
        var ready = new OwnershipLedger.Boundary(Map.of(A, new OwnershipLedger.Frontier(0, 0)));
        var finalBoundary = new OwnershipLedger.Boundary(Map.of(A, new OwnershipLedger.Frontier(1, 1)));
        var stopped = new OwnershipLedger.FinalState(Map.of(A, 0L), finalBoundary, new UUID(0, 10));
        assertTrue(ledger.ready(first, incumbent, ready, 98));
        assertTrue(ledger.requestStop(first, true, 98));
        assertTrue(ledger.sourceStopped(first, INSTANCE, stopped, 99));
        ledger.destinationInstalled(first, incumbent, stopped, 99).orElseThrow();
        var current = new ArbitrationRoundReservations(ledger, new ClaimArbiter(4, 12), Map.of(WORLD, graph(WORLD, false, COMMITTED)));
        var sample = new Sample(100, FIRST, Map.of(A, new MemberSample(COMMITTED, false)), Map.of(), List.of(NEAR), Set.of(NEAR.sessionId()));

        assertTrue(current.reserve(round(100, sample)).orElseThrow().isEmpty());
        assertEquals(new OwnershipLedger.Ownership(incumbent, 1), ledger.ownership(WORLD, A));
    }

    @Test
    void exactDisjointUnitsEachGetOneOffer() {
        var offers = rounds.reserve(round(100, sample(100, FIRST, NEAR), sample(100, SECOND, FAR))).orElseThrow();

        assertEquals(List.of(FIRST, SECOND), offers.stream().map(OwnershipLedger.Offer::unit).toList());
        assertEquals(Map.of(A, 0L), offers.getFirst().sourceGenerations());
    }

    @Test
    void exactConnectedComponentGetsOneReservationForAllMembers() {
        var connected = new ArbitrationRoundReservations(ledger, new ClaimArbiter(4, 12), Map.of(WORLD, graph(WORLD, true, REVISION)));
        var offers = connected.reserve(round(100, sample(100, OVERLAP, NEAR, FAR))).orElseThrow();

        assertEquals(1, offers.size());
        var offer = offers.getFirst();
        assertEquals(OVERLAP, offer.unit());
        assertEquals(Map.of(A, 0L, B, 0L), offer.sourceGenerations());
        assertEquals(offer, ((Reservation) ledger.view(SECOND, 100).members().get(B).reservation().orElseThrow()).offer());
    }

    @Test
    void claimedUnitThatDoesNotMatchGraphCannotReserve() {
        var offers = rounds.reserve(round(100, sample(100, OVERLAP, NEAR))).orElseThrow();

        assertTrue(offers.isEmpty());
        assertTrue(ledger.view(FIRST, 100).members().get(A).reservation().isEmpty());
    }

    private ArbitrationRoundReservations crossWorldRounds() {
        return new ArbitrationRoundReservations(ledger, new ClaimArbiter(4, 12),
            Map.of(WORLD, graph, NETHER, graph(NETHER, false, REVISION)));
    }

    private static Round round(long tick, Sample... units) {
        return new Round(tick, true, List.of(units));
    }

    private static Sample sample(long tick, TransferUnit unit, Claimant... candidates) {
        var members = unit.chunks().equals(Set.of(A, B))
            ? Map.of(A, new MemberSample(REVISION, false), B, new MemberSample(REVISION, false))
            : Map.of(unit.chunks().iterator().next(), new MemberSample(REVISION, false));
        return new Sample(tick, unit, members, Map.of(), List.of(candidates),
            Stream.of(candidates).map(Claimant::sessionId).collect(Collectors.toSet()));
    }

    private static Claimant claimant(long session, long playerHigh, double x) {
        return new Claimant(new UUID(0, session), new UUID(playerHigh, 0), new Position(WORLD, x, 8), 3, true, true);
    }

    private static RedstoneSetGraph graph(Identifier dimension, boolean linked, Revision west) {
        var link = new Boundary(new Chunk(0, 0), new Chunk(1, 0));
        var crossing = new Dependency(Kind.SIGNAL, List.of(Node.block(new BorderBandIndex.Position(15, 64, 8)),
            Node.block(new BorderBandIndex.Position(16, 64, 8))));
        var rules = TestRuleSets.complete(RULES, (bands -> linked && link.equals(bands.boundary()) ? List.of(crossing) : List.of()));
        var result = new RedstoneSetGraph(new BorderBandIndex(dimension.toString(), -64, 320, rules));
        var boundaries = Stream.concat(Boundary.around(new Chunk(0, 0)).stream(),
            Boundary.around(new Chunk(1, 0)).stream()).distinct().toList();
        boundaries.forEach(side -> {
            result.observe(side.first(), revision(side.first(), west));
            result.observe(side.second(), revision(side.second(), west));
        });
        boundaries.forEach(side -> result.update(side, band(dimension, side, side.first(), west), band(dimension, side, side.second(), west)));
        return result;
    }

    private static Revision revision(Chunk chunk, Revision west) {
        return chunk.x() == A.x() && chunk.z() == A.z() ? west : REVISION;
    }

    private static Summary band(Identifier dimension, Boundary side, Chunk member, Revision west) {
        return new Summary(dimension.toString(), side, member, revision(member, west), RULES, -64, 320, Map.of());
    }
}
