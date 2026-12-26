package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.OwnerLookup;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerAuthorityTrackerTest {
    private static final Position SOURCE = new Position("world", 15, -16);
    private static final Position DESTINATION = new Position("world", 16, -16);
    private static final OwnerLookup<String> OWNERS = (dimension, x, z) ->
            new Assignment<>(dimension.equals("other world") || x > 0 ? "destination" : "source", 1);

    @Test
    void turnAwayCancelsUnusedStandbyWithoutChangingAuthority() {
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        var prepare = tracker.updateStandby(SOURCE, 0.5, 0);
        var repeat = tracker.updateStandby(SOURCE, 0.5, 0);

        var turn = tracker.updateStandby(SOURCE, -0.5, 0);

        assertEquals("destination", prepare.start());
        assertNull(repeat.start());
        assertEquals("destination", turn.cancel());
        assertNull(turn.start());
        assertEquals("source", tracker.owner());
    }

    @Test
    void sourceAloneOwnsTheCompleteCrossingTickEvenWithStandby() {
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        tracker.updateStandby(SOURCE, 0.5, 0);
        assertEquals("source", tracker.tryBeginTick(10).simulator());
        assertNull(tracker.tryBeginTick(10).simulator());
        assertThrows(IllegalStateException.class,
                () -> tracker.completeTick("destination", 10, DESTINATION, false));

        var completion = tracker.completeTick("source", 10, DESTINATION, false);

        assertNull(completion.cancelStandby());
        assertEquals(10, completion.transfer().completedTick());
        assertEquals("source", tracker.owner());
        assertNull(tracker.tryBeginTick(10).simulator());
        assertNull(tracker.tryBeginTick(11).simulator());
    }

    @Test
    void lateCrossingStartsNextTickOnlyAfterDestinationAttestsFinalInstall() {
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        tracker.tryBeginTick(10);
        var transfer = tracker.completeTick("source", 10, DESTINATION, false).transfer();
        assertFalse(tracker.confirmFinalInstall("source", transfer));
        assertNull(tracker.tryBeginTick(11).simulator());
        assertTrue(tracker.confirmFinalInstall("destination", transfer));
        assertFalse(tracker.confirmFinalInstall("destination", transfer));
        assertNull(tracker.tryBeginTick(12).simulator());
        assertEquals("source", tracker.owner());

        String next = tracker.tryBeginTick(11).simulator();

        assertEquals("destination", next);
        assertEquals("destination", tracker.owner());
        assertNull(tracker.tryBeginTick(11).simulator());
    }

    @Test
    void identicalLookingAttestationFromAnotherTrackerDoesNotReleaseBarrier() {
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        var other = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        tracker.tryBeginTick(10);
        other.tryBeginTick(10);
        tracker.completeTick("source", 10, DESTINATION, false);
        var otherTransfer = other.completeTick("source", 10, DESTINATION, false).transfer();

        assertFalse(tracker.confirmFinalInstall("destination", otherTransfer));
        assertNull(tracker.tryBeginTick(11).simulator());
    }

    @Test
    void crossDimensionTeleportCancelsStandbyAndWaitsForFullInstall() {
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        tracker.updateStandby(SOURCE, 0.5, 0);
        tracker.tryBeginTick(10);
        var landing = new Position("other world", 15, -16);

        var completion = tracker.completeTick("source", 10, landing, true);

        assertEquals("destination", completion.cancelStandby());
        assertEquals(landing, completion.transfer().position());
        assertTrue(completion.transfer().teleport());
        assertNull(tracker.tryBeginTick(11).simulator());
        assertTrue(tracker.confirmFinalInstall("destination", completion.transfer()));
        assertEquals("destination", tracker.tryBeginTick(11).simulator());
        assertEquals("destination", OWNERS.assignmentAt(landing.dimension(), landing.chunkX(), landing.chunkZ()).owner());
        assertEquals("source", OWNERS.assignmentAt(SOURCE.dimension(), SOURCE.chunkX(), SOURCE.chunkZ()).owner());
    }

    @Test
    void actualCrossingToAnUnpreparedOwnerCancelsTheWrongStandby() {
        OwnerLookup<String> owners = (dimension, x, z) -> z < -1 ? new Assignment<>("third owner", 1) : OWNERS.assignmentAt(dimension, x, z);
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, owners);
        tracker.updateStandby(SOURCE, 0.5, 0);
        tracker.tryBeginTick(10);

        var completion = tracker.completeTick("source", 10, new Position("world", 15, -17), false);

        assertEquals("destination", completion.cancelStandby());
        assertEquals("third owner", completion.transfer().destination());
        assertNull(tracker.tryBeginTick(11).simulator());
    }

    @Test
    void ownershipChangeDuringPendingInstallReplacesTransferWithoutGrantingATick() {
        var owner = new AtomicReference<>("destination");
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40,
                (dimension, x, z) -> new Assignment<>(x > 0 ? owner.get() : "source", 1));
        tracker.updateStandby(SOURCE, 1, 0);
        tracker.tryBeginTick(10);
        var first = tracker.completeTick("source", 10, DESTINATION, false).transfer();
        owner.set("new destination");

        var blocked = tracker.tryBeginTick(11);

        assertNull(blocked.simulator());
        assertEquals("destination", blocked.cancelStandby());
        assertEquals("new destination", blocked.transfer().destination());
        assertEquals(10, blocked.transfer().completedTick());
        assertFalse(tracker.confirmFinalInstall("destination", first));
        assertTrue(tracker.confirmFinalInstall("new destination", blocked.transfer()));
        assertEquals("new destination", tracker.tryBeginTick(11).simulator());
    }

    @Test
    void installedDestinationCannotClaimNextTickAfterItLosesTheChunk() {
        var owner = new AtomicReference<>("destination");
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40,
                (dimension, x, z) -> new Assignment<>(x > 0 ? owner.get() : "source", 1));
        tracker.tryBeginTick(10);
        var first = tracker.completeTick("source", 10, DESTINATION, false).transfer();
        assertTrue(tracker.confirmFinalInstall("destination", first));
        owner.set("new destination");

        var blocked = tracker.tryBeginTick(11);

        assertNull(blocked.simulator());
        assertEquals("new destination", blocked.transfer().destination());
        assertEquals("source", tracker.owner());
    }

    @Test
    void reassigningAnOccupiedChunkBeforeNextTickRequiresAFullInstallEvenWithoutMovement() {
        var owner = new AtomicReference<>("source");
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, (dimension, x, z) -> new Assignment<>(owner.get(), 1));
        tracker.tryBeginTick(10);
        assertNull(tracker.completeTick("source", 10, SOURCE, false).transfer());
        owner.set("destination");

        var blocked = tracker.tryBeginTick(11);

        assertNull(blocked.simulator());
        assertEquals(10, blocked.transfer().completedTick());
        assertTrue(tracker.confirmFinalInstall("destination", blocked.transfer()));
        assertEquals("destination", tracker.tryBeginTick(11).simulator());
    }

    @Test
    void sameDestinationWithNewGenerationRequiresAFreshInstall() {
        var assignment = new AtomicReference<>(new Assignment<>("destination", 1));
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40,
                (dimension, x, z) -> x > 0 ? assignment.get() : new Assignment<>("source", 1));
        tracker.tryBeginTick(10);
        var first = tracker.completeTick("source", 10, DESTINATION, false).transfer();
        assertTrue(tracker.confirmFinalInstall("destination", first));
        assignment.set(new Assignment<>("destination", 3));

        var blocked = tracker.tryBeginTick(11);

        assertNull(blocked.simulator());
        assertEquals(3, blocked.transfer().destinationGeneration());
        assertFalse(tracker.confirmFinalInstall("destination", first));
        assertTrue(tracker.confirmFinalInstall("destination", blocked.transfer()));
        assertEquals("destination", tracker.tryBeginTick(11).simulator());
    }

    @Test
    void sameOwnerTeleportDoesNotCancelFreshStandbyFromTheLandingPosition() {
        var departure = new Position("world", 0, -16);
        var tracker = new PlayerAuthorityTracker<>("source", departure, 10, 40, OWNERS);
        tracker.updateStandby(departure, 0.5, 0);
        tracker.tryBeginTick(10);
        var completion = tracker.completeTick("source", 10, SOURCE, true);
        var fresh = tracker.updateStandby(SOURCE, 0.5, 0);

        var next = tracker.tryBeginTick(11);

        assertEquals("destination", completion.cancelStandby());
        assertEquals("destination", fresh.start());
        assertEquals("source", next.simulator());
        assertNull(next.cancelStandby());
    }

    @Test
    void sameOwnerTeleportDoesNotNeedAnInstall() {
        var tracker = new PlayerAuthorityTracker<>("source", SOURCE, 10, 40, OWNERS);
        tracker.tryBeginTick(10);

        var completion = tracker.completeTick("source", 10, new Position("world", -160, -16), true);

        assertNull(completion.transfer());
        assertEquals("source", tracker.tryBeginTick(11).simulator());
    }
}
