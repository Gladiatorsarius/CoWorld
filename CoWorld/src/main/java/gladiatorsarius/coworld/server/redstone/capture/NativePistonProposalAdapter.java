package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Move;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Refused;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Result;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.piston.PistonStructureResolver;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Translates a detached vanilla piston proposal without reading or changing the world. */
public final class NativePistonProposalAdapter {
    private NativePistonProposalAdapter() {}

    /**
     * The caller supplies the result, push direction and both complete lists from one resolver call,
     * with the same base, facing and mode used for that call. Retraction here means a sticky pull.
     * The caller must keep these inputs and the explicit same-dimension, same-operation coverage stable
     * during conversion. This checks their shape, not their provenance or the solver's completeness.
     * Lists in the footprint remain in proposal order. Vanilla applies each list in reverse; this
     * method neither simulates that order nor establishes signal, update-path or ownership safety.
     */
    public static Result preflight(BlockPos nativeBase, Direction facing, boolean extending, boolean resolved,
                                   Direction resolverPushDirection, List<BlockPos> pushProposalOrder,
                                   List<BlockPos> destroyProposalOrder, int minY, int maxYExclusive,
                                   Map<Position, Status> coverage) {
        if (nativeBase == null || facing == null || resolverPushDirection == null || pushProposalOrder == null
                || destroyProposalOrder == null || coverage == null) return new Refused(Status.MISSING, null);

        var base = position(nativeBase);
        var movement = extending ? facing : facing.getOpposite();
        if (!resolved || movement != resolverPushDirection || minY >= maxYExclusive
                || pushProposalOrder.size() > PistonStructureResolver.MAX_PUSH_DEPTH) {
            return new Refused(Status.UNSUPPORTED, base);
        }

        var head = offset(base, facing);
        if (head == null) return new Refused(Status.UNSUPPORTED, base);
        var sources = new HashSet<Position>();
        sources.add(base);
        var moves = new ArrayList<Move>(pushProposalOrder.size());
        for (var nativeSource : pushProposalOrder) {
            if (nativeSource == null) return new Refused(Status.MISSING, null);
            var source = position(nativeSource);
            var destination = offset(source, movement);
            if (destination == null || destination.equals(base) || !sources.add(source)) {
                return new Refused(Status.UNSUPPORTED, source);
            }
            moves.add(new Move(source, destination));
        }

        var destroyed = new ArrayList<Position>(destroyProposalOrder.size());
        for (var nativePosition : destroyProposalOrder) {
            if (nativePosition == null) return new Refused(Status.MISSING, null);
            var position = position(nativePosition);
            // A destination may be destroyed before the move, but a source cannot be destroyed.
            if (!sources.add(position)) return new Refused(Status.UNSUPPORTED, position);
            destroyed.add(position);
        }
        return VanillaPistonMoveFootprint.preflight(base, head, moves, destroyed, minY, maxYExclusive, coverage);
    }

    private static Position position(BlockPos nativePosition) {
        return new Position(nativePosition.getX(), nativePosition.getY(), nativePosition.getZ());
    }

    private static Position offset(Position position, Direction direction) {
        long x = (long) position.x() + direction.getStepX();
        long y = (long) position.y() + direction.getStepY();
        long z = (long) position.z() + direction.getStepZ();
        return x == (int) x && y == (int) y && z == (int) z ? new Position((int) x, (int) y, (int) z) : null;
    }
}
