package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.*;

/** How far a live hold gets without, and then with, everything the ledger needs to start an attempt. */
class ConsolidationCoordinatorTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final String DIMENSION = WORLD.toString();
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final UUID HISTORY_ID = new UUID(0, 11);
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final ConsolidationDriver driver = new ConsolidationDriver(ledger, 64);

    @Test
    void aHoldWhoseSourcesHaveNotReportedDoesNotBegin() {
        var hold = holdOfBoth();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.empty());

        assertTrue(coordinator.begin(hold, 6).isEmpty());
    }

    @Test
    void aHoldWhoseSourceHasNoAdmittedScopeDoesNotBegin() {
        var hold = holdOfBoth();
        prepared(hold);
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.empty());

        assertTrue(coordinator.begin(hold, 6).isEmpty());
    }

    @Test
    void aHoldWhoseSourcesAllReportAndHoldAScopeBegins() {
        var hold = holdOfBoth();
        prepared(hold);
        var cycles = new CompletedCycles(ALICE.sessionId(), 0,
                Map.of(new History(DIMENSION, HISTORY_ID), new Frontier(1, 2,
                        Map.of(new Chunk(DIMENSION, A.x(), A.z()), new Boundary(2, 0),
                                new Chunk(DIMENSION, B.x(), B.z()), new Boundary(2, 0)), Set.of())),
                Set.of(),
                Map.of(new Chunk(DIMENSION, A.x(), A.z()), 0L, new Chunk(DIMENSION, B.x(), B.z()), 0L),
                0, 100, 8, 1L << 24);
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles));

        var group = coordinator.begin(hold, 6);

        assertTrue(group.isPresent(), "the hold reached a group");
        assertEquals(1, group.get().sources().size());
    }

    @Test
    void everySourceIsOfferedItsOwnAttemptOnce() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();

        coordinator.expose(group, 6);
        coordinator.expose(group, 7);

        assertEquals(1, sent.size(), "the hold's one source is offered one attempt");
        var offer = assertInstanceOf(HandoverPackets.Offer.class, sent.getFirst());
        assertEquals(Set.of(A, B), offer.unit().chunks());
        assertEquals(HandoverPackets.OwnerRef.REAL_SERVER, offer.destination());
    }

    @Test
    void anOfferIsFoundOnlyByTheSessionDimensionChunkAndGenerationItWasMadeFor() {
        var hold = holdOfBoth();
        prepared(hold);
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        var generation = ledger.ownership(WORLD, A).generation();
        var elsewhere = new ChunkPos(9, 9);
        var otherDimension = Identifier.fromNamespaceAndPath("test", "other");

        assertTrue(coordinator.offerFor(ALICE.sessionId(), WORLD, A, generation, 6).isPresent(),
            "the offer this server exposed is found by the facts it was made for");
        assertTrue(coordinator.offerFor(null, WORLD, A, generation, 6).isEmpty(), "no session, no offer");
        assertTrue(coordinator.offerFor(ALICE.sessionId(), null, A, generation, 6).isEmpty(),
            "no dimension, no offer");
        assertTrue(coordinator.offerFor(ALICE.sessionId(), WORLD, null, generation, 6).isEmpty(), "no chunk, no offer");
        assertTrue(coordinator.offerFor(new UUID(0, 99), WORLD, A, generation, 6).isEmpty(),
            "another session is not the one this offer was made to");
        assertTrue(coordinator.offerFor(ALICE.sessionId(), otherDimension, A, generation, 6).isEmpty(),
            "another dimension is not the one this offer was made for");
        assertTrue(coordinator.offerFor(ALICE.sessionId(), WORLD, elsewhere, generation, 6).isEmpty(),
            "a chunk the unit does not hold is not this offer");
        assertTrue(coordinator.offerFor(ALICE.sessionId(), WORLD, A, generation + 1, 6).isEmpty(),
            "a generation the offer was not made at is not this offer");
    }

    @Test
    void aSourceThatHoldsItsAttemptIsRegistered() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();

        assertTrue(ledger.requestConsolidationStops(group, true, 6).isEmpty(),
            "no stop is requested before the source answers");

        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);

        assertTrue(ledger.requestConsolidationStops(group, true, 6).isPresent(),
            "the source's own answer is its registration");
    }

    @Test
    void aSourceThatLetsGoRetiresTheHold() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);

        assertTrue(coordinator.expire(hold, 20), "the hold's deadline passed");
        var abort = assertInstanceOf(HandoverPackets.Abort.class, sent.getLast());
        assertEquals(attemptId, abort.attemptId());

        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, false), 20);

        assertTrue(ledger.reserveConsolidation(new TransferUnit(WORLD, Set.of(A, B)),
                Map.of(A, new Ownership(ALICE, 1), B, new Ownership(ALICE, 1)), 21).isPresent(),
            "the released attempt gives its reservation back");
    }

    @Test
    void aStopRequestGoesOutOnceEverySourceHasRegistered() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();

        coordinator.requestStops(group, true, 6);
        assertTrue(sent.stream().noneMatch(payload -> payload instanceof HandoverPackets.Stop),
            "a source that has not registered is not asked to stop");

        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
        coordinator.requestStops(group, true, 6);
        var stop = assertInstanceOf(HandoverPackets.Stop.class, sent.getLast());
        assertEquals(attemptId, stop.attemptId());
        assertEquals(Set.of(A, B), stop.unit().chunks());

        int sentSoFar = sent.size();
        coordinator.requestStops(group, true, 7);
        assertEquals(sentSoFar, sent.size(), "the group is asked to stop once");
    }

    @Test
    void aSourceStopIsAnsweredHereAndAnUnknownAttemptIsNot() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
        coordinator.requestStops(group, true, 6);

        assertTrue(coordinator.handles(attemptId), "the exposed attempt is this server's");
        var marker = stopMarker(attemptId, group);
        assertTrue(coordinator.received(ALICE, marker, 7), "the stop is this server's to record");
        assertFalse(coordinator.received(ALICE, new HandoverPackets.FinalMarker(attemptId + 1, marker.state()), 7),
            "an attempt this server never exposed belongs to the handover book");
        assertFalse(coordinator.received(new SubServer(new UUID(0, 2)), marker, 7),
            "another source cannot answer for an attempt it does not hold");
    }

    @Test
    void aWholeConsolidationWritesOneLineForEachStepItTakes() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        assertFalse(coordinator.handles(1L), "an attempt id this server never exposed is not its own");

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            var group = coordinator.begin(hold, 6).orElseThrow();
            coordinator.expose(group, 6);
            long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
            assertTrue(coordinator.handles(attemptId), "the exposed attempt is this server's");
            coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
            coordinator.requestStops(group, true, 6);
            coordinator.received(ALICE, stopMarker(attemptId, group), 7);
            var offer = group.sources().get(ALICE).offer();
            coordinator.installed(offer, A, 8);
            coordinator.installed(offer, B, 8);

            var session = " session=" + ALICE.sessionId();
            assertEquals(List.of(
                    "INFO [redstone] consolidation began unit=2 sources=1 members=2",
                    "INFO [redstone] consolidation offered attempt=" + attemptId + session + " chunks=2",
                    "INFO [redstone] consolidation registered attempt=" + attemptId + session,
                    "INFO [redstone] consolidation stop requested attempt=" + attemptId + session + " chunks=2",
                    "INFO [redstone] consolidation stopped attempt=" + attemptId + session + " chunks=2",
                    "INFO [redstone] consolidation installed attempt=" + attemptId + session + " chunks=2",
                    "INFO [redstone] consolidation committed unit=2 generation="
                        + group.destination().generation()),
                capture.lines().stream().map(Object::toString).toList(),
                "a whole consolidation writes one line per step, in the order it took them: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void aSourceThatLetsGoAfterAnAbortRetiresItsAttempt() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
        coordinator.requestStops(group, true, 6);

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            assertTrue(coordinator.expire(hold, 40), "the hold's deadline passed");
            assertTrue(coordinator.handles(attemptId), "the aborted attempt is still this server's until it lets go");

            coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, false), 41);

            assertFalse(coordinator.handles(attemptId), "a source that lets go after an abort retires the attempt");
            assertEquals("INFO [redstone] consolidation released attempt=" + attemptId + " session="
                    + ALICE.sessionId(),
                capture.lines().stream().map(Object::toString).toList().getLast(),
                "the release says which attempt and which session: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void aHoldThatNeverBeganIsExpiredWhenTheLedgerSaysSo() {
        var hold = holdOfBoth();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.empty());

        assertTrue(coordinator.expire(hold, 100),
            "a hold with no attempt of its own is expired by the ledger's answer, and the coordinator reports it");
    }

    @Test
    void anInstallationSaysWhatItRecordedAndASecondOneIsRefused() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        var offer = group.sources().get(ALICE).offer();

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
            coordinator.requestStops(group, true, 6);
            coordinator.received(ALICE, stopMarker(attemptId, group), 7);
            assertTrue(coordinator.installed(offer, A, 8), "the first member is this attempt's");
            assertTrue(coordinator.installed(offer, B, 8), "the second member completes the unit");

            var installedLines = capture.lines().stream().map(Object::toString).toList();
            assertTrue(installedLines.contains("INFO [redstone] consolidation installed attempt=" + attemptId
                    + " session=" + ALICE.sessionId() + " chunks=2"),
                "the installation says which attempt, session and how many chunks: " + installedLines);

            // The unit is already the real server's, so a second installation of it has nothing left to record.
            assertTrue(coordinator.installed(offer, A, 9), "the offer is still this attempt's to answer for");
            assertTrue(capture.lines().stream().map(Object::toString).toList()
                    .contains("INFO [redstone] consolidation install refused attempt=" + attemptId + " session="
                        + ALICE.sessionId()),
                "a second installation is refused and says which: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void aStopIsRefusedUntilTheSourceWasAskedAndTheLinesSayWhichItWas() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        var marker = stopMarker(attemptId, group);

        assertFalse(coordinator.received(null, marker, 7), "no reporter, not this server's to act on");
        assertFalse(coordinator.received(ALICE, (HandoverPackets.FinalMarker) null, 7),
            "no marker, not this server's to act on");

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            // Nobody asked this source to stop yet, so the ledger refuses the state it reports.
            assertTrue(coordinator.received(ALICE, marker, 7),
                "a stop this server exposed is still this server's to answer, even when refused");
            assertEquals(List.of("INFO [redstone] consolidation stop refused attempt=" + attemptId
                    + " session=" + ALICE.sessionId()),
                capture.lines().stream().map(Object::toString).toList(),
                "the refusal says which attempt and which session: " + capture.lines());

            coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
            coordinator.requestStops(group, true, 6);
            assertTrue(coordinator.received(ALICE, marker, 7), "the stop that was asked for is recorded");

            var lines = capture.lines().stream().map(Object::toString).toList();
            assertEquals("INFO [redstone] consolidation stopped attempt=" + attemptId + " session="
                    + ALICE.sessionId() + " chunks=" + marker.state().boundary().chunks().size(),
                lines.getLast(), "the recorded stop says which attempt, session and how many chunks: " + lines);
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }
    }

    @Test
    void aSourceThatNeverHeldItsAttemptCannotReleaseIt() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, false), 6);

            assertTrue(coordinator.handles(attemptId),
                "a source that never held the attempt cannot release it by letting it go");
            assertEquals(List.of("INFO [redstone] consolidation release ignored attempt=" + attemptId
                    + " session=" + ALICE.sessionId()),
                capture.lines().stream().map(Object::toString).toList(),
                "the ignored release says which attempt and which session: " + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }

        assertEquals(1, sent.size(), "nothing is offered again and nothing is told to abort");
    }

    @Test
    void anExpiryBeforeTheDeadlineExpiresNothingAndAHoldWithoutAnAttemptIsTheLedgers() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));

        // A hold that never began an attempt is the ledger's to expire, and before its deadline it is not.
        assertFalse(coordinator.expire(hold, 6), "the hold's deadline has not passed");

        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        assertFalse(coordinator.expire(hold, 7), "an attempt whose deadline has not passed is not expired");
        assertTrue(sent.stream().noneMatch(HandoverPackets.Abort.class::isInstance),
            "and no source is told to abort");
    }

    @Test
    void anInstallOfAnOfferThisServerNeverExposedIsNotItsOwn() {
        var hold = holdOfBoth();
        prepared(hold);
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        var offer = group.sources().get(ALICE).offer();
        var elsewhere = ledger.offer(new TransferUnit(WORLD, Set.of(new ChunkPos(9, 9))), INSTANCE, ALICE, 6)
            .orElseThrow();

        assertFalse(coordinator.installed(null, A, 8), "no offer, no installation");
        assertFalse(coordinator.installed(offer, null, 8), "no chunk, no installation");
        assertFalse(coordinator.installed(elsewhere, new ChunkPos(9, 9), 8),
            "an offer this server never exposed is the handover book's, not this attempt's");
    }

    @Test
    void aMemberInstalledBeforeItsSourceReportsAStopWaitsForTheExpiry() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        var offer = group.sources().get(ALICE).offer();
        var offered = sent.size();

        assertTrue(coordinator.installed(offer, A, 8), "a member of the unit is this attempt's to record");
        assertTrue(coordinator.installed(offer, B, 8), "the last member completes the unit");

        assertEquals(offered, sent.size(),
            "without the state its source stopped at there is nothing the ledger can compare the installation"
                + " with, so nothing is committed and nothing is told");
        assertEquals(ALICE, ledger.ownership(WORLD, A).owner(),
            "the member is still the source's: nothing was committed");
    }

    @Test
    void aStoppedSourceInstallsAndTheGroupCommitsAsOneSet() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
        coordinator.requestStops(group, true, 6);
        assertTrue(coordinator.received(ALICE, stopMarker(attemptId, group), 7), "the stop is recorded");

        var offer = group.sources().get(ALICE).offer();
        assertTrue(coordinator.installed(offer, A, 8), "the first member is this attempt's");
        assertTrue(coordinator.installed(offer, B, 8), "the second member is this attempt's");

        var commit = assertInstanceOf(HandoverPackets.Commit.class, sent.getLast());
        assertEquals(offer.id(), commit.attemptId());
        assertEquals(HandoverPackets.OwnerRef.REAL_SERVER, commit.owner());
        var view = ledger.view(new TransferUnit(WORLD, Set.of(A, B)), 8).members();
        for (var member : view.values()) {
            assertEquals(INSTANCE, member.ownership().owner(), "every member of the set is the real server's");
            assertEquals(group.destination().generation(), member.ownership().generation(),
                "the whole set moved at one generation");
        }
    }

    @Test
    void anAbortCarriesTheStateASourceStoppedAt() {
        var hold = holdOfBoth();
        prepared(hold);
        var sent = new ArrayList<CustomPacketPayload>();
        var coordinator = new ConsolidationCoordinator(ledger, driver, session -> Optional.of(cycles()));
        coordinator.peers((source, payload) -> sent.add(payload));
        var group = coordinator.begin(hold, 6).orElseThrow();
        coordinator.expose(group, 6);
        long attemptId = ((HandoverPackets.Offer) sent.getFirst()).attemptId();
        coordinator.received(ALICE, new ConsolidationPackets.Attempt(attemptId, true), 6);
        coordinator.requestStops(group, true, 6);
        var marker = stopMarker(attemptId, group);
        assertTrue(coordinator.received(ALICE, marker, 7), "the stop is recorded");

        var wasDebug = gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled();
        gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
        try (var capture = gladiatorsarius.coworld.logcapture.CapturedLog.attach("CoWorldServer")) {
            assertTrue(coordinator.expire(hold, 40), "the hold's deadline passed");

            assertEquals(List.of("INFO [redstone] consolidation abort attempt=" + attemptId + " session="
                    + ALICE.sessionId() + " cancel_stop=true"),
                capture.lines().stream().map(Object::toString).toList(),
                "the abort says which attempt, which session and whether the source is asked to cancel its stop: "
                    + capture.lines());
        } finally {
            if (!wasDebug) gladiatorsarius.coworld.server.log.CoWorldLog.configure("info");
        }

        var abort = assertInstanceOf(HandoverPackets.Abort.class, sent.getLast());
        assertNotNull(abort.stopped(), "the abort resumes the source from the state it stopped at");
        assertEquals(marker.state().boundary().chunks().get(A), abort.stopped().boundary().chunks().get(A));
    }

    /**
     * The state a source stops at, built from the histories the group actually holds: one completed tick past the
     * history's own, at the version that history carries. Anything else is a state the ledger rightly refuses.
     */
    private HandoverPackets.FinalMarker stopMarker(long attemptId, ConsolidationAttempts.Group group) {
        var histories = group.sources().get(ALICE).histories();
        var ticks = new HashMap<ChunkPos, Long>();
        var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
        for (var frontier : histories.values()) {
            for (var chunk : frontier.chunks().entrySet()) {
                var pos = new ChunkPos(chunk.getKey().x(), chunk.getKey().z());
                ticks.put(pos, frontier.tick());
                boundary.put(pos, new HandoverPackets.Frontier(frontier.tick() + 1, chunk.getValue().version()));
            }
        }
        return new HandoverPackets.FinalMarker(attemptId, new HandoverPackets.FinalState(ticks,
            new HandoverPackets.Boundary(boundary), new UUID(0, 99)));
    }

    private CompletedCycles cycles() {
        return new CompletedCycles(ALICE.sessionId(), 0,
                Map.of(new History(DIMENSION, HISTORY_ID), new Frontier(1, 2,
                        Map.of(new Chunk(DIMENSION, A.x(), A.z()), new Boundary(2, 0),
                                new Chunk(DIMENSION, B.x(), B.z()), new Boundary(2, 0)), Set.of())),
                Set.of(),
                Map.of(new Chunk(DIMENSION, A.x(), A.z()), 0L, new Chunk(DIMENSION, B.x(), B.z()), 0L),
                0, 100, 8, 1L << 24);
    }

    private void prepared(ConsolidationHold hold) {
        var preparation = new ConsolidationPreparation(ledger);
        var observation = new ConsolidationPackets.Prepared(List.of(new ConsolidationPackets.History(WORLD,
                HISTORY_ID, 2, Map.of(A, 2L, B, 2L))));
        var applied = new CompletedCycles.InstalledScope(0,
                Map.of(new History(DIMENSION, HISTORY_ID), new Frontier(1, 2,
                        Map.of(new Chunk(DIMENSION, A.x(), A.z()), new Boundary(2, 0),
                                new Chunk(DIMENSION, B.x(), B.z()), new Boundary(2, 0)), Set.of())),
                Set.of());
        assertTrue(preparation.record(hold, ALICE, observation, applied, 6).isPresent());
    }

    private ConsolidationHold holdOfBoth() {
        offload(unit(A));
        offload(unit(B));
        var expected = Map.of(A, new Ownership(ALICE, 1), B, new Ownership(ALICE, 1));
        return ledger.reserveConsolidation(new TransferUnit(WORLD, Set.of(A, B)), expected, 5).orElseThrow();
    }

    private void offload(TransferUnit unit) {
        var offer = ledger.offer(unit, INSTANCE, ALICE, 1).orElseThrow();
        var ready = new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(chunk -> chunk, chunk -> 0L)),
                new OwnershipLedger.Boundary(unit.chunks().stream()
                        .collect(Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(1, 1)))),
                new UUID(0, offer.id()));
        assertTrue(ledger.ready(offer, ALICE, ready, 2));
        assertTrue(ledger.requestStop(offer, true, 3));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 4));
        ledger.destinationInstalled(offer, ALICE, stopped, 4).orElseThrow();
    }

    private static TransferUnit unit(ChunkPos chunk) {
        return new TransferUnit(WORLD, Set.of(chunk));
    }
}
