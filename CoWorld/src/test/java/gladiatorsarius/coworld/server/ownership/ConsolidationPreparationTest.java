package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.*;

/** The preparation evidence a source's observation becomes, and the receipt the real server answers it with. */
class ConsolidationPreparationTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final String DIMENSION = WORLD.toString();
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final UUID HISTORY_ID = new UUID(0, 11);
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @Test
    void aPreparedObservationBecomesTheReceiptForTheHold() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);

        var receipt = preparation.record(hold, ALICE, prepared(2, A, 2L, B, 2L), applied(2, 2), 6);

        assertEquals(java.util.Optional.of(new ConsolidationPackets.Applied(WORLD, Set.of(A, B), true)), receipt);
    }

    @Test
    void theSameObservationAgainIsAnsweredFromTheReceiptInHand() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);
        var observation = prepared(2, A, 2L, B, 2L);

        assertTrue(preparation.record(hold, ALICE, observation, applied(2, 2), 6).isPresent());
        // A lost receipt must not become a lost hold: the ledger refuses a second, different receipt.
        assertTrue(preparation.record(hold, ALICE, observation, applied(2, 2), 7).isPresent());
    }

    @Test
    void anObservationForAnotherSourceIsRefused() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);

        assertTrue(preparation.record(hold, BOB, prepared(2, A, 2L, B, 2L), applied(2, 2), 6).isEmpty());
    }

    @Test
    void anObservationThatLeavesOutAMemberIsRefused() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);

        assertTrue(preparation.record(hold, ALICE, prepared(2, A, 2L), applied(2, 2), 6).isEmpty());
    }

    @Test
    void aDestinationThatIsNotAtThatStateIsRefused() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);

        assertTrue(preparation.record(hold, ALICE, prepared(2, A, 2L, B, 2L), applied(3, 2), 6).isEmpty());
    }

    @Test
    void anObservationWithoutADestinationScopeIsRefused() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);

        assertTrue(preparation.record(hold, ALICE, prepared(2, A, 2L, B, 2L), null, 6).isEmpty());
        assertTrue(preparation.record(hold, ALICE, prepared(2, A, 2L, B, 2L), applied(2, 2), -1).isEmpty());
    }

    private ConsolidationHold holdOfBoth() {
        offload(unit(A), ALICE);
        offload(unit(B), ALICE);
        var expected = Map.of(A, new Ownership(ALICE, 1), B, new Ownership(ALICE, 1));
        return ledger.reserveConsolidation(new TransferUnit(WORLD, Set.of(A, B)), expected, 5).orElseThrow();
    }

    private static ConsolidationPackets.Prepared prepared(long tick, ChunkPos first, long firstVersion,
                                                          ChunkPos second, long secondVersion) {
        return new ConsolidationPackets.Prepared(List.of(new ConsolidationPackets.History(WORLD, HISTORY_ID, tick,
                Map.of(first, firstVersion, second, secondVersion))));
    }

    private static ConsolidationPackets.Prepared prepared(long tick, ChunkPos only, long version) {
        return new ConsolidationPackets.Prepared(List.of(
                new ConsolidationPackets.History(WORLD, HISTORY_ID, tick, Map.of(only, version))));
    }

    /** What the destination installed: the same history, at the tick and versions the source prepared. */
    private static CompletedCycles.InstalledScope applied(long tick, long version) {
        var chunks = Map.of(new Chunk(DIMENSION, A.x(), A.z()), new Boundary(version, 0),
                new Chunk(DIMENSION, B.x(), B.z()), new Boundary(version, 0));
        return new CompletedCycles.InstalledScope(0,
                Map.of(new History(DIMENSION, HISTORY_ID), new Frontier(1, tick, chunks, Set.of())), Set.of());
    }

    private void offload(TransferUnit unit, SubServer target) {
        var offer = ledger.offer(unit, INSTANCE, target, 1).orElseThrow();
        var ready = new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(0, 0))));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(chunk -> chunk, chunk -> 0L)),
                new OwnershipLedger.Boundary(unit.chunks().stream()
                        .collect(Collectors.toMap(chunk -> chunk, chunk -> new OwnershipLedger.Frontier(1, 1)))),
                new UUID(0, offer.id()));
        assertTrue(ledger.ready(offer, target, ready, 2));
        assertTrue(ledger.requestStop(offer, true, 3));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 4));
        ledger.destinationInstalled(offer, target, stopped, 4).orElseThrow();
    }

    private static TransferUnit unit(ChunkPos chunk) {
        return new TransferUnit(WORLD, Set.of(chunk));
    }

    @Test
    void tickZeroIsARealTickForAPreparation() {
        var hold = holdOfBoth();
        var preparation = new ConsolidationPreparation(ledger);

        var receipt = preparation.record(hold, ALICE, prepared(2, A, 2L, B, 2L), applied(2, 2), 0);

        assertTrue(receipt.isPresent(), "a preparation at tick zero was refused as if it were a negative tick");
    }
}
