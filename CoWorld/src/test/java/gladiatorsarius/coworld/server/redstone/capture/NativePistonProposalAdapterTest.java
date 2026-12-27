package gladiatorsarius.coworld.server.redstone.capture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.*;
import static gladiatorsarius.coworld.server.redstone.capture.NativePistonProposalAdapter.preflight;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

class NativePistonProposalAdapterTest {
    private static final Position BASE = new Position(-18, -20, -24);
    private static final Position HEAD = new Position(-17, -20, -24);
    private static final Position NEXT = new Position(-16, -20, -24);
    private static final Position TIP = new Position(-15, -20, -24);
    private static final Position SIDE = new Position(-17, -20, -23);
    private static final Position SIDE_NEXT = new Position(-16, -20, -23);
    private static final Boundary X = new Boundary(new Chunk(-2, -2), new Chunk(-1, -2));

    @Test
    void preservesPushAndDestroyProposalOrderAcrossNegativeX() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(nativePos(HEAD), nativePos(NEXT), nativePos(SIDE)),
                List.of(nativePos(TIP), nativePos(SIDE_NEXT)), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, NEXT, Status.RESOLVED,
                        TIP, Status.RESOLVED, SIDE, Status.RESOLVED, SIDE_NEXT, Status.RESOLVED));

        assertEquals(new Footprint(BASE, HEAD, List.of(new Move(HEAD, NEXT), new Move(NEXT, TIP),
                new Move(SIDE, SIDE_NEXT)), List.of(TIP, SIDE_NEXT),
                Map.of(X, Set.of(BASE, HEAD, NEXT, TIP, SIDE, SIDE_NEXT))), result);
    }

    @Test
    void pullsUpwardWhileTheHeadStaysBelowTheBase() {
        var base = new Position(-17, -23, -24);
        var head = new Position(-17, -24, -24);
        var source = new Position(-17, -25, -24);

        var result = preflight(nativePos(base), Direction.DOWN, false, true, Direction.UP,
                List.of(nativePos(source)), List.of(), -64, 320,
                Map.of(base, Status.RESOLVED, head, Status.RESOLVED, source, Status.RESOLVED));

        assertEquals(new Footprint(base, head, List.of(new Move(source, head)), List.of(),
                Map.of(X, Set.of(base, head, source))), result);
    }

    @Test
    void acceptsAnEmptySuccessfulExtensionWithoutInventingAMove() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(), List.of(), -64, 320, Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED));

        assertEquals(new Footprint(BASE, HEAD, List.of(), List.of(), Map.of(X, Set.of(BASE, HEAD))), result);
    }

    @Test
    void acceptsTheHeadAsADestroyedCellOnExtension() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(), List.of(nativePos(HEAD)), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED));

        assertEquals(new Footprint(BASE, HEAD, List.of(), List.of(HEAD), Map.of(X, Set.of(BASE, HEAD))), result);
    }

    @Test
    void refusesMissingCoverageOfASideAttachmentsDestination() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(nativePos(HEAD), nativePos(SIDE)), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, NEXT, Status.RESOLVED,
                        SIDE, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, SIDE_NEXT), result);
    }

    @Test
    void propagatesStaleCoverageOfADestroyedPosition() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(nativePos(HEAD), nativePos(NEXT)), List.of(nativePos(TIP)), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, NEXT, Status.RESOLVED,
                        TIP, Status.STALE));

        assertEquals(new Refused(Status.STALE, TIP), result);
    }

    @Test
    void refusesListsFromAFailedResolution() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, false, Direction.EAST,
                List.of(nativePos(HEAD)), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, NEXT, Status.RESOLVED));

        assertEquals(new Refused(Status.UNSUPPORTED, BASE), result);
    }

    @Test
    void refusesMovementInconsistentWithTheReportedModeAndFacing() {
        var result = preflight(nativePos(BASE), Direction.EAST, false, true, Direction.EAST,
                List.of(), List.of(), -64, 320, Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED));

        assertEquals(new Refused(Status.UNSUPPORTED, BASE), result);
    }

    @Test
    void refusesAnAbsentDestroyListRatherThanAssumingItIsEmpty() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(), null, -64, 320, Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, null), result);
    }

    @Test
    void refusesANullPushPosition() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                Arrays.asList(nativePos(HEAD), null), List.of(), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, NEXT, Status.RESOLVED));

        assertEquals(new Refused(Status.MISSING, null), result);
    }

    @Test
    void refusesAPositionBothPushedAndDestroyed() {
        var result = preflight(nativePos(BASE), Direction.EAST, true, true, Direction.EAST,
                List.of(nativePos(HEAD)), List.of(nativePos(HEAD)), -64, 320,
                Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED, NEXT, Status.RESOLVED));

        assertEquals(new Refused(Status.UNSUPPORTED, HEAD), result);
    }

    @Test
    void refusesAHeadOffsetThatWouldWrap() {
        var base = new Position(Integer.MAX_VALUE, 0, 0);

        var result = preflight(nativePos(base), Direction.EAST, true, true, Direction.EAST,
                List.of(), List.of(), -64, 320, Map.of(base, Status.RESOLVED));

        assertEquals(new Refused(Status.UNSUPPORTED, base), result);
    }

    @Test
    void sendsExactValidatedPositionsToLiveCoverageInProposalOrder() {
        var expected = new Footprint(BASE, HEAD, List.of(new Move(HEAD, NEXT), new Move(SIDE, SIDE_NEXT)),
                List.of(NEXT), Map.of(X, Set.of(BASE, HEAD, NEXT, SIDE, SIDE_NEXT)));

        var result = NativePistonProposalAdapter.preflightWithProposal(nativePos(BASE), Direction.EAST, true,
                true, Direction.EAST, List.of(nativePos(HEAD), nativePos(SIDE)), List.of(nativePos(NEXT)),
                proposal -> {
                    assertEquals(List.of(BASE, HEAD, NEXT, SIDE, SIDE_NEXT), proposal.positions());
                    return proposal.preflight(-64, 320, Map.of(BASE, Status.RESOLVED, HEAD, Status.RESOLVED,
                            NEXT, Status.RESOLVED, SIDE, Status.RESOLVED, SIDE_NEXT, Status.RESOLVED));
                });

        assertEquals(expected, result);
    }

    @Test
    void neverSeeksLiveCoverageForAnInvalidNativeProposal() {
        var result = NativePistonProposalAdapter.preflightWithProposal(nativePos(BASE), Direction.EAST, true,
                true, Direction.EAST, List.of(nativePos(BASE)), List.of(),
                ignored -> fail("invalid native proposal reached coverage"));

        assertEquals(new Refused(Status.UNSUPPORTED, BASE), result);
    }

    private static BlockPos nativePos(Position position) {
        return new BlockPos(position.x(), position.y(), position.z());
    }
}
