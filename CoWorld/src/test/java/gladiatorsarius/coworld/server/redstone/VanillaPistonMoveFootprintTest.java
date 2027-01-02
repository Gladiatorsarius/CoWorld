package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaPistonMoveFootprintTest {
    private static final Position BASE = new Position(-19, 3, -24);
    private static final Position HEAD = new Position(-18, 3, -24);
    private static final Position WEST = new Position(-17, 3, -24);
    private static final Position EAST = new Position(-16, 3, -24);
    private static final Boundary X = new Boundary(new Chunk(-2, -2), new Chunk(-1, -2));
    private static final Boundary WEST_Z = new Boundary(new Chunk(-2, -2), new Chunk(-2, -1));
    private static final Boundary EAST_Z = new Boundary(new Chunk(-1, -2), new Chunk(-1, -1));

    @Test
    void preservesNativeMoveOrderAndFindsEveryCornerBandAcrossNegativeX() {
        var carried = new Position(-17, 3, -17);
        var carriedDestination = new Position(-16, 3, -17);
        var stickyAttachment = new Move(carried, carriedDestination);
        var ordinaryBlock = new Move(WEST, EAST);
        var moves = List.of(stickyAttachment, ordinaryBlock);
        var coverage = Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, WEST, Status.RESOLVED,
                EAST, Status.RESOLVED, carried, Status.RESOLVED, carriedDestination, Status.RESOLVED);

        var result = preflight(BASE, HEAD, moves, List.of(), -64, 320, coverage);

        assertEquals(new Footprint(BASE, HEAD, moves, List.of(), Map.of(
                X, Set.of(HEAD, WEST, EAST, carried, carriedDestination),
                WEST_Z, Set.of(carried), EAST_Z, Set.of(carriedDestination))), result);
    }

    @Test
    void rechecksAMoveThatStaysInOneBandWithoutCrossingChunks() {
        var base = new Position(8, 3, 12);
        var head = new Position(8, 3, 13);
        var source = new Position(8, 3, 14);
        var destination = new Position(8, 3, 15);
        var z = new Boundary(new Chunk(0, 0), new Chunk(0, 1));
        var moves = List.of(new Move(source, destination));

        var result = preflight(base, head, moves, List.of(), -64, 320,
                Map.of(base, Status.RESOLVED, head, Status.RESOLVED, source, Status.RESOLVED,
                        destination, Status.RESOLVED));

        assertEquals(new Footprint(base, head, moves, List.of(), Map.of(z, Set.of(source, destination))), result);
    }

    @Test
    void includesBaseHeadAndDestroyedBlockWithoutInventingMoves() {
        var base = new Position(8, 4, 15);
        var head = new Position(8, 4, 16);
        var z = new Boundary(new Chunk(0, 0), new Chunk(0, 1));
        var destroyed = List.of(head);

        var result = preflight(base, head, List.of(), destroyed, -64, 320,
                Map.of(base, Status.RESOLVED, head, Status.RESOLVED));

        assertEquals(new Footprint(base, head, List.of(), destroyed, Map.of(z, Set.of(base, head))), result);
    }

    @Test
    void includesAnExplicitDestroyedPositionThatIsNotAMoveEndpoint() {
        var result = preflight(BASE, HEAD, List.of(), List.of(EAST), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, EAST, Status.RESOLVED));

        assertEquals(new Footprint(BASE, HEAD, List.of(), List.of(EAST), Map.of(X, Set.of(HEAD, EAST))), result);
    }

    @Test
    void validInteriorMotionDoesNotRequireABandRecheck() {
        var base = new Position(7, 3, 8);
        var head = new Position(8, 3, 8);
        var destination = new Position(9, 3, 8);
        var moves = List.of(new Move(head, destination));

        var result = preflight(base, head, moves, List.of(), -64, 320,
                Map.of(base, Status.RESOLVED, head, Status.RESOLVED, destination, Status.RESOLVED));

        assertEquals(new Footprint(base, head, moves, List.of(), Map.of()), result);
    }

    @Test
    void refusesMissingInteriorBaseEvenWhenTheWholeMoveIsInKnownBands() {
        var result = preflight(BASE, HEAD, List.of(new Move(WEST, EAST)), List.of(), -64, 320,
                Map.of(HEAD, Status.RESOLVED, WEST, Status.RESOLVED, EAST, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, BASE), result);
    }

    @Test
    void refusesUnknownDestinationWithoutExposingAPartialFootprint() {
        var result = preflight(BASE, HEAD, List.of(new Move(WEST, EAST)), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, WEST, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, EAST), result);
    }

    @Test
    void refusesAbsentNativeMoveMetadataRatherThanCallingItAnEmptyList() {
        var result = preflight(BASE, HEAD, null, List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, null), result);
    }

    @Test
    void refusesANullMoveEndpointEvenWithKnownBaseAndHead() {
        var result = preflight(BASE, HEAD, List.of(new Move(WEST, null)), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, WEST, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, null), result);
    }

    @Test
    void refusesAnUnsupportedDestroyedPosition() {
        var result = preflight(BASE, HEAD, List.of(), List.of(EAST), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, EAST, Status.UNSUPPORTED));

        assertEquals(new Refused(Status.UNSUPPORTED, EAST), result);
    }

    @Test
    void refusesAPositionAtTheExclusiveBuildHeightEvenIfReportedSupported() {
        var head = new Position(-17, 320, -24);
        var base = new Position(-17, 319, -24);

        var result = preflight(base, head, List.of(), List.of(), -64, 320,
                Map.of(base, Status.RESOLVED, head, Status.RESOLVED));

        assertEquals(new Refused(Status.UNSUPPORTED, head), result);
    }

    @Test
    void snapshotsTheSuppliedListsAndProtectsNestedBandMembership() {
        var move = new Move(WEST, EAST);
        var moves = new ArrayList<>(List.of(move));
        var destroyed = new ArrayList<>(List.of(EAST));
        var result = assertInstanceOf(Footprint.class, preflight(BASE, HEAD, moves, destroyed, -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, WEST, Status.RESOLVED, EAST, Status.RESOLVED)));

        moves.clear();
        destroyed.clear();

        assertEquals(List.of(move), result.moves());
        assertEquals(List.of(EAST), result.destroyed());
        assertThrows(UnsupportedOperationException.class, () -> result.bands().get(X).clear());
    }

    @Test
    void acceptsACellAtTheMinimumBuildHeight() {
        var base = new Position(-17, -64, -24);

        var result = preflight(base, base, List.of(), List.of(), -64, 320, Map.of(base, Status.RESOLVED));

        assertEquals(new Footprint(base, base, List.of(), List.of(), Map.of(X, Set.of(base))), result);
    }

    @Test
    void refusesAnEmptyBuildHeightBeforeReadingAnyRow() {
        // The message matters: a dimension whose height is empty has to be refused for that reason and not for a cell
        // that a later check would call outside a height it never had.
        var fromPreflight = assertThrows(IllegalArgumentException.class,
                () -> preflight(BASE, HEAD, List.of(), List.of(), 320, 320, Map.of()));
        assertEquals("Invalid dimension build height", fromPreflight.getMessage());
        var fromRestore = assertThrows(IllegalArgumentException.class,
                () -> restore(320, 320, BASE, HEAD, List.of(), List.of()));
        assertEquals("Invalid dimension build height", fromRestore.getMessage());
    }

    @Test
    void refusesANullMoveInTheList() {
        var result = preflight(BASE, HEAD, Collections.singletonList(null), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, null), result);
    }

    @Test
    void refusesAMoveWhoseSourceIsNotCovered() {
        var result = preflight(BASE, HEAD, List.of(new Move(WEST, EAST)), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, EAST, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, WEST), result);
    }

    @Test
    void restoreRebuildsTheBandsFromTheRowsItIsGiven() {
        // Every row names a cell of its own here, so a row whose band is not recomputed is missing from the map: the
        // base and the destroyed cell sit on a seam nothing else in this proposal touches, and the head is in no other
        // row either.
        var base = new Position(-17, 4, -24);
        var head = new Position(-18, 4, -24);
        var carried = new Position(-17, 3, -17);
        var carriedDestination = new Position(-16, 3, -17);
        var destroyed = new Position(-19, 3, -17);
        var moves = List.of(new Move(carried, carriedDestination), new Move(WEST, EAST));

        var restored = restore(-64, 320, base, head, moves, List.of(destroyed));

        assertEquals(new Footprint(base, head, moves, List.of(destroyed), Map.of(
                X, Set.of(base, head, WEST, EAST, carried, carriedDestination),
                WEST_Z, Set.of(carried, destroyed), EAST_Z, Set.of(carriedDestination))), restored);
    }

    @Test
    void restoreAcceptsACellAtTheMinimumBuildHeight() {
        var base = new Position(-17, -64, -24);

        var restored = restore(-64, 320, base, base, List.of(), List.of());

        assertEquals(new Footprint(base, base, List.of(), List.of(), Map.of(X, Set.of(base))), restored);
    }

    @Test
    void restoreRefusesACellAtTheExclusiveBuildHeight() {
        var outside = new Position(-17, 320, -24);

        var thrown = assertThrows(IllegalArgumentException.class,
                () -> restore(-64, 320, outside, outside, List.of(), List.of()));

        assertEquals("Proposal cell outside the dimension build height", thrown.getMessage());
    }

    @Test
    void restoreRefusesIncompleteRows() {
        assertThrows(IllegalArgumentException.class, () -> restore(-64, 320, null, HEAD, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> restore(-64, 320, BASE, null, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> restore(-64, 320, BASE, HEAD, null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> restore(-64, 320, BASE, HEAD, List.of(), null));
        assertThrows(IllegalArgumentException.class,
                () -> restore(-64, 320, BASE, HEAD, Collections.singletonList(null), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> restore(-64, 320, BASE, HEAD, List.of(new Move(null, EAST)), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> restore(-64, 320, BASE, HEAD, List.of(new Move(WEST, null)), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> restore(-64, 320, BASE, HEAD, List.of(), Collections.singletonList(null)));
    }
}
