package gladiatorsarius.coworld.server.ownership;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Facts;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Seed;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class ClaimRoundsTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final String DIMENSION = WORLD.toString();
    private static final Chunk A = new Chunk(-2, -2);
    private static final Chunk B = new Chunk(-1, -2);
    private static final Boundary EAST = new Boundary(A, B);
    private static final ChunkPos A_POS = new ChunkPos(A.x(), A.z());
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final UUID SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000bb");
    private static final Position NEAR = new Position(WORLD, -24, -24);
    private static final Claimant CLAIMANT = new Claimant(SESSION, PLAYER, NEAR, 8, true, true);

    private final BorderTopology topology = new BorderTopology(
            TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final ClaimRounds rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);

    @Test
    void reservesAClaimOnTheResolvedComponentAndLeavesTheOwnerInPlace() {
        resolveBothSides();

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of())).orElseThrow();

        assertEquals(1, offers.size());
        var won = offers.getFirst();
        var offer = won.offer();
        assertEquals(new TransferUnit(WORLD, Set.of(A_POS, new ChunkPos(B.x(), B.z()))), won.offer().unit());
        assertEquals(won.offer().unit(), won.sample().unit(), "a win carries the sample it was ranked from");
        assertSame(INSTANCE, offer.source());
        assertEquals(SESSION, ((OwnershipLedger.SubServer) offer.destination()).sessionId());
        assertSame(INSTANCE, ledger.ownership(WORLD, A_POS).owner());
    }

    @Test
    void ranksNothingUntilBothSidesOfTheBoundaryAreAccepted() {
        topology.observe(DIMENSION, -64, 384, A);
        topology.accept(new Summary(DIMENSION, EAST, A, new Revision(0, 1), ID, -64, 320, Map.of()));

        assertTrue(rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of())).isEmpty());
        assertSame(INSTANCE, ledger.ownership(WORLD, A_POS).owner());
    }

    @Test
    void ranksNothingForASessionThatIsNotCaughtUp() {
        resolveBothSides();

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(), Map.of())).orElseThrow();

        assertTrue(offers.isEmpty());
        assertSame(INSTANCE, ledger.ownership(WORLD, A_POS).owner());
    }

    @Test
    void skipsADimensionTheTopologyDoesNotTrack() {
        resolveBothSides();

        var other = Identifier.withDefaultNamespace("the_nether");

        assertTrue(rounds.round(100, true, List.of(new Seed(other, A_POS)), facts(Set.of(SESSION), Map.of())).isEmpty());
    }

    @Test
    void refusesARoundTheCallerCannotAttestAsComplete() {
        resolveBothSides();

        assertTrue(rounds.round(100, false, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of())).isEmpty());
    }

    @Test
    void passesTheOccupiedAnswerThroughToTheRound() {
        resolveBothSides();
        var facts = facts(Set.of(SESSION), Map.of(A_POS, true));

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts).orElseThrow();

        assertTrue(offers.isEmpty());
        assertSame(INSTANCE, ledger.ownership(WORLD, A_POS).owner());
        assertTrue(facts.asked, "the round must ask whether an unmodded player occupies a member");
    }

    /**
     * Tracks A, B and their neighbours and evaluates every boundary inside that set, so the component that holds
     * A is closed: the graph only reports a component resolved once each member's four sides are known.
     */
    @Test
    void seedsEveryChunkATrackedBoundaryJoinsOnce() {
        resolveBothSides();

        var seeds = ClaimRounds.seeds(topology, WORLD);

        // The tracked neighbourhood is four chunks across and three deep, and each is seeded once however many
        // boundaries it takes part in.
        assertEquals(12, seeds.size());
        assertTrue(seeds.contains(new Seed(WORLD, A_POS)));
        assertTrue(seeds.contains(new Seed(WORLD, new ChunkPos(B.x(), B.z()))));
        assertTrue(ClaimRounds.seeds(topology, Identifier.withDefaultNamespace("the_nether")).isEmpty(),
            "an untracked dimension has no seeds");
    }

    private void resolveBothSides() {
        track(topology, A.x() - 1, B.x() + 1, A.z() - 1, A.z() + 1);
    }

    /** Tracks one rectangular neighbourhood and evaluates every boundary inside it, so each interior chunk resolves. */
    private static void track(BorderTopology topology, int fromX, int toX, int fromZ, int toZ) {
        var chunks = new ArrayList<Chunk>();
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                chunks.add(new Chunk(x, z));
            }
        }
        var revisions = new HashMap<Chunk, Revision>();
        for (var chunk : chunks) {
            revisions.put(chunk, topology.observe(DIMENSION, -64, 384, chunk));
        }
        var seen = new HashSet<Boundary>();
        for (var chunk : chunks) {
            for (var boundary : Boundary.around(chunk)) {
                if (!seen.add(boundary)) continue;
                var first = revisions.get(boundary.first());
                var second = revisions.get(boundary.second());
                if (first == null || second == null) continue;
                topology.accept(new Summary(DIMENSION, boundary, boundary.first(), first, ID, -64, 320, Map.of()));
                topology.accept(new Summary(DIMENSION, boundary, boundary.second(), second, ID, -64, 320, Map.of()));
            }
        }
    }

    private static FakeFacts facts(Set<UUID> caughtUp, Map<ChunkPos, Boolean> occupied) {
        return new FakeFacts(caughtUp, occupied);
    }

    private static final class FakeFacts implements Facts {
        private final Set<UUID> caughtUp;
        private final Map<ChunkPos, Boolean> occupied;
        private boolean asked;

        FakeFacts(Set<UUID> caughtUp, Map<ChunkPos, Boolean> occupied) {
            this.caughtUp = caughtUp;
            this.occupied = occupied;
        }

        @Override
        public List<Claimant> candidates() {
            return List.of(CLAIMANT);
        }

        @Override
        public boolean caughtUp(UUID sessionId, TransferUnit unit) {
            return caughtUp.contains(sessionId);
        }

        @Override
        public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
            asked = true;
            return occupied.getOrDefault(member, false);
        }

        @Override
        public Position ownerPosition(UUID sessionId) {
            return NEAR;
        }
    }

    @Test
    void offersAUnitAwayFromEverySessionOnlyWhenTheFactsAllowClaimingAway() {
        resolveBothSides();
        var far = new Claimant(SESSION, PLAYER, new Position(WORLD, NEAR.x() - 400, NEAR.z()), 8, true, true);

        assertTrue(roundWith(far, false, true, 100).isEmpty(),
            "at the default level a unit outside the claimant's square is not its to claim");
        assertEquals(1, roundWith(far, true, true, 101).size(),
            "offload_level=maximum hands an away unit to a session the facts allow to claim away");
        assertTrue(roundWith(far, true, false, 102).isEmpty(),
            "an away claim still needs the session's own ping and TPS evidence");
    }

    @Test
    void oneRoundOffersASessionOnlyItsShareOfAwayUnits() {
        // Sixteen resolved units, each its own chunk: more than one session may be offered away in a single round.
        var wide = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
        track(wide, 0, 5, 0, 5);
        var far = new Claimant(SESSION, PLAYER, new Position(WORLD, NEAR.x() - 400, NEAR.z()), 8, true, true);
        var seeds = ClaimRounds.seeds(wide, WORLD);
        var fresh = new ClaimRounds(new OwnershipLedger(10), new ClaimArbiter(4, 12), wide);

        var won = fresh.round(100, true, seeds, new AwayFacts(far, true, true)).orElse(List.of());

        assertEquals(ClaimRounds.AWAY_CLAIMS_PER_ROUND, won.size(),
            "a session gets its share of away units this round and the rest wait for the next round");
        assertTrue(won.stream().allMatch(win -> win.sample().awaySessions().contains(SESSION)));
    }

    @Test
    void anAwayClaimStaysInTheClaimantsOwnDimension() {
        resolveBothSides();
        var nether = Identifier.withDefaultNamespace("the_nether");
        var far = new Claimant(SESSION, PLAYER, new Position(nether, NEAR.x() - 400, NEAR.z()), 8, true, true);

        assertTrue(roundWith(far, true, true, 100).isEmpty(),
            "a session standing in another dimension does not simulate this one's chunks away from itself");
    }

    /** A round on its own ledger, so a reserved unit in one case cannot answer for another. */
    private List<ClaimRounds.Won> roundWith(Claimant claimant, boolean away, boolean mayClaimAway, long tick) {
        var fresh = new ClaimRounds(new OwnershipLedger(10), new ClaimArbiter(4, 12), topology);
        return fresh.round(tick, true, List.of(new Seed(WORLD, A_POS)), new AwayFacts(claimant, away, mayClaimAway))
            .orElse(List.of());
    }

    /** Facts for a claimant standing far from the unit, with the two away answers the test chose. */
    private record AwayFacts(Claimant claimant, boolean away, boolean mayClaimAway) implements Facts {
        @Override
        public List<Claimant> candidates() {
            return List.of(claimant);
        }

        @Override
        public boolean caughtUp(UUID sessionId, TransferUnit unit) {
            return claimant.sessionId().equals(sessionId);
        }

        @Override
        public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
            return false;
        }

        @Override
        public Position ownerPosition(UUID sessionId) {
            return claimant.position();
        }

        @Override
        public boolean awayFromEverySession(TransferUnit unit) {
            return away;
        }

        @Override
        public boolean mayClaimAway(UUID sessionId) {
            return mayClaimAway && claimant.sessionId().equals(sessionId);
        }
    }

    private static List<Dependency> cross(Boundary side) {
        if (!side.equals(EAST)) {
            return List.of();
        }
        var a = side.first();
        boolean xAxis = a.x() != side.second().x();
        var from = new BorderBandIndex.Position(a.x() * 16 + (xAxis ? 15 : 8), 3, a.z() * 16 + (xAxis ? 8 : 15));
        var to = new BorderBandIndex.Position(from.x() + (xAxis ? 1 : 0), 3, from.z() + (xAxis ? 0 : 1));
        return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(to), Node.block(from))));
    }
}
