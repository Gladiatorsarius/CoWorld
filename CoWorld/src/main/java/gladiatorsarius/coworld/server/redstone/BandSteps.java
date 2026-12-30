package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    /**
     * The exact block classes that provably cannot react to anything: no redstone read, no neighbour-changed
     * override, no shape that a neighbour can change, no block entity. One registered block stands for each class,
     * because the test below compares the class and not the block.
     *
     * <p>A plain {@link Block} is inert by construction, which is the test the certified fact set uses. A pillar -
     * deepslate, every log, basalt, a quartz pillar - carries only its axis, which no neighbour can change, and an
     * ore carries nothing but its experience drop. Both are the underground of every generated world, and a rule that
     * could not prove them inert refused the seam they sit on: in the client chain that was a deepslate cell beside a
     * rail, and a refused seam refuses the whole component it belongs to (run 52643726095).
     */
    private static final Set<Class<?>> INERT = new HashSet<>(List.of(
        Block.class, Blocks.DEEPSLATE.getClass(), Blocks.COAL_ORE.getClass()));

    /** Whether a block provably cannot react: the exact class, never a subclass. */
    static boolean inert(BlockState state) {
        if (state.hasBlockEntity() || state.isSignalSource() || state.hasAnalogOutputSignal()) return false;
        return INERT.contains(state.getBlock().getClass());
    }

    /**
     * The exact block classes that provably read no redstone signal, so a conductor's weak power cannot matter to
     * them. One registered block stands for each class, because the test below compares the class and not the block.
     *
     * <p>This is not {@link #inert}: these blocks do react, just not to power. Sand and gravel fall when their support
     * goes, water and lava flow, a plant pops off when the block it hangs on changes, and leaves and snow react to a
     * shape update. Every one of those is a reaction to a block change, which is the notification family's dependency
     * and is decided elsewhere; none of them reads a signal, which is the only thing the edge this answers for says.
     *
     * <p>Each class declares no redstone read in the 26.3 bundle: no {@code getSignal}, no {@code getDirectSignal}, no
     * {@code isSignalSource}, no analog output, no block entity. A rule that could not prove them non-readers
     * published a conductor-to-receiver edge on nearly every ordinary border instead, which glued the tracked region
     * of a normal world into one set of 588 chunks, larger than the arbiter's set cap, so no unit in it could ever be
     * claimed (run 52639202676).
     *
     * <p>The test is exact class equality, never {@code instanceof}: a modded block that extends one of these classes
     * and reads redstone is a reader, and it stays unproven like every other class this list does not name.
     */
    private static final Set<Class<?>> READS_NO_SIGNAL = new HashSet<>(List.of(
        Blocks.GRASS_BLOCK.getClass(), Blocks.PODZOL.getClass(), Blocks.MYCELIUM.getClass(),
        Blocks.WATER.getClass(), Blocks.LAVA.getClass(), Blocks.SAND.getClass(), Blocks.GRAVEL.getClass(),
        Blocks.OAK_LEAVES.getClass(), Blocks.SNOW.getClass(), Blocks.BARRIER.getClass(),
        Blocks.SHORT_GRASS.getClass(), Blocks.FERN.getClass(), Blocks.DANDELION.getClass(),
        Blocks.OAK_SAPLING.getClass(), Blocks.WHEAT.getClass()));

    /** Whether this block's class provably reads no redstone signal. */
    static boolean readsNoSignal(BlockState state) {
        if (state.hasBlockEntity() || state.isSignalSource() || state.hasAnalogOutputSignal()) return false;
        return READS_NO_SIGNAL.contains(state.getBlock().getClass());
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
