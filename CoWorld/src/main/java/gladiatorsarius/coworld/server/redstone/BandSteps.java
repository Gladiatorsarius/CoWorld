package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.StructureBlock;
import net.minecraft.world.level.block.TestBlock;
import net.minecraft.world.level.block.WeatheringCopperBulbBlock;
import net.minecraft.world.level.block.WeatheringLightningRodBlock;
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
     * The vanilla block classes that react to redstone, meaning they read a signal: the modelled readers, the
     * mechanisms that read a face they touch, the rails whose junction switches on a neighbour signal, and the rest of
     * the bundle's neighbour-changed overrides.
     *
     * <p>This is a list of reactors rather than a list of the blocks that do not read. A vanilla block that is not on
     * it provably reads nothing, and {@code RedstoneReactorListTest} walks every registered vanilla block and fails if
     * one declares a redstone read hook, or names a signal reader in its class bytes, without being on it, so the list
     * cannot silently fall behind the bundle. A block outside the vanilla namespace is not ours to prove and reads.
     *
     * <p>A block that only changes shape on a neighbour - sand falling, water flowing, a plant popping off, a fence
     * connecting - is not a reactor: its reaction is a block change, which the notification family owns, and the hook
     * the test walks is the read path, not the shape update.
     *
     * <p>The list carries a component that only emits a signal too, because the hook walk cannot tell a signal getter
     * that reads from one that answers: a component that emits names the getter in its own class. Treating it as a
     * reader over-approximates, which widens the edge set and never narrows it.
     */
    private static final Set<Class<?>> REACTORS = new HashSet<>(List.of(
        Blocks.REDSTONE_WIRE.getClass(), Blocks.REDSTONE_TORCH.getClass(), Blocks.REDSTONE_WALL_TORCH.getClass(),
        Blocks.REPEATER.getClass(), Blocks.COMPARATOR.getClass(), Blocks.OBSERVER.getClass(),
        Blocks.PISTON.getClass(), Blocks.PISTON_HEAD.getClass(), Blocks.DISPENSER.getClass(),
        Blocks.DROPPER.getClass(), Blocks.NOTE_BLOCK.getClass(), Blocks.REDSTONE_LAMP.getClass(),
        Blocks.OAK_DOOR.getClass(), Blocks.OAK_TRAPDOOR.getClass(), Blocks.OAK_FENCE_GATE.getClass(),
        Blocks.TNT.getClass(), Blocks.HOPPER.getClass(), Blocks.COMMAND_BLOCK.getClass(),
        CopperBulbBlock.class, WeatheringCopperBulbBlock.class, Blocks.CRAFTER.getClass(),
        Blocks.RAIL.getClass(), Blocks.POWERED_RAIL.getClass(), Blocks.DETECTOR_RAIL.getClass(),
        ShelfBlock.class, AbstractSkullBlock.class, BellBlock.class, BigDripleafBlock.class,
        StructureBlock.class, TestBlock.class,
        // The rest of the wiki's redstone components: a component that emits a signal names a signal getter in its
        // own class, so the walk names it whether or not it also reads one. A source is not a reader of another
        // cell's power, so listing it widens the edge set and never narrows it, and the calibrated sculk sensor is
        // the one component here whose read is real: the strength it reads sets the vibration it filters for.
        // The copper families are class literals because 26.3 exposes Blocks.COPPER_BULB and Blocks.LIGHTNING_ROD as
        // a weathering collection, not as a block: their getClass() is the collection's class, which no block has.
        Blocks.LEVER.getClass(), Blocks.STONE_BUTTON.getClass(), Blocks.STONE_PRESSURE_PLATE.getClass(),
        Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.getClass(), Blocks.DAYLIGHT_DETECTOR.getClass(),
        LightningRodBlock.class, WeatheringLightningRodBlock.class, LecternBlock.class,
        Blocks.TARGET.getClass(), Blocks.SCULK_SENSOR.getClass(),
        Blocks.CALIBRATED_SCULK_SENSOR.getClass(), Blocks.TRIPWIRE_HOOK.getClass(), Blocks.TRIPWIRE.getClass(),
        Blocks.TRAPPED_CHEST.getClass()));

    /** The reactor classes, for the test that proves every one of them is a class the registry uses. */
    static Set<Class<?>> reactors() {
        return java.util.Collections.unmodifiableSet(REACTORS);
    }

    /**
     * Whether this block reads a redstone signal.
     *
     * <p>A block outside the vanilla namespace reads: it is not ours to prove, and the safe direction is the edge. A
     * vanilla block reads when its class, or one of its vanilla superclasses, is on {@link #REACTORS}. Matching a
     * superclass only ever adds reactors among vanilla blocks, which widens the dependency set and never drops one.
     */
    static boolean readsSignal(BlockState state) {
        var block = state.getBlock();
        var key = BuiltInRegistries.BLOCK.getResourceKey(block).orElse(null);
        if (key == null || !"minecraft".equals(key.identifier().getNamespace())) return true;
        for (Class<?> type = block.getClass(); type != null && type != Block.class; type = type.getSuperclass()) {
            if (REACTORS.contains(type)) return true;
        }
        return false;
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
