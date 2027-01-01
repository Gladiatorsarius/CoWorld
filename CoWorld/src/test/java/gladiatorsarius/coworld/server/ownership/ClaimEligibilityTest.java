package gladiatorsarius.coworld.server.ownership;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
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
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import org.junit.jupiter.api.Test;

class ClaimEligibilityTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(A, B));
    private static final UUID SESSION = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000bb");
    private static final Position NEAR = new Position(WORLD, 8, 8);
    private static final BorderBandIndex.Chunk WEST = new BorderBandIndex.Chunk(A.x(), A.z());
    private static final BorderBandIndex.Chunk EAST = new BorderBandIndex.Chunk(B.x(), B.z());
    private static final BorderBandIndex.Boundary LINK = new BorderBandIndex.Boundary(WEST, EAST);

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
    void aZeroReleaseDistanceDoesNotRelease() {
        // A threshold of zero would release an owner standing in the member's own chunk, so zero is no exception.
        assertFalse(ClaimEligibility.releasedByDistance(UNIT, List.of(B), SESSION, new Position(WORLD, 8, 8), 0));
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
    void theCommittedOwnerFromTheLedgerDecidesTheRelease() {
        var ledger = new OwnershipLedger(10);
        var old = new SubServer(UUID.fromString("00000000-0000-0000-0000-0000000000cc"));
        var incoming = new SubServer(UUID.fromString("00000000-0000-0000-0000-0000000000dd"));
        var transfer = ledger.offer(UNIT, RealServer.INSTANCE, old, 100).orElseThrow();
        var boundary = new OwnershipLedger.Boundary(Map.of(A, new Frontier(100, 1), B, new Frontier(100, 1)));
        var finalBoundary = new OwnershipLedger.Boundary(Map.of(A, new Frontier(102, 2), B, new Frontier(102, 2)));
        var stopped = new OwnershipLedger.FinalState(Map.of(A, 101L, B, 101L), finalBoundary,
            UUID.fromString("00000000-0000-0000-0000-0000000000ee"));
        assertTrue(ledger.ready(transfer, old, boundary, 100));
        assertTrue(ledger.requestStop(transfer, true, 100));
        assertTrue(ledger.sourceStopped(transfer, RealServer.INSTANCE, stopped, 101));
        assertTrue(ledger.destinationInstalled(transfer, old, stopped, 102).isPresent());
        assertTrue(ledger.offer(UNIT, old, incoming, 103).isPresent());

        var eligibility = new ClaimEligibility(emptyTopology, ledger, new ClaimArbiter(4, 12), () -> null);

        // Both members occupied: the owner is 14 chunks from A and 13 from B, so every member qualifies.
        assertTrue(eligibility.occupiedMembersReleased(UNIT, occupied(new Position(WORLD, 14 * 16 + 8, 8))));
        // 13 from A and 12 from B: one member inside the distance keeps the whole unit pinned.
        assertFalse(eligibility.occupiedMembersReleased(UNIT, occupied(new Position(WORLD, 13 * 16 + 8, 8))));
        assertFalse(eligibility.occupiedMembersReleased(UNIT, occupied(null)),
            "an owner with no sampled position does not release");
    }

    @Test
    void aServerOwnedUnitCannotQualifyThroughTheDistance() {
        // Nothing committed: the ledger answers the real server, which has no owner player to measure from.
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> null);

        assertFalse(eligibility.occupiedMembersReleased(UNIT, occupied(new Position(WORLD, 14 * 16 + 8, 8))));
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

    @Test
    void aRefusedStopNamesTheClauseThatAnsweredNo() {
        var ledger = new OwnershipLedger(10);
        var arbiter = new ClaimArbiter(4, 12);
        var held = new AtomicReference<Facts>(null);
        var withoutFacts = new ClaimEligibility(emptyTopology, ledger, arbiter, held::get);
        withoutFacts.remember(List.of(new Won(offer(1), sample())));
        assertEquals("no live claim facts", withoutFacts.refusal(offer(1)));

        var noWin = new ClaimEligibility(emptyTopology, ledger, arbiter, () -> facts(false));
        assertEquals("no remembered win", noWin.refusal(offer(1)));

        var destinationLeft = new ClaimEligibility(emptyTopology, ledger, arbiter, () -> facts(false));
        destinationLeft.remember(List.of(new Won(offer(1), sample())));
        assertEquals("the destination is no longer a candidate", destinationLeft.refusal(offer(1)),
            "the child that won the round is not a candidate any more");

        // With nobody else in the candidate list, "no candidate is the destination" is also what a guard that never
        // compared sessions at all would answer - the empty list hides the comparison. One stranger in the list makes
        // the guard answer the question it is written to answer.
        var stranger = UUID.randomUUID();
        var othersOnly = new ClaimEligibility(emptyTopology, ledger, arbiter, () -> new Facts() {
            @Override
            public List<Claimant> candidates() {
                return List.of(new Claimant(stranger, PLAYER, NEAR, 8, true, true));
            }

            @Override
            public boolean caughtUp(UUID sessionId, TransferUnit unit) {
                return true;
            }

            @Override
            public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
                return false;
            }

            @Override
            public Position ownerPosition(UUID sessionId) {
                return NEAR;
            }
        });
        othersOnly.remember(List.of(new Won(offer(1), sample())));
        assertEquals("the destination is no longer a candidate", othersOnly.refusal(offer(1)),
            "a candidate list full of other children still refuses a destination that is not among them");

        var tracked = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(tracked);
        var pinned = new ClaimEligibility(tracked, ledger, arbiter, () -> factsWithSession(true));
        pinned.remember(List.of(new Won(offer(1), sample())));
        assertEquals("an occupied member is still pinned", pinned.refusal(offer(1)),
            "a member held by an unmodded player still pins the unit");

        var untracked = new ClaimEligibility(emptyTopology, ledger, arbiter, () -> factsWithSession(false));
        untracked.remember(List.of(new Won(offer(1), sample())));
        assertEquals("the topology no longer holds the dimension", untracked.refusal(offer(1)));

        assertEquals("no offer", untracked.refusal(null));
    }

    @Test
    void aWinSurvivesTheRoundsThatRunBeforeItsReadiness() {
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> factsWithSession(false));
        eligibility.remember(List.of(new Won(offer(1), sample())));

        // A round every few ticks remembers every win it ranked, and most of those are declined rather than offered.
        // The win for the attempt whose readiness has not arrived yet has to survive all of them.
        for (long id = 1000; id < 1100; id++) {
            eligibility.remember(List.of(new Won(offer(id), sample())));
            eligibility.forget(id);
        }

        assertNotEquals("no remembered win", eligibility.refusal(offer(1)),
            "a live attempt's evidence is not evicted by later rounds");
    }

    @Test
    void anAttemptThatEndsDropsItsWin() {
        var eligibility = new ClaimEligibility(emptyTopology, new OwnershipLedger(10), new ClaimArbiter(4, 12),
            () -> factsWithSession(false));
        eligibility.remember(List.of(new Won(offer(1), sample())));

        eligibility.forget(1);

        assertEquals("no remembered win", eligibility.refusal(offer(1)),
            "an attempt that ended leaves no evidence behind");
    }

    @Test
    void theClauseIsNullExactlyWhenTheOfferStaysEligible() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var won = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var eligibility = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12), ClaimEligibilityTest::claiming);
        eligibility.remember(List.of(won));

        assertNull(eligibility.refusal(won.offer()), "an eligible offer has no clause to name");
        assertTrue(eligibility.stillEligible(won.offer()));

        eligibility.forget(won.offer().id());

        assertNotNull(eligibility.refusal(won.offer()));
        assertFalse(eligibility.stillEligible(won.offer()), "a forgotten win refuses through the same clauses");
    }

    @Test
    void aWonUnitWhoseRecheckPassesStaysEligible() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var won = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var eligibility = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12), ClaimEligibilityTest::claiming);

        eligibility.remember(List.of(won));

        assertTrue(eligibility.stillEligible(won.offer()), "a live exact win over a free, resolved component stays eligible");
    }

    @Test
    void aRoundWithMoreWinsThanAnyRetentionStillLetsItsFirstUnitStop() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var won = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var eligibility = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12), ClaimEligibilityTest::claiming);
        var wins = new ArrayList<Won>();
        wins.add(won);
        for (long id = 1000; id < 1200; id++) {
            wins.add(new Won(offer(id), sample()));
        }

        eligibility.remember(wins);

        assertTrue(eligibility.stillEligible(won.offer()),
            "a round's own wins are live attempts, so the first of them must still be able to stop");
    }

    @Test
    void theSafetyBoundDropsTheOldestWinsWhenNothingReportsAnAttemptEnd() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var first = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var eligibility = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12), ClaimEligibilityTest::claiming);
        eligibility.remember(List.of(first));

        var flood = new ArrayList<Won>();
        for (long id = 5000; id < 9100; id++) {
            flood.add(new Won(offer(id), sample()));
        }
        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = CapturedLog.attach("CoWorldServer")) {
            eligibility.remember(flood);

            assertEquals(java.util.List.of("INFO [ownership] claim win dropped without an end reason held=4100"),
                capture.lines().stream().map(Object::toString).toList(),
                "the safety bound did not report the one win it dropped: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }

        assertFalse(eligibility.stillEligible(first.offer()),
            "a caller that never reports an end cannot grow the remembered wins without limit");
    }

    @Test
    void anAwayWinWhosePingOrTpsEvidenceIsGoneAtTheStopIsNotEligible() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var won = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var away = new Sample(won.sample().tick(), won.sample().unit(), won.sample().members(),
            won.sample().ownerPositions(), won.sample().candidates(), won.sample().caughtUpSessions(),
            Set.of(SESSION));
        var clear = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12), () -> claiming(true));
        var above = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12), () -> claiming(false));

        clear.remember(List.of(new Won(won.offer(), away)));
        above.remember(List.of(new Won(won.offer(), away)));

        assertTrue(clear.stillEligible(won.offer()),
            "an away claim stays eligible while the session's ping and TPS evidence still holds");
        assertFalse(above.stillEligible(won.offer()),
            "a ping above the cap or a failed TPS window since the round refuses the away claim at the stop");
        assertEquals("the destination can no longer claim away", above.refusal(won.offer()),
            "the refusal does not say the away evidence went away");
    }

    private static Facts claiming() {
        return claiming(false);
    }

    private static Facts claiming(boolean mayClaimAway) {
        return new Facts() {
            @Override
            public List<Claimant> candidates() {
                return List.of(new Claimant(SESSION, PLAYER, NEAR, 8, true, true));
            }

            @Override
            public boolean caughtUp(UUID sessionId, TransferUnit unit) {
                return true;
            }

            @Override
            public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
                return false;
            }

            @Override
            public Position ownerPosition(UUID sessionId) {
                return NEAR;
            }

            @Override
            public boolean mayClaimAway(UUID sessionId) {
                return mayClaimAway;
            }
        };
    }

    private static List<Dependency> cross(BorderBandIndex.Boundary side) {
        if (!side.equals(LINK)) {
            return List.of();
        }
        var a = side.first();
        boolean xAxis = a.x() != side.second().x();
        var from = new BorderBandIndex.Position(a.x() * 16 + (xAxis ? 15 : 8), 3, a.z() * 16 + (xAxis ? 8 : 15));
        var to = new BorderBandIndex.Position(from.x() + (xAxis ? 1 : 0), 3, from.z() + (xAxis ? 0 : 1));
        return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(to), Node.block(from))));
    }

    /** Tracks A, B and their neighbours and evaluates every boundary inside that set, so the component that holds A closes. */
    private static void resolveBothSides(BorderTopology topology) {
        var chunks = new ArrayList<BorderBandIndex.Chunk>();
        for (int x = A.x() - 1; x <= B.x() + 1; x++) {
            for (int z = A.z() - 1; z <= A.z() + 1; z++) {
                chunks.add(new BorderBandIndex.Chunk(x, z));
            }
        }
        var revisions = new HashMap<BorderBandIndex.Chunk, Revision>();
        for (var chunk : chunks) {
            revisions.put(chunk, topology.observe(WORLD.toString(), -64, 384, chunk));
        }
        var seen = new HashSet<BorderBandIndex.Boundary>();
        for (var chunk : chunks) {
            for (var boundary : BorderBandIndex.Boundary.around(chunk)) {
                if (!seen.add(boundary)) continue;
                var first = revisions.get(boundary.first());
                var second = revisions.get(boundary.second());
                if (first == null || second == null) continue;
                topology.accept(new BorderBandIndex.Summary(WORLD.toString(), boundary, boundary.first(), first, ID,
                    -64, 320, Map.of()));
                topology.accept(new BorderBandIndex.Summary(WORLD.toString(), boundary, boundary.second(), second, ID,
                    -64, 320, Map.of()));
            }
        }
    }

    private static Facts occupied(Position ownerPosition) {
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
                return true;
            }

            @Override
            public Position ownerPosition(UUID sessionId) {
                return ownerPosition;
            }
        };
    }

    private static Offer offer(long id) {
        return new Offer(id, UNIT, RealServer.INSTANCE, new SubServer(SESSION), Map.of(A, 1L, B, 1L), 100);
    }

    @Test
    void nothingRefusesAnEligibleWinAndItReportsTheMembersItWon() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var won = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var eligibility = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12),
            ClaimEligibilityTest::claiming);
        eligibility.remember(List.of(won));

        assertNull(eligibility.refusal(won.offer()),
            "a destination that is still a candidate, with its away evidence intact and its members free, "
                + "is refused by nothing - a guard that fires here refuses every claim");
        assertEquals(List.copyOf(UNIT.chunks()), ClaimEligibility.members(won),
            "the members a caller may report are the won unit's own, not an empty list");
    }

    @Test
    void aMemberTheTopologyCannotCorroborateRefusesTheHandoverAndIsNamedInTheRefusal() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> cross(bands.boundary())));
        resolveBothSides(topology);
        var ledger = new OwnershipLedger(10);
        var rounds = new ClaimRounds(ledger, new ClaimArbiter(4, 12), topology);
        var won = rounds.round(100, true, List.of(new ClaimRounds.Seed(WORLD, A)), claiming()).orElseThrow()
            .getFirst();
        var plain = won.sample();
        var ahead = new HashMap<>(plain.members());
        var member = ahead.keySet().iterator().next();
        // The revision the topology actually holds for that member, one version further on. A hardcoded revision
        // would only be "ahead" while the shared world clock happened to be behind it, which makes the test depend
        // on which other tests ran first in the same JVM.
        var current = topology.revision(WORLD.toString(), new BorderBandIndex.Chunk(member.x(), member.z()));
        assertNotNull(current, "the topology must hold a revision for the member this test moves ahead of it");
        ahead.put(member, new MemberSample(new Revision(current.generation(), current.version() + 1), false));
        var uncorroborated = new Sample(plain.tick(), plain.unit(), ahead, plain.ownerPositions(),
            plain.candidates(), plain.caughtUpSessions(), plain.awaySessions());
        var eligibility = new ClaimEligibility(topology, ledger, new ClaimArbiter(4, 12),
            ClaimEligibilityTest::claiming);
        eligibility.remember(List.of(new Won(won.offer(), uncorroborated)));

        var refusal = eligibility.refusal(won.offer());
        assertNotNull(refusal, "a member the topology cannot corroborate must refuse the handover");
        assertTrue(refusal.startsWith("member ") && refusal.endsWith(" no longer rechecks"),
            "the refusal names the member it could not corroborate rather than a destination or an occupied pin: "
                + refusal);
        // Which member the recheck reaches first depends on the component's chunk order, so the test does not pin the
        // coordinates: it pins that the named member is one of the unit's own.
        var named = refusal.substring("member ".length(), refusal.length() - " no longer rechecks".length());
        assertTrue(plain.unit().chunks().stream().anyMatch(chunk -> named.equals(chunk.x() + "," + chunk.z())),
            "the member the refusal names is not one of the unit's: " + named);
    }

    private static Sample sample() {
        var revision = new Revision(0, 1);
        return new Sample(100, UNIT, Map.of(A, new MemberSample(revision, false), B, new MemberSample(revision, false)),
            Map.of(SESSION, new Position(WORLD, 8, 8)),
            List.of(new Claimant(SESSION, UUID.randomUUID(), new Position(WORLD, 8, 8), 8, true, true)),
            Set.of(SESSION));
    }

    /** The same facts, but with the destination session still a candidate, so the later clauses are reached. */
    private static Facts factsWithSession(boolean occupied) {
        return new Facts() {
            @Override
            public List<Claimant> candidates() {
                return List.of(new Claimant(SESSION, PLAYER, NEAR, 8, true, true));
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
                return NEAR;
            }
        };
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

    @Test
    void theOccupiedReleaseReportsTheDistanceItMeasured() {
        var ledger = new OwnershipLedger(100);
        var old = new SubServer(UUID.fromString("00000000-0000-0000-0000-0000000000cc"));
        var incoming = new SubServer(UUID.fromString("00000000-0000-0000-0000-0000000000dd"));
        var transfer = ledger.offer(UNIT, RealServer.INSTANCE, old, 100).orElseThrow();
        var boundary = new OwnershipLedger.Boundary(Map.of(A, new Frontier(100, 1), B, new Frontier(100, 1)));
        var finalBoundary = new OwnershipLedger.Boundary(Map.of(A, new Frontier(102, 2), B, new Frontier(102, 2)));
        var stopped = new OwnershipLedger.FinalState(Map.of(A, 101L, B, 101L), finalBoundary,
            UUID.fromString("00000000-0000-0000-0000-0000000000ee"));
        assertTrue(ledger.ready(transfer, old, boundary, 100));
        assertTrue(ledger.requestStop(transfer, true, 100));
        assertTrue(ledger.sourceStopped(transfer, RealServer.INSTANCE, stopped, 101));
        assertTrue(ledger.destinationInstalled(transfer, old, stopped, 102).isPresent());
        assertTrue(ledger.offer(UNIT, old, incoming, 103).isPresent());
        var eligibility = new ClaimEligibility(emptyTopology, ledger, new ClaimArbiter(4, 12), () -> null);
        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = CapturedLog.attach("CoWorldServer")) {
            assertTrue(eligibility.occupiedMembersReleased(UNIT, occupied(new Position(WORLD, 14 * 16 + 8, 8))));

            assertEquals(java.util.List.of("INFO [ownership] occupied release distance=14 threshold=12 members=2"),
                capture.lines().stream().map(Object::toString).toList(),
                "the release did not report the distance it measured: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }
}
