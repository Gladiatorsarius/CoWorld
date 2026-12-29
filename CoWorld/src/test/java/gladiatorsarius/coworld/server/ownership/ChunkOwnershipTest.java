package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkOwnershipTest {
    private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos WEST = new ChunkPos(-1, 3);
    private static final ChunkPos EAST = new ChunkPos(0, 3);
    private static final ChunkPos OUTSIDE = new ChunkPos(1, 3);
    private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final Boundary READY = new Boundary(Map.of(WEST, new Frontier(30, 11), EAST, new Frontier(30, 20)));
    private static final FinalState FINAL = new FinalState(Map.of(WEST, 34L, EAST, 34L),
            new Boundary(Map.of(WEST, new Frontier(35, 14), EAST, new Frontier(35, 20))), new UUID(0, 3));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final ChunkOwnership ownership = new ChunkOwnership(ledger);

    @Test
    void anUnownedChunkBelongsToTheRealServer() {
        assertTrue(ownership.realServerOwned(OVERWORLD, WEST));
        assertFalse(ownership.subServerOwned(OVERWORLD, WEST));
    }

    @Test
    void aCommittedSubServerOwnsItsChunksAndTheRealServerDoesNot() {
        commitTo(ALICE);

        assertTrue(ownership.subServerOwned(OVERWORLD, WEST));
        assertTrue(ownership.subServerOwned(OVERWORLD, EAST));
        assertFalse(ownership.realServerOwned(OVERWORLD, WEST));
        assertTrue(ownership.realServerOwned(OVERWORLD, OUTSIDE));
    }

    @Test
    void aBoundaryInsideOneOwnerCrossesNoOwners() {
        commitTo(ALICE);

        assertFalse(ownership.crossesOwners(OVERWORLD, WEST, EAST));
    }

    @Test
    void aBoundaryBetweenTwoOwnersCrossesOwners() {
        commitTo(ALICE);

        assertTrue(ownership.crossesOwners(OVERWORLD, EAST, OUTSIDE));
    }

    @Test
    void aPreparedTransferLeavesTheCommittedOwnerInPlace() {
        ledger.offer(UNIT, RealServer.INSTANCE, ALICE, 100).orElseThrow();

        assertTrue(ownership.realServerOwned(OVERWORLD, WEST));
        assertFalse(ownership.subServerOwned(OVERWORLD, WEST));
    }

    private void commitTo(SubServer destination) {
        var offer = ledger.offer(UNIT, RealServer.INSTANCE, destination, 100).orElseThrow();
        assertTrue(ledger.ready(offer, destination, READY, 100));
        assertTrue(ledger.requestStop(offer, true, 100));
        assertTrue(ledger.sourceStopped(offer, RealServer.INSTANCE, FINAL, 101));
        assertTrue(ledger.destinationInstalled(offer, destination, FINAL, 102).isPresent());
    }
}
