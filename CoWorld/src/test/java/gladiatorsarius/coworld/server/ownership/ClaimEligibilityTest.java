package gladiatorsarius.coworld.server.ownership;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.MemberSample;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Facts;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Won;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class ClaimEligibilityTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(A, B));
    private static final UUID SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final Identity ID = new Identity("test-game", "test-mods", 1);

    private final BorderTopology emptyTopology = new BorderTopology(
            TestRuleSets.complete(ID, bands -> List.of()));

    @Test
    void anOfferNobodyWonIsNotEligible() {
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> facts(false));

        assertFalse(eligibility.stillEligible(offer(1)));
    }

    @Test
    void anOccupiedMemberRefusesTheHandover() {
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> facts(true));
        eligibility.remember(List.of(new Won(offer(1), sample())));

        assertFalse(eligibility.stillEligible(offer(1)), "an unmodded player in a member pins the unit");
    }

    @Test
    void anOccupiedMemberIsReleasedOnceTheOldOwnerIsBeyondTheDistance() {
        // The default threshold is 12 chunks, so 13 releases and 12 stays protected.
        assertTrue(ClaimEligibility.releasedByDistance(UNIT, List.of(A), SESSION,
            new Position(WORLD, 13 * 16 + 8, 8), 12));
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(A), SESSION,
            new Position(WORLD, 12 * 16 + 8, 8), 12), "equality stays protected");
    }

    @Test
    void everyOccupiedMemberMustQualify() {
        // B sits one chunk east of A, so the same owner is 12 chunks from B while 13 from A.
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(A, B), SESSION,
            new Position(WORLD, 13 * 16 + 8, 8), 12), "one occupied member inside the distance pins the whole set");
    }

    @Test
    void theRealServerHasNoOwnerPlayerToMeasureFrom() {
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(A), null,
            new Position(WORLD, 13 * 16 + 8, 8), 12));
    }

    @Test
    void aMissingOwnerPositionDoesNotRelease() {
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(A), SESSION, null, 12));
    }

    @Test
    void anOwnerInAnotherDimensionDoesNotRelease() {
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(A), SESSION,
            new Position(Identifier.withDefaultNamespace("the_nether"), 13 * 16 + 8, 8), 12));
    }

    @Test
    void aMemberOutsideTheUnitDoesNotRelease() {
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(new ChunkPos(40, 40)), SESSION,
            new Position(WORLD, 13 * 16 + 8, 8), 12));
    }

    @Test
    void negativeChunksAreFlooredTheSameWay() {
        var west = new ChunkPos(-1, -1);
        // Block -208 is chunk -13, twelve chunks west of -1: protected. Block -209 is chunk -14: released.
        assertFalse(ClaimEligibility.releasedByDistance(new TransferUnit(WORLD, Set.of(west)), List.of(west), SESSION,
            new Position(WORLD, -208, -8), 12));
        assertTrue(ClaimEligibility.releasedByDistance(new TransferUnit(WORLD, Set.of(west)), List.of(west), SESSION,
            new Position(WORLD, -209, -8), 12));
    }

    @Test
    void withoutFactsNothingIsEligible() {
        var held = new AtomicReference<Facts>(null);
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            held::get);
        eligibility.remember(List.of(new Won(offer(1), sample())));

        assertFalse(eligibility.stillEligible(offer(1)));
    }

    @Test
    void aUnitTheTopologyNoLongerHoldsIsNotEligible() {
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> facts(false));
        eligibility.remember(List.of(new Won(offer(1), sample())));

        assertFalse(eligibility.stillEligible(offer(1)), "an untracked dimension cannot be rechecked");
    }

    @Test
    void forgettingAWinEndsItsEligibility() {
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> facts(false));
        eligibility.remember(List.of(new Won(offer(1), sample())));

        eligibility.forget(1);

        assertFalse(eligibility.stillEligible(offer(1)));
    }

    private static Offer offer(long id) {
        return new Offer(id, UNIT, RealServer.INSTANCE, new SubServer(SESSION), Map.of(A, 1L, B, 1L), 100);
    }

    private static Sample sample() {
        var revision = new Revision(0, 1);
        return new Sample(100, UNIT, Map.of(A, new MemberSample(revision, false), B, new MemberSample(revision, false)),
            Map.of(SESSION, new Position(WORLD, 8, 8)),
            List.of(new Claimant(SESSION, UUID.randomUUID(), new Position(WORLD, 8, 8), 8, true, true)),
            Set.of(SESSION));
    }

    private static Facts facts(boolean occupied) {
        return new Facts() {
            @Override
            public List<Claimant> candidates() {
                return List.of();
            }

            @Override
            public boolean caughtUp(UUID sessionId, TransferUnit unit) {
                return true;
            }

            @Override
            public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
                return occupied;
            }

            @Override
            public Position ownerPosition(UUID sessionId) {
                return new Position(WORLD, 8, 8);
            }
        };
    }
}
