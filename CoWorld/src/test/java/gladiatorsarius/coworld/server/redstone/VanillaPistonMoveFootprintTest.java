package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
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
}
