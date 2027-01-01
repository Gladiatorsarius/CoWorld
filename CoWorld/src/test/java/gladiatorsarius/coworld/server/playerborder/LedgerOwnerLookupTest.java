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
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.OwnerLookup;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LedgerOwnerLookupTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final Identifier OVERWORLD_ID = Identifier.withDefaultNamespace("overworld");
    private static final Identifier NETHER_ID = Identifier.withDefaultNamespace("the_nether");
    private static final ChunkPos WEST = new ChunkPos(-1, 2);
    private static final TransferUnit UNIT = new TransferUnit(OVERWORLD_ID, Set.of(WEST));
    private static final Owner SERVER = RealServer.INSTANCE;
    private static final Owner FIRST_SESSION = new SubServer(new UUID(0, 1));
    private static final Owner SECOND_SESSION = new SubServer(new UUID(0, 2));
    private static final Map<String, Identifier> DIMENSIONS = Map.of(OVERWORLD, OVERWORLD_ID, NETHER, NETHER_ID);

    private final OwnershipLedger ledger = new OwnershipLedger(30);
    private final OwnerLookup<Owner> lookup = new LedgerOwnerLookup(ledger, DIMENSIONS::get);

    @Test
    void untrackedChunkInKnownDimensionHasExplicitInitialServerAssignment() {
        assertEquals(new Assignment<>(SERVER, 0), lookup.assignmentAt(OVERWORLD, -1, 2));
    }

    @Test
    void aDimensionNameIsResolvedOnceAndRemembered() {
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        var counting = new LedgerOwnerLookup(ledger, name -> {
            calls.incrementAndGet();
            return DIMENSIONS.get(name);
        });

        assertEquals(new Assignment<>(SERVER, 0), counting.assignmentAt(OVERWORLD, -1, 2));
        assertEquals(new Assignment<>(SERVER, 0), counting.assignmentAt(OVERWORLD, -1, 2));

        assertEquals(1, calls.get(), "the dimension name was resolved again after the first time");
    }

    @Test
    void refusesUnknownAndInvalidDimensionsInsteadOfDefaultingToServer() {
        assertThrows(IllegalArgumentException.class, () -> lookup.assignmentAt("custom:unknown", -1, 2));
        assertThrows(IllegalArgumentException.class, () -> lookup.assignmentAt("not a dimension", -1, 2));
        assertThrows(IllegalArgumentException.class, () -> lookup.assignmentAt(null, -1, 2));
    }

    @Test
    void committedAssignmentIsScopedToExactDimensionAndChunk() {
        commit(SERVER, FIRST_SESSION, 10);

        assertEquals(new Assignment<>(FIRST_SESSION, 1), lookup.assignmentAt(OVERWORLD, -1, 2));
        assertEquals(new Assignment<>(SERVER, 0), lookup.assignmentAt(NETHER, -1, 2));
        assertEquals(new Assignment<>(SERVER, 0), lookup.assignmentAt(OVERWORLD, 0, 2));
        assertEquals(new Assignment<>(SERVER, 0), lookup.assignmentAt(OVERWORLD, -1, 1));
    }

    @Test
    void reservationAndStoppedSourceDoNotChangeAssignmentBeforeCommit() {
        commit(SERVER, FIRST_SESSION, 10);
        var offer = ledger.offer(UNIT, FIRST_SESSION, SECOND_SESSION, 20).orElseThrow();
        var reserved = lookup.assignmentAt(OVERWORLD, -1, 2);

        var stopped = stop(offer, 20);
        var awaitingInstall = lookup.assignmentAt(OVERWORLD, -1, 2);
        ledger.destinationInstalled(offer, SECOND_SESSION, stopped, 20).orElseThrow();
        var committed = lookup.assignmentAt(OVERWORLD, -1, 2);

        assertEquals(new Assignment<>(FIRST_SESSION, 1), reserved);
        assertEquals(new Assignment<>(FIRST_SESSION, 1), awaitingInstall);
        assertEquals(new Assignment<>(SECOND_SESSION, 2), committed);
    }

    @Test
    void handBackPreservesNewRealServerGeneration() {
        commit(SERVER, FIRST_SESSION, 10);
        commit(FIRST_SESSION, SERVER, 20);

        assertEquals(new Assignment<>(SERVER, 2), lookup.assignmentAt(OVERWORLD, -1, 2));
    }

    @Test
    void predictionUsesCommittedBorderInsteadOfReservation() {
        var position = new Position(OVERWORLD, 0.5, 32);
        var offer = ledger.offer(UNIT, SERVER, FIRST_SESSION, 10).orElseThrow();
        var predictedBefore = CrossingPredictor.destination(position, -1, 0, 1, SERVER, lookup);

        var stopped = stop(offer, 10);
        ledger.destinationInstalled(offer, FIRST_SESSION, stopped, 10).orElseThrow();
        var predictedAfter = CrossingPredictor.destination(position, -1, 0, 1, SERVER, lookup);

        assertNull(predictedBefore);
        assertEquals(FIRST_SESSION, predictedAfter);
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
