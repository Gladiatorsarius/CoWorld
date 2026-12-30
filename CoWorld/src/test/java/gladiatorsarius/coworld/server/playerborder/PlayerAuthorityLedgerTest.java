package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerAuthorityLedgerTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final Identifier OVERWORLD_ID = Identifier.withDefaultNamespace("overworld");
    private static final Position DEPARTURE = new Position(OVERWORLD, 0, 32);
    private static final Position LANDING = new Position(OVERWORLD, -0.5, 32);
    private static final ChunkPos WEST = new ChunkPos(-1, 2);
    private static final TransferUnit UNIT = new TransferUnit(OVERWORLD_ID, Set.of(WEST));
    private static final Owner SERVER = RealServer.INSTANCE;
    private static final Owner DESTINATION = new SubServer(new UUID(0, 1));
    private static final Owner INTERMEDIATE = new SubServer(new UUID(0, 2));

    private final OwnershipLedger ledger = new OwnershipLedger(30);
    private final LedgerOwnerLookup lookup = new LedgerOwnerLookup(ledger, Map.of(OVERWORLD, OVERWORLD_ID)::get);
    private final PlayerAuthorityTracker<Owner> tracker = new PlayerAuthorityTracker<>(SERVER, DEPARTURE, 10, 1, lookup);

    @Test
    void reservedLandingChunkDoesNotCreatePlayerTransfer() {
        ledger.offer(UNIT, SERVER, DESTINATION, 10).orElseThrow();
        assertEquals(SERVER, tracker.tryBeginTick(10).simulator());

        var completion = tracker.completeTick(SERVER, 10, LANDING, false);

        assertNull(completion.transfer());
    }

    @Test
    void stoppedLandingChunkDoesNotCreatePlayerTransferBeforeCommit() {
        var offer = ledger.offer(UNIT, SERVER, DESTINATION, 10).orElseThrow();
        stop(offer, 10);
        assertEquals(SERVER, tracker.tryBeginTick(10).simulator());

        var completion = tracker.completeTick(SERVER, 10, LANDING, false);

        assertNull(completion.transfer());
    }

    @Test
    void newerCommittedGenerationRequiresFreshPlayerInstallEvenForSameDestination() {
        commit(SERVER, DESTINATION, 10);
        assertEquals(SERVER, tracker.tryBeginTick(10).simulator());
        var original = tracker.completeTick(SERVER, 10, LANDING, false).transfer();
        assertEquals(DESTINATION, original.destination());
        assertEquals(1, original.destinationGeneration());
        assertTrue(tracker.confirmFinalInstall(DESTINATION, original));
        // Assume a non-routine exception such as required redstone consolidation.
        // The caller supplies eligibility; this test does not verify it.
        commit(DESTINATION, INTERMEDIATE, 20);
        commit(INTERMEDIATE, DESTINATION, 30);

        var blocked = tracker.tryBeginTick(11);

        assertNull(blocked.simulator());
        assertEquals(SERVER, tracker.owner());
        var replacement = blocked.transfer();
        assertEquals(DESTINATION, replacement.destination());
        assertEquals(3, replacement.destinationGeneration());
        assertEquals(10, replacement.completedTick());
        assertEquals(LANDING, replacement.position());
        assertFalse(tracker.confirmFinalInstall(DESTINATION, original));
        assertNull(tracker.tryBeginTick(11).simulator());
        assertTrue(tracker.confirmFinalInstall(DESTINATION, replacement));
        assertEquals(DESTINATION, tracker.tryBeginTick(11).simulator());
    }

    @Test
    void committedOwnerChangeBetweenTicksIsReadAgainAtTheChunkThePlayerNeverLeft() {
        // The tracker keeps the assignment it read while the ledger says nothing moved, so a commit between two ticks
        // has to reach the next grant even though the player is still in the chunk it read.
        assertEquals(SERVER, tracker.tryBeginTick(10).simulator());
        assertNull(tracker.completeTick(SERVER, 10, LANDING, false).transfer());
        assertEquals(SERVER, tracker.owner());

        commit(SERVER, DESTINATION, 20);

        var start = tracker.tryBeginTick(11);
        assertNull(start.simulator());
        assertEquals(DESTINATION, start.transfer().destination());
        assertEquals(1, start.transfer().destinationGeneration());
        assertEquals(LANDING, start.transfer().position());
        assertTrue(tracker.confirmFinalInstall(DESTINATION, start.transfer()));
        assertEquals(DESTINATION, tracker.tryBeginTick(11).simulator());
        assertEquals(DESTINATION, tracker.owner());
    }

    private void commit(Owner source, Owner destination, long tick) {
        var offer = ledger.offer(UNIT, source, destination, tick).orElseThrow();
        var stopped = stop(offer, tick);
        ledger.destinationInstalled(offer, destination, stopped, tick).orElseThrow();
    }

    private FinalState stop(Offer offer, long tick) {
        var ready = new Boundary(Map.of(WEST, new Frontier(tick, 0)));
        var stopped = new FinalState(Map.of(WEST, tick),
                new Boundary(Map.of(WEST, new Frontier(tick + 1, 0))), new UUID(1, tick));
        assertTrue(ledger.ready(offer, offer.destination(), ready, tick));
        assertTrue(ledger.requestStop(offer, true, tick));
        assertTrue(ledger.sourceStopped(offer, offer.source(), stopped, tick));
        return stopped;
    }
}
