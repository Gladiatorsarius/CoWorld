package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

/** One face-adjacent step inside the paired bands, shared by every rule family. */
final class BandSteps {
    /** The six faces a rule steps through, in the game's direction order. */
    static final Direction[] FACES = Direction.values();
    /** The four horizontal faces, for a rule whose only way out of the bands is sideways. */
    static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    /** The direction from the first band toward the second: the step a seam read takes across the boundary. */
    static Direction across(Bands bands) {
        var boundary = bands.boundary();
        return boundary.first().x() != boundary.second().x() ? Direction.EAST : Direction.SOUTH;
    }

    /** Whether a cell sits on the seam column of its own side, the only column whose path can cross. */
    static boolean onSeam(Bands bands, Position cell, int column) {
        var boundary = bands.boundary();
        boolean alongX = boundary.first().x() != boundary.second().x();
        return ((alongX ? cell.x() : cell.z()) & 15) == column;
    }

    /** Whether a token is known air, which every rule answers without a captured fact. */
    static boolean air(String token) {
        return "minecraft:air".equals(token) || "minecraft:cave_air".equals(token)
                || "minecraft:void_air".equals(token);
    }

    /** The state a token names. Omitted summary cells are known air; anything else must resolve. */
    static BlockState state(Bands bands, String token, VanillaObserverRule.StateResolver resolver) {
        if ("minecraft:air".equals(token)) return Blocks.AIR.defaultBlockState();
        var state = resolver.resolve(token);
        if (state == null) throw bands.unsupported("unresolvable state token " + token);
        return state;
    }

    /** A directional property's value, refusing the band when the state does not carry it. */
    static Direction facing(Bands bands, BlockState state, EnumProperty<Direction> property) {
        if (!state.hasProperty(property)) throw bands.unsupported("state without property " + property.getName() + ": " + state);
        return state.getValue(property);
    }

    /** A plain block with no behaviour of its own: the same test the certified fact set uses. */
    static boolean inert(BlockState state) {
        return state.getBlock().getClass() == Block.class
                && !state.hasBlockEntity() && !state.isSignalSource() && !state.hasAnalogOutputSignal();
    }

    /** The adjacent cell inside the paired bands, or null when the step leaves them. */
    static Position inside(Bands bands, Position origin, Direction face) {
        var target = adjacent(bands, origin, face);
        if (target.y() < bands.minY() || target.y() >= bands.maxYExclusive()) return null;
        var boundary = bands.boundary();
        return boundary.includes(boundary.first(), target) || boundary.includes(boundary.second(), target)
                ? target : null;
    }

    /**
     * The adjacent cell of the paired bands, refusing when they do not cover it: an uncovered position
     * cannot be proven, so a notification into it must not be shortened away.
     */
    static Position covered(Bands bands, Position origin, Direction face) {
        var target = adjacent(bands, origin, face);
        bands.stateAt(target);
        return target;
    }

    /**
     * The adjacent cell, refusing a wrapped coordinate. The caller's band read refuses a position the
     * bands do not cover, so a rule that needs the step to stay inside asks {@link #inside}.
     */
    static Position adjacent(Bands bands, Position origin, Direction face) {
        var target = new Position(origin.x() + face.getStepX(), origin.y() + face.getStepY(),
                origin.z() + face.getStepZ());
        if (!origin.isFaceAdjacent(target)) throw bands.unsupported("wrapped coordinate stepping " + face + " from " + origin);
        return target;
    }

    private BandSteps() {}
}
