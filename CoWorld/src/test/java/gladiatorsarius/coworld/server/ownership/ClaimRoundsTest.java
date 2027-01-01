package gladiatorsarius.coworld.server.ownership;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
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
        // B is tracked, so the seam between them is unproven rather than the edge of the tracked region.
        topology.observe(DIMENSION, -64, 384, B);
        topology.accept(new Summary(DIMENSION, EAST, A, new Revision(0, 1), ID, -64, 320, Map.of()));

        assertTrue(rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of())).isEmpty());
        assertSame(INSTANCE, ledger.ownership(WORLD, A_POS).owner());
    }

    @Test
    void aSeamTowardAChunkThisServerOwnsButDoesNotTrackIsReportedAsUnreadable() {
        // A neighbour this server retired but still owns is not the region edge: no capture on this server can ever
        // produce its band, so the seam refuses and the round says which kind of refusal it is.
        var left = new Chunk(20, 20);
        var right = new Chunk(21, 20);
        topology.observe(DIMENSION, -64, 384, left);
        topology.observe(DIMENSION, -64, 384, right);
        topology.ownedElsewhere((dimension, chunk) -> chunk.equals(left));
        topology.retire(DIMENSION, left);

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            var offers = rounds.round(100, true, List.of(new Seed(WORLD, new ChunkPos(right.x(), right.z()))),
                facts(Set.of(SESSION), Map.of()));

            assertTrue(offers.isEmpty(), "an unreadable seam ranks nothing");
            var measure = rounds.measure();
            assertTrue(measure.unresolved() > 0, "the component is unresolved, got " + measure);
            assertTrue(measure.unresolvedOwned() > 0,
                "the refusal is one this server can never read, not a capture that has not happened yet: " + measure);
            var line = capture.lines().stream().map(Object::toString).toList().getFirst();
            assertTrue(line.contains("first_tracked=false") && line.contains("first_owned=true")
                    && line.contains("second_tracked=true"),
                "the line says the untracked side is the one this server owns: " + line);
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void aSeamTowardAnOwnedChunkOnTheOtherSideIsReportedToo() {
        // The same rule, with the untracked owner on the boundary's second side: the guard names both sides
        // separately, so a seam that is unreadable only on the second one must still be reported.
        var left = new Chunk(30, 30);
        var right = new Chunk(31, 30);
        topology.observe(DIMENSION, -64, 384, left);
        topology.observe(DIMENSION, -64, 384, right);
        topology.ownedElsewhere((dimension, chunk) -> chunk.equals(right));
        topology.retire(DIMENSION, right);

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            var offers = rounds.round(100, true, List.of(new Seed(WORLD, new ChunkPos(left.x(), left.z()))),
                facts(Set.of(SESSION), Map.of()));

            assertTrue(offers.isEmpty(), "an unreadable seam ranks nothing");
            assertTrue(rounds.measure().unresolvedOwned() > 0,
                "the refusal is one this server can never read: " + rounds.measure());
            var line = capture.lines().stream().map(Object::toString).toList().getFirst();
            assertTrue(line.contains("first_tracked=true") && line.contains("second_tracked=false")
                    && line.contains("second_owned=true"),
                "the line says the second side is the one this server owns and does not track: " + line);
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void oneRoundClosesTheTickUntilTheReservationsAreRebuiltForANewDimension() {
        resolveBothSides();
        var seeds = List.of(new Seed(WORLD, A_POS));
        var withOtherDimension = List.of(new Seed(WORLD, A_POS),
            new Seed(Identifier.withDefaultNamespace("the_nether"), A_POS));

        assertTrue(rounds.round(100, true, seeds, facts(Set.of(SESSION), Map.of())).isPresent(),
            "the first round of a tick reserves");
        assertTrue(rounds.round(100, true, seeds, facts(Set.of(SESSION), Map.of())).isEmpty(),
            "the tick stays closed while the reservations that closed it are still in hand, which is what keeps one"
                + " tick from reserving twice");
        assertTrue(rounds.round(100, true, withOtherDimension, facts(Set.of(SESSION), Map.of())).isPresent(),
            "a round that names a dimension the reservations were not built for rebuilds them, and a rebuilt"
                + " reservations object has not closed the tick yet");
    }

    @Test
    void theSeedListIsReusedWhileTheTrackedBoundariesHoldAndRebuiltWhenTheyChange() {
        resolveBothSides();

        var first = rounds.seeds(WORLD);
        assertFalse(first.isEmpty(), "a resolved topology has seeds");
        assertEquals(first.size(), new HashSet<>(first).size(),
            "a chunk appears once however many tracked boundaries join it");
        assertTrue(first.stream().allMatch(seed -> seed.dimension().equals(WORLD)));
        assertSame(first, rounds.seeds(WORLD),
            "an unchanged topology reads the list it built rather than rebuilding it");

        topology.observe(DIMENSION, -64, 384, new Chunk(1, -2));
        var rebuilt = rounds.seeds(WORLD);
        assertNotSame(first, rebuilt, "a topology that changed rebuilds the list");
        assertEquals(first.size() + 1, rebuilt.size(),
            "the chunk that started being tracked is one more seed, and only one");
    }

    @Test
    void aUnitThatWonNothingSaysWhyWithEveryFieldThatSaysWhereToLook() {
        resolveBothSides();

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(), Map.of()));
            var firstRound = capture.lines().stream().map(Object::toString).toList();
            rounds.round(101, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(), Map.of()));

            // The revision versions come from the shared topology clock and the unit's chunks come out of a set, so
            // the fields are asserted by presence rather than by a pinned whole line: a pinned version or chunk order
            // would only hold while no other test had advanced the clock or built the same set first.
            var lines = capture.lines().stream().map(Object::toString).toList();
            assertEquals(1, firstRound.size(),
                "the first round that won nothing writes the line, not the second: " + firstRound);
            assertEquals(1, lines.size(),
                "a second round on the same unit adds nothing: " + lines);
            var line = firstRound.getFirst();
            assertTrue(line.startsWith("INFO [ownership] claim unit unranked"
                    + " unit=TransferUnit[dimension=minecraft:overworld, chunks=[["),
                "the line names the unit: " + line);
            assertTrue(line.contains("chunks=2 nearest=0 radius=8 caught_up=false reserved=false"),
                "the line says the unit's size, the nearest candidate, the radius, that the session was not caught up"
                    + " and that no member is reserved: " + line);
            assertTrue(line.contains("owned=INSTANCE@0,INSTANCE@0"), "the line names each member's owner: " + line);
            assertTrue(line.contains("revisions=[") && line.contains("[-2, -2]@Revision[generation=")
                    && line.contains("[-1, -2]@Revision[generation="),
                "the line names each member's revision beside its chunk: " + line);
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void anUnprovenSeamIsReportedWithEveryFieldThatSaysWhereToLook() {
        // A seam no other test in this JVM reports: the "one line per boundary" memory is process-wide, so a test
        // that reuses another test's boundary sees nothing and would prove nothing.
        var left = new Chunk(10, 10);
        var right = new Chunk(11, 10);
        var seam = new Boundary(left, right);
        topology.observe(DIMENSION, -64, 384, left);
        topology.observe(DIMENSION, -64, 384, right);
        topology.accept(new Summary(DIMENSION, seam, left, new Revision(0, 1), ID, -64, 320, Map.of()));

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            var seed = new Seed(WORLD, new ChunkPos(left.x(), left.z()));
            var first = rounds.round(100, true, List.of(seed), facts(Set.of(SESSION), Map.of()));
            var second = rounds.round(101, true, List.of(seed), facts(Set.of(SESSION), Map.of()));

            assertTrue(first.isEmpty() && second.isEmpty(), "an unproven seam ranks nothing in either round");
            assertEquals(List.of("INFO [redstone] claim component unresolved dimension=minecraft:overworld"
                    + " status=MISSING boundary=Boundary[first=Chunk[x=10, z=10], second=Chunk[x=11, z=10]] chunks=1"
                    + " first_tracked=true first_summary=true first_owned=false"
                    + " second_tracked=true second_summary=false second_owned=false queued=0 visits=0"),
                capture.lines().stream().map(Object::toString).toList(),
                "an unproven seam is named with the side whose summary is missing, and a second round on the same "
                    + "seam adds nothing: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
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

    /** A dimension the topology holds no graph for cannot be sampled, and the counters have to say that. */
    @Test
    void aRoundInADimensionWithNoGraphSaysSo() {
        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()));

        assertTrue(offers.isEmpty(), "a dimension with no graph ranks nothing");
        var measure = rounds.measure();
        assertEquals(0, measure.units(), "no unit was sampled");
        assertEquals(1, measure.noGraph(), "the seed whose dimension has no graph is counted, got " + measure);
        assertFalse(measure.refused(), "the round was not refused, it had nothing to rank");
    }

    /**
     * The chain stopped with rounds that reserved nothing and no way to say why. A component the topology has not
     * resolved is a case the round cannot sample, and the counters have to name it.
     */
    @Test
    void aRoundOverAnUnresolvedComponentSaysWhyItSampledNothing() {
        observeBothSides();

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()));

        assertTrue(offers.isEmpty(), "an unresolved component ranks nothing");
        var measure = rounds.measure();
        assertEquals(0, measure.units(), "no unit was sampled");
        assertEquals(0, measure.noGraph(), "the dimension is tracked, so the graph exists");
        assertTrue(measure.unresolved() > 0, "the counter must name the unresolved component, got " + measure);
        assertEquals(0, measure.unresolvedOwned(),
            "both sides are tracked here, so the seam is a capture that has not happened yet, not one a unit owns: "
                + measure);
        assertFalse(measure.refused(), "the round was not refused, it had nothing to rank");
    }

    /**
     * A seam this server can never read is a different fault from a capture that has not happened yet: the
     * neighbour is untracked and a unit of this server owns it, so no capture here will ever settle it.
     */
    @Test
    void aRoundRefusedByASeamAUnitOwnsSaysTheSeamIsOwned() {
        topology.ownedElsewhere((dimension, chunk) -> chunk.equals(B));
        topology.observe(DIMENSION, -64, 384, A);

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()));

        assertTrue(offers.isEmpty(), "an unresolved component ranks nothing");
        var measure = rounds.measure();
        assertEquals(1, measure.unresolved(), "the component is unresolved, got " + measure);
        assertEquals(1, measure.unresolvedOwned(),
            "its seam is an owned, untracked neighbour, which this server cannot read, got " + measure);
    }

    /**
     * The offer is what lets a destination install a unit's chunks, so a session whose execution files are admitted
     * is rankable before its catch-up finishes. Readiness is still required before the stop and the commit, which is
     * why this only decides who may be offered, never who may take authority.
     */
    @Test
    void anAdmittedSessionIsOfferedAUnitBeforeItsCatchUpFinishes() {
        resolveBothSides();

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)),
            factsAdmitted(Set.of(), Set.of(SESSION)));

        assertEquals(1, offers.orElseThrow().size(),
            "an admitted destination is offered the unit, because the offer is what starts its catch-up");
        assertEquals(1, rounds.measure().readyCandidates(),
            "the counter names the sessions the round could offer to, which is one: admitted, not caught up");
    }

    /** A round that does reserve reports the unit, the ready candidate and the offer it made, in one place. */
    @Test
    void aReservedRoundReportsTheUnitAndTheCandidateItRanked() {
        resolveBothSides();

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()))
            .orElseThrow();

        assertEquals(1, offers.size(), "the caught-up claimant wins the component");
        var measure = rounds.measure();
        assertEquals(1, measure.units(), "one unit was sampled");
        assertEquals(1, measure.readyCandidates(), "the claimant the readiness answered for is counted");
        assertEquals(1, measure.offers(), "the offer the round reserved is counted");
        assertFalse(measure.refused(), "a reserved round was not refused");
        assertEquals(0, measure.noGraph() + measure.unresolved() + measure.noRevision(),
            "nothing was skipped, got " + measure);
        assertEquals(offers.getFirst().offer().unit().chunks().size(), measure.largest(),
            "the largest sampled unit is the one that was offered");
    }

    /**
     * A seam still queued for capture is a join this round has not seen, so the unit beside it waits for that band
     * instead of being ranked on a graph that is about to move. The counter has to name it, because a round that
     * reserves nothing has to say where it lost the unit. A round whose every unit is held back carries no claimable
     * unit, which is the same absent answer the round gives for a dimension it cannot sample.
     */
    @Test
    void aRoundHoldsBackTheUnitWhoseSeamIsStillQueued() {
        resolveBothSides();
        topology.noteQueued(DIMENSION, EAST);

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()));

        assertTrue(offers.isEmpty(), "a unit with a queued seam is not offered, got " + offers);
        var measure = rounds.measure();
        assertEquals(1, measure.pending(), "the held-back component is counted, got " + measure);
        assertEquals(0, measure.units(), "no unit was sampled, got " + measure);
        assertFalse(measure.refused(), "the round was not refused, it held the unit back: " + measure);
        assertSame(INSTANCE, ledger.ownership(WORLD, A_POS).owner(), "nothing was reserved");
    }

    /**
     * Once that seam is visited the same round offers the unit, so the hold is the queue and not a refusal: this is
     * the pair of rounds the chain needs, on the one topology that had a band in flight.
     */
    @Test
    void theSameRoundOffersTheUnitOnceTheQueuedSeamIsVisited() {
        resolveBothSides();
        topology.noteQueued(DIMENSION, EAST);
        rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()));

        topology.noteVisited(DIMENSION, EAST);
        var offers = rounds.round(101, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()))
            .orElseThrow();

        assertEquals(1, offers.size(), "the unit is offered as soon as its seam has been visited");
        assertEquals(0, rounds.measure().pending(), "nothing is held back any more");
    }

    /**
     * A queued seam somewhere else does not stop this round: only the components that touch it wait. This is what a
     * server whose capture queue never empties depends on, since every round then runs with thousands of boundaries
     * queued and the units beside the player still have to be offered.
     */
    @Test
    void aQueuedSeamBesideAnotherUnitDoesNotHoldThisOneBack() {
        resolveBothSides();
        var elsewhere = new Boundary(new Chunk(A.x() - 1, A.z() - 1), new Chunk(A.x() - 1, A.z()));
        topology.noteQueued(DIMENSION, elsewhere);

        var offers = rounds.round(100, true, List.of(new Seed(WORLD, A_POS)), facts(Set.of(SESSION), Map.of()))
            .orElseThrow();

        assertEquals(1, offers.size(), "a queued seam outside this unit holds nothing back");
        assertEquals(0, rounds.measure().pending(), "no component of this round was held back");
    }

    private void observeBothSides() {
        for (int x = A.x() - 1; x <= B.x() + 1; x++) {
            for (int z = A.z() - 1; z <= A.z() + 1; z++) {
                topology.observe(DIMENSION, -64, 384, new Chunk(x, z));
            }
        }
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
        return new FakeFacts(caughtUp, occupied, Set.of());
    }

    /** The same facts, with these sessions admitted even though their catch-up has not finished. */
    private static FakeFacts factsAdmitted(Set<UUID> caughtUp, Set<UUID> admitted) {
        return new FakeFacts(caughtUp, Map.of(), admitted);
    }

    private static final class FakeFacts implements Facts {
        private final Set<UUID> caughtUp;
        private final Map<ChunkPos, Boolean> occupied;
        private final Set<UUID> admitted;
        private boolean asked;

        FakeFacts(Set<UUID> caughtUp, Map<ChunkPos, Boolean> occupied) {
            this(caughtUp, occupied, Set.of());
        }

        FakeFacts(Set<UUID> caughtUp, Map<ChunkPos, Boolean> occupied, Set<UUID> admitted) {
            this.caughtUp = caughtUp;
            this.occupied = occupied;
            this.admitted = admitted;
        }

        @Override
        public boolean admitted(UUID sessionId) {
            return admitted.contains(sessionId);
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
