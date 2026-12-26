package gladiatorsarius.coworld.server.ownership;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationReadinessTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final ChunkPos C = new ChunkPos(2, 0);
    private static final ChunkPos LOCAL = new ChunkPos(3, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(A, B, C, LOCAL));
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private static final History FIRST = new History(WORLD.toString(), new UUID(0, 1));
    private static final History SECOND = new History(WORLD.toString(), new UUID(0, 2));
    private static final Map<History, HistoryBoundary> ALICE_READY = Map.of(
            FIRST, history(1, 12, A, 5), SECOND, history(2, 21, B, 9));
    private static final Map<History, HistoryBoundary> BOB_READY = Map.of(FIRST, history(1, 7, C, 5));

    @Test
    void needsEverySourceAndKeepsSeparateHistoriesAndLocalMembers() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var before = ledger.view(UNIT, 30);

        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(tracker.prepared().isEmpty());
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));

        var prepared = tracker.prepared().orElseThrow();
        assertEquals(UNIT, prepared.unit());
        assertEquals(Map.of(ALICE, ALICE_READY, BOB, BOB_READY), prepared.remote());
        assertEquals(Map.of(LOCAL, 2L), prepared.local());
        assertEquals(before, ledger.view(UNIT, 30));
    }

    @Test
    void bindsOneTrackerOnlyForItsOwnLedger() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var foreign = reserve(populatedLedger());
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();

        assertSame(tracker, ledger.bindConsolidationReadiness(hold).orElseThrow());
        assertTrue(ledger.bindConsolidationReadiness(foreign).isEmpty());
        assertFalse(ledger.retireConsolidation(foreign));
        assertSame(tracker, ledger.bindConsolidationReadiness(hold).orElseThrow());
    }

    @Test
    void retirementInvalidatesEscapedTrackersAndReplacementStartsEmpty() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();

        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
        assertTrue(ledger.retireConsolidation(hold));

        assertTrue(tracker.prepared().isEmpty());
        assertFalse(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(ledger.bindConsolidationReadiness(hold).isEmpty());
        var replacement = reserve(ledger);
        var next = ledger.bindConsolidationReadiness(replacement).orElseThrow();
        assertFalse(ledger.retireConsolidation(hold));
        assertFalse(next.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(next.prepared().isEmpty());
        assertTrue(next.recordPrepared(receipt(replacement, ALICE, ALICE_READY)));
    }

    @Test
    void acceptsOnlyTheSameReceiptAsARetry() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var accepted = receipt(hold, ALICE, ALICE_READY);

        assertTrue(tracker.recordPrepared(accepted));
        assertTrue(tracker.recordPrepared(accepted));
        assertFalse(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
        assertTrue(tracker.recordPrepared(accepted));
        assertEquals(ALICE_READY, tracker.prepared().orElseThrow().remote().get(ALICE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"tick", "version", "history", "hold", "source", "alias"})
    void rejectsAnAppliedObservationThatDoesNotIndependentlyMatch(String mismatch) {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var source = new Observation(hold, BOB, BOB_READY);
        var applied = mismatchedApplied(mismatch, hold, source);

        assertFalse(tracker.recordPrepared(new Receipt(source, applied)));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
    }

    private static Observation mismatchedApplied(String mismatch, ConsolidationHold hold, Observation source) {
        return switch (mismatch) {
            case "tick" -> new Observation(hold, BOB, Map.of(FIRST, history(1, 8, C, 5)));
            case "version" -> new Observation(hold, BOB, Map.of(FIRST, history(1, 7, C, 6)));
            case "history" -> new Observation(hold, BOB, Map.of(SECOND, history(1, 7, C, 5)));
            case "hold" -> new Observation(reserve(populatedLedger()), BOB, BOB_READY);
            case "source" -> new Observation(hold, ALICE, BOB_READY);
            case "alias" -> source;
            default -> throw new AssertionError(mismatch);
        };
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "duplicate", "foreignMember", "local", "dimension", "generation", "empty", "session"})
    void rejectsInvalidSourceBundleWithoutConsumingItsSlot(String invalid) {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var invalidBundle = invalidBundle(invalid, hold);

        assertFalse(tracker.recordPrepared(invalidBundle));
        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
        assertTrue(tracker.prepared().isPresent());
    }

    private static Receipt invalidBundle(String invalid, ConsolidationHold hold) {
        var histories = switch (invalid) {
            case "missing" -> Map.of(FIRST, history(1, 12, A, 5));
            case "duplicate" -> Map.of(FIRST, history(1, 12, A, 5), SECOND, history(2, 21, B, 9),
                    new History(WORLD.toString(), new UUID(0, 3)), history(1, 13, A, 5));
            case "foreignMember" -> Map.of(FIRST, history(1, 12, A, 5),
                    SECOND, new HistoryBoundary(2, 21, Map.of(B, 9L, C, 5L)));
            case "local" -> Map.of(FIRST, history(1, 12, A, 5),
                    SECOND, new HistoryBoundary(2, 21, Map.of(B, 9L, LOCAL, 2L)));
            case "dimension" -> Map.of(new History("minecraft:the_nether", FIRST.id()), history(1, 12, A, 5),
                    SECOND, history(2, 21, B, 9));
            case "generation" -> Map.of(FIRST, history(2, 12, A, 5), SECOND, history(2, 21, B, 9));
            case "empty" -> Map.of(FIRST, ALICE_READY.get(FIRST), SECOND, ALICE_READY.get(SECOND),
                    new History(WORLD.toString(), new UUID(0, 3)), new HistoryBoundary(1, 30, Map.of()));
            case "session" -> ALICE_READY;
            default -> throw new AssertionError(invalid);
        };
        return receipt(hold, "session".equals(invalid) ? BOB : ALICE, histories);
    }

    @ParameterizedTest
    @CsvSource({"5, 6, false", "6, 4, false", "6, 6, false", "7, 4, false", "6, 5, true", "7, 5, true", "7, 6, true"})
    void respectsCommittedTickAndVersionFloor(long tick, long version, boolean accepted) {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var evidence = receipt(hold, BOB, Map.of(FIRST, history(1, tick, C, version)));

        assertEquals(accepted, tracker.recordPrepared(evidence));
    }

    @Test
    void cannotReportVacuousReadinessOnAnAllLocalHold() {
        var ledger = new OwnershipLedger(10);
        var local = new TransferUnit(WORLD, Set.of(LOCAL));
        var hold = ledger.reserveConsolidation(local, Map.of(LOCAL, new Ownership(INSTANCE, 0))).orElseThrow();

        assertTrue(ledger.bindConsolidationReadiness(hold).orElseThrow().prepared().isEmpty());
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
