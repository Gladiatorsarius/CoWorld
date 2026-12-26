package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.HistoryBoundary;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.Observation;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.Receipt;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Composes the real completed-cycle session with the hold-bound readiness tracker. This covers the
 * detached contract between them only, not native application, a live fixture or peer authentication.
 */
class ConsolidationReadinessCompositionTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final String DIMENSION = WORLD.toString();
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final ChunkPos C = new ChunkPos(2, 0);
    private static final ChunkPos LOCAL = new ChunkPos(3, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(A, B, C, LOCAL));
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private static final History FIRST = new History(DIMENSION, new UUID(0, 1));
    private static final History SECOND = new History(DIMENSION, new UUID(0, 2));
    private static final CompletedCycles.Chunk CHUNK_A = new CompletedCycles.Chunk(DIMENSION, 0, 0);
    private static final CompletedCycles.Chunk CHUNK_B = new CompletedCycles.Chunk(DIMENSION, 1, 0);
    private static final Map<History, HistoryBoundary> BOB_READY = Map.of(FIRST, history(1, 7, C, 5));

    @Test
    void uninstalledCandidateDoesNotCountAsAppliedPreparation() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var cycles = sourceSession();
        var header = advancedHeader();
        offerReadyCandidate(cycles, header);

        assertFalse(tracker.recordPrepared(new Receipt(
                new Observation(hold, ALICE, boundaries(header.frontiers())),
                new Observation(hold, ALICE, boundaries(cycles.installed())))));
        assertTrue(tracker.prepared().isEmpty());
    }

    @Test
    void matchesSeparatelyAttestedInstalledFrontierAfterNoteInstalled() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var cycles = sourceSession();
        var header = advancedHeader();
        var candidate = offerReadyCandidate(cycles, header);

        assertTrue(cycles.noteInstalled(candidate));
        assertTrue(tracker.recordPrepared(new Receipt(
                new Observation(hold, ALICE, boundaries(header.frontiers())),
                new Observation(hold, ALICE, boundaries(cycles.installed())))));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));

        var prepared = tracker.prepared().orElseThrow();
        assertEquals(UNIT, prepared.unit());
        assertEquals(Map.of(FIRST, history(1, 13, A, 6), SECOND, history(2, 22, B, 9)), prepared.remote().get(ALICE));
        assertEquals(Map.of(LOCAL, 2L), prepared.local());
    }

    @Test
    void noChangeTickStillNeedsExactBoundaryEvidence() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var cycles = sourceSession();
        assertTrue(cycles.noteInstalled(offerReadyCandidate(cycles, advancedHeader())));

        assertFalse(tracker.recordPrepared(receipt(hold, ALICE, Map.of(FIRST, history(1, 13, A, 6),
                SECOND, new HistoryBoundary(2, 22, Map.of())))));
        assertFalse(tracker.recordPrepared(new Receipt(
                new Observation(hold, ALICE, boundaries(cycles.installed())),
                new Observation(hold, ALICE, Map.of(FIRST, history(1, 13, A, 6), SECOND, history(2, 21, B, 9))))));
        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, boundaries(cycles.installed()))));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
        assertTrue(tracker.prepared().isPresent());
    }

    private static CompletedCycles sourceSession() {
        var baseline = Map.of(
                FIRST, new CompletedCycles.Frontier(1, 12,
                        Map.of(CHUNK_A, new CompletedCycles.Boundary(5, 3)), Set.of()),
                SECOND, new CompletedCycles.Frontier(2, 21,
                        Map.of(CHUNK_B, new CompletedCycles.Boundary(9, 4)), Set.of()));
        return new CompletedCycles(ALICE.sessionId(), 10, baseline, Set.of(),
                Map.of(CHUNK_A, 1L, CHUNK_B, 2L), 100, 600, 8, 4096);
    }

    private static CompletedCycles.Header advancedHeader() {
        return new CompletedCycles.Header(11, Map.of(
                FIRST, new CompletedCycles.Frontier(1, 13,
                        Map.of(CHUNK_A, new CompletedCycles.Boundary(6, 3)), Set.of()),
                SECOND, new CompletedCycles.Frontier(2, 22,
                        Map.of(CHUNK_B, new CompletedCycles.Boundary(9, 4)), Set.of())),
                Set.of(CHUNK_A), 64);
    }

    private static CompletedCycles.Candidate offerReadyCandidate(CompletedCycles cycles, CompletedCycles.Header header) {
        long sequence = header.sequence();
        assertEquals(CompletedCycles.Admission.ADVANCED, cycles.offerHeader(ALICE.sessionId(), header, 101));
        assertEquals(CompletedCycles.Admission.BUFFERED,
                cycles.offerRecord(ALICE.sessionId(), sequence, new CompletedCycles.Change(CHUNK_A, 1, 13, 5, new byte[] {1})));
        assertEquals(CompletedCycles.Admission.BUFFERED, cycles.offerFinalMarker(ALICE.sessionId(), sequence));
        return cycles.ready().orElseThrow();
    }

    private static Map<History, HistoryBoundary> boundaries(Map<History, CompletedCycles.Frontier> frontiers) {
        var boundaries = new HashMap<History, HistoryBoundary>();
        frontiers.forEach((history, frontier) -> {
            var versions = new HashMap<ChunkPos, Long>();
            frontier.chunks().forEach((chunk, boundary) -> versions.put(new ChunkPos(chunk.x(), chunk.z()), boundary.version()));
            boundaries.put(history, new HistoryBoundary(frontier.generation(), frontier.tick(), versions));
        });
        return boundaries;
    }

    private static HistoryBoundary history(long generation, long tick, ChunkPos member, long version) {
        return new HistoryBoundary(generation, tick, Map.of(member, version));
    }

    private static Receipt receipt(ConsolidationHold hold, SubServer owner, Map<History, HistoryBoundary> histories) {
        return new Receipt(new Observation(hold, owner, histories), new Observation(hold, owner, histories));
    }

    private static OwnershipLedger populatedLedger() {
        var ledger = new OwnershipLedger(10);
        transfer(ledger, A, INSTANCE, ALICE, 5, 0);
        transfer(ledger, B, INSTANCE, BOB, 5, 5);
        transfer(ledger, B, BOB, ALICE, 6, 10);
        transfer(ledger, C, INSTANCE, BOB, 5, 15);
        transfer(ledger, LOCAL, INSTANCE, BOB, 5, 20);
        transfer(ledger, LOCAL, BOB, INSTANCE, 6, 25);
        return ledger;
    }

    private static void transfer(OwnershipLedger ledger, ChunkPos chunk, Owner source, Owner destination,
                                 long completedTick, long serverTick) {
        var offer = ledger.offer(new TransferUnit(WORLD, Set.of(chunk)), source, destination, serverTick).orElseThrow();
        var finalState = new FinalState(Map.of(chunk, completedTick),
                new Boundary(Map.of(chunk, new Frontier(completedTick + 1, 5))), new UUID(0, serverTick));
        assertTrue(ledger.ready(offer, destination, new Boundary(Map.of(chunk, new Frontier(completedTick, 5))),
                serverTick + 1));
        assertTrue(ledger.requestStop(offer, true, serverTick + 2));
        assertTrue(ledger.sourceStopped(offer, source, finalState, serverTick + 3));
        assertTrue(ledger.destinationInstalled(offer, destination, finalState, serverTick + 4).isPresent());
    }

    private static ConsolidationHold reserve(OwnershipLedger ledger) {
        return ledger.reserveConsolidation(UNIT, Map.of(A, new Ownership(ALICE, 1), B, new Ownership(ALICE, 2),
                C, new Ownership(BOB, 1), LOCAL, new Ownership(INSTANCE, 2))).orElseThrow();
    }
}
