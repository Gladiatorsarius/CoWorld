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

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationStopProposalTest {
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
    void hasNoProposalUntilEverySourceIsPrepared() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();

        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(ledger.proposeConsolidationStop(hold).isEmpty());

        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
        assertTrue(ledger.proposeConsolidationStop(hold).isPresent());
    }

    @Test
    void proposesTheExactHoldAndItsWholeUnit() {
        var ledger = populatedLedger();
        var hold = prepared(ledger);

        var proposal = ledger.proposeConsolidationStop(hold).orElseThrow();

        assertSame(hold, proposal.hold());
        assertEquals(UNIT, proposal.roster().unit());
    }

    @Test
    void keepsEachSourceHistoryBoundarySeparate() {
        var ledger = populatedLedger();

        var remote = ledger.proposeConsolidationStop(prepared(ledger)).orElseThrow().roster().remote();

        assertEquals(Map.of(ALICE, ALICE_READY, BOB, BOB_READY), remote);
        assertEquals(12L, remote.get(ALICE).get(FIRST).completedTick());
        assertEquals(21L, remote.get(ALICE).get(SECOND).completedTick());
    }

    @Test
    void keepsLocalMembersOutOfTheRemoteSources() {
        var ledger = populatedLedger();

        var proposal = ledger.proposeConsolidationStop(prepared(ledger)).orElseThrow();

        assertEquals(Map.of(LOCAL, 2L), proposal.roster().local());
        assertEquals(Set.of(ALICE, BOB), proposal.roster().remote().keySet());
    }

    @Test
    void keepsTheProposalImmutableAgainstLaterCallerChanges() {
        var ledger = populatedLedger();
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        var versions = new HashMap<ChunkPos, Long>(Map.of(C, 5L));
        var histories = new HashMap<History, HistoryBoundary>();
        histories.put(FIRST, new HistoryBoundary(1, 7, versions));
        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(tracker.recordPrepared(new Receipt(new Observation(hold, BOB, histories),
                new Observation(hold, BOB, histories))));

        versions.put(C, 99L);
        histories.clear();

        var roster = ledger.proposeConsolidationStop(hold).orElseThrow().roster();
        assertEquals(Map.of(C, 5L), roster.remote().get(BOB).get(FIRST).versions());
        assertEquals(1, roster.remote().get(BOB).size());
    }

    @Test
    void refusesAHoldFromAnotherLedger() {
        var ledger = populatedLedger();
        prepared(ledger);
        var foreign = prepared(populatedLedger());

        assertTrue(ledger.proposeConsolidationStop(foreign).isEmpty());
    }

    @Test
    void hasNoProposalForAHoldWithoutABoundTracker() {
        var ledger = populatedLedger();

        assertTrue(ledger.proposeConsolidationStop(reserve(ledger)).isEmpty());
    }

    @Test
    void hasNoProposalForAnAllLocalHold() {
        var ledger = new OwnershipLedger(10);
        var local = new TransferUnit(WORLD, Set.of(LOCAL));
        var hold = ledger.reserveConsolidation(local, Map.of(LOCAL, new Ownership(INSTANCE, 0))).orElseThrow();
        ledger.bindConsolidationReadiness(hold).orElseThrow();

        assertTrue(ledger.proposeConsolidationStop(hold).isEmpty());
    }

    @Test
    void hasNoProposalAfterNormalRetirement() {
        var ledger = populatedLedger();
        var hold = prepared(ledger);
        assertTrue(ledger.proposeConsolidationStop(hold).isPresent());

        assertTrue(ledger.retireConsolidation(hold));

        assertTrue(ledger.proposeConsolidationStop(hold).isEmpty());
    }

    @Test
    void aReplacementHoldNeedsItsOwnPreparation() {
        var ledger = populatedLedger();
        var hold = prepared(ledger);
        assertTrue(ledger.retireConsolidation(hold));

        var replacement = reserve(ledger);
        assertTrue(ledger.proposeConsolidationStop(hold).isEmpty());
        assertTrue(ledger.proposeConsolidationStop(replacement).isEmpty());
        assertTrue(ledger.bindConsolidationReadiness(replacement).orElseThrow()
                .recordPrepared(receipt(replacement, ALICE, ALICE_READY)));
        assertTrue(ledger.proposeConsolidationStop(replacement).isEmpty());
    }

    private static HistoryBoundary history(long generation, long tick, ChunkPos member, long version) {
        return new HistoryBoundary(generation, tick, Map.of(member, version));
    }

    private static Receipt receipt(ConsolidationHold hold, SubServer owner, Map<History, HistoryBoundary> histories) {
        return new Receipt(new Observation(hold, owner, histories), new Observation(hold, owner, histories));
    }

    private static ConsolidationHold prepared(OwnershipLedger ledger) {
        var hold = reserve(ledger);
        var tracker = ledger.bindConsolidationReadiness(hold).orElseThrow();
        assertTrue(tracker.recordPrepared(receipt(hold, ALICE, ALICE_READY)));
        assertTrue(tracker.recordPrepared(receipt(hold, BOB, BOB_READY)));
        return hold;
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
