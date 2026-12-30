package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 conductor dependencies: a source that gives a conductor its direct signal,
 * and the receiver that reads the weak power that conductor then offers.
 *
 * <p>In 26.3 a conductor carries only the direct signal its neighbours give it ({@code
 * SignalGetter.getSignal} adds {@code getDirectSignalTo} to a conductor's own signal), so a dependency
 * is a source's potential direct signal into a conductor cell and, beside it, the receiver that reads
 * the conductor's face. Both are emitted as one face-adjacent edge each and the chunk graph composes
 * them through the conductor node, so a corner conductor whose source lies in the perpendicular chunk
 * still composes: that boundary publishes the source edge and this one publishes the receiver edge.
 * Verified against the 26.3 bundle: a torch gives its direct signal only toward the block above it, a
 * repeater, comparator and observer only toward their output face, a redstone block none at all, and a
 * dust cell its own power as a direct signal to the face below it, and to a horizontal face only when
 * its drawn connection reaches that face, because {@code RedstoneWireBlock.shouldSignal} is true at rest.
 * This rule models every horizontal face as a possible connection and leaves the shape to the Dust
 * family, so dust powers the conductor below it and feeds another dust line across a conductor. Two touching conductors carry nothing, because a
 * conductor is not a source. A diode side, a diode output face, an observer's watched face and the
 * face a piston points at are not signal reads.
 *
 * <p>A wall-attached component also depends on the cell it hangs on: a supporting-block change can pop
 * it and change its output with no signal edge involved. That is recorded as a structural path from
 * the support cell to the component.
 *
 * <p>The two positional predicates come from the band facts: the conductor result and face sturdiness.
 * Signal behaviour is projected from the state token instead, because a captured answer is the current
 * power, not the legal-state set. A conductor or support answer a modelled path needs but the band does
 * not carry, and a receiver the rule cannot prove inert, widen the edge set instead of refusing: the plan
 * carries its answers only for the certified classes, so a refusal there would leave every ordinary seam
 * unresolved. An unmodelled source at a conductor counts as powered for the same reason, which publishes the
 * conductor's own receiver edge and widens the set instead of refusing it; an unresolvable state token and a
 * position outside the paired bands still refuse. An empty result never proves a boundary disconnected.
 */
public final class VanillaConductorRule implements Rule {
    @Override
    public Family family() {
        return Family.CONDUCTORS;
    }

    private final VanillaObserverRule.StateResolver resolver;

    public VanillaConductorRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    /** What a cell offers the predicate a neighbour asks it with. */
    private enum Output { DIRECT, NONE, UNMODELLED }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var edges = new ArrayList<Dependency>();
        collect(bands, bands.firstStates(), 15, edges);
        collect(bands, bands.secondStates(), 0, edges);
        return List.copyOf(edges);
    }

    /** Only a seam column can hold a conductor whose path crosses the boundary. */
    private void collect(Bands bands, Map<Position, String> states, int column, List<Dependency> edges) {
        for (var cell : states.entrySet()) {
            var conductor = cell.getKey();
            if (!BandSteps.onSeam(bands, conductor, column)) continue;
            powerPaths(bands, conductor, edges);
            supportPath(bands, conductor, edges);
        }
    }

    private void powerPaths(Bands bands, Position conductor, List<Dependency> edges) {
        boolean answered = false;
        boolean isConductor = false;
        boolean powered = false;
        for (var in : BandSteps.FACES) {
            var source = BandSteps.inside(bands, conductor, in);
            if (source == null) continue;
            var output = output(bands, bands.stateAt(source), in);
            if (output == Output.NONE) continue;
            if (!answered) {
                isConductor = conductor(bands, conductor);
                answered = true;
            }
            if (!isConductor) return;
            // An unmodelled source may give a conductor its direct signal, and a non-conductor carries nothing. The
            // rule cannot prove which, so the conductor counts as powered: that publishes its own receiver edge and
            // widens the set this unit keeps together, while refusing left the boundary unresolved - and an
            // unresolved component is one no claim round can offer either.
            powered = true;
            if (conductor.crossesChunk(source)) {
                edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(source), Node.block(conductor))));
            }
        }
        // The weak power a conductor offers its receivers does not depend on a source this band can see:
        // a corner cell's source sits in the perpendicular chunk, whose boundary publishes that edge.
        boolean outside = hasOutsideNeighbour(bands, conductor);
        for (var out : BandSteps.FACES) {
            var receiver = BandSteps.inside(bands, conductor, out);
            if (receiver == null || !conductor.crossesChunk(receiver)) continue;
            // Known air carries nothing, so it needs no answer and must not turn into a refusal.
            if (BandSteps.air(bands.stateAt(receiver))) continue;
            if (!powered && !outside) continue;
            if (!answered) {
                isConductor = conductor(bands, conductor);
                answered = true;
            }
            if (!isConductor) return;
            if (!reads(bands, receiver, out.getOpposite())) continue;
            edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(conductor), Node.block(receiver))));
        }
    }

    private void supportPath(Bands bands, Position component, List<Dependency> edges) {
        var towardSupport = attachment(bands, BandSteps.state(bands, bands.stateAt(component), resolver));
        if (towardSupport == null) return;
        var support = BandSteps.inside(bands, component, towardSupport);
        if (support == null || !support.crossesChunk(component)) return;
        if (!supported(bands, support, towardSupport.getOpposite())) return;
        edges.add(new Dependency(Kind.STRUCTURAL, List.of(Node.block(support), Node.block(component))));
    }

    /**
     * The direction from a cell toward the one it hangs on, or null when the block does not hang on a
     * single support cell. A wall torch hangs on {@code FACING.getOpposite()}; a lever or button on the
     * direction its attachment face reads.
     */
    private static Direction attachment(Bands bands, BlockState state) {
        if (state.is(Blocks.REDSTONE_WALL_TORCH)) {
            return BandSteps.facing(bands, state, RedstoneWallTorchBlock.FACING).getOpposite();
        }
        if (state.getBlock() instanceof FaceAttachedHorizontalDirectionalBlock) {
            return switch (state.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)) {
                case FLOOR -> Direction.DOWN;
                case CEILING -> Direction.UP;
                case WALL -> BandSteps.facing(bands, state, HorizontalDirectionalBlock.FACING).getOpposite();
            };
        }
        return null;
    }

    /** A cell's potential direct signal toward the face a neighbour asks it with. */
    private Output output(Bands bands, String token, Direction towardSource) {
        if (BandSteps.air(token)) return Output.NONE; // Known air is no source, whatever token carries it.
        var state = BandSteps.state(bands, token, resolver);
        // A redstone block gives a signal but no direct signal, so a conductor beside it carries nothing.
        if (state.is(Blocks.REDSTONE_BLOCK)) return Output.NONE;
        // Dust gives its own power as a direct signal to the face below it, and to a horizontal face only
        // when its drawn connection reaches that face. This rule models every horizontal face as a possible
        // connection and leaves the shape to the Dust family, so the only face it never feeds is the one above.
        if (state.is(Blocks.REDSTONE_WIRE)) {
            return towardSource == Direction.DOWN ? Output.NONE : Output.DIRECT;
        }
        // Both torches give their direct signal only toward the block above them, never to the cell they hang on.
        if (state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)) {
            return towardSource == Direction.DOWN ? Output.DIRECT : Output.NONE;
        }
        if (state.is(Blocks.OBSERVER)) {
            return BandSteps.facing(bands, state, ObserverBlock.FACING) == towardSource ? Output.DIRECT : Output.NONE;
        }
        if (state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR)) {
            return BandSteps.facing(bands, state, DiodeBlock.FACING) == towardSource ? Output.DIRECT : Output.NONE;
        }
        // A source this rule does not model may give a conductor its direct signal, so it refuses instead
        // of staying silent. An analog output alone cannot: it never reaches a conductor as a direct signal.
        return state.isSignalSource() ? Output.UNMODELLED : Output.NONE;
    }

    /** Whether a cell reads the weak power of the conductor it touches on this face. */
    private boolean reads(Bands bands, Position receiver, Direction towardConductor) {
        var state = BandSteps.state(bands, bands.stateAt(receiver), resolver);
        if (state.isAir()) return false; // Known air reads nothing.
        if (state.is(Blocks.OBSERVER)) return false; // Watched-face updates are a separate rule family.
        if (state.is(Blocks.REDSTONE_WIRE)) return true; // Dust reads a conductor on every face, including its own line.
        if (state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR)) {
            // Only the rear input reads a signal; a side takes diode direct signals and an output face nothing.
            return BandSteps.facing(bands, state, DiodeBlock.FACING) == towardConductor;
        }
        if (state.is(Blocks.REDSTONE_TORCH)) return towardConductor == Direction.DOWN;
        if (state.is(Blocks.REDSTONE_WALL_TORCH)) {
            return BandSteps.facing(bands, state, RedstoneWallTorchBlock.FACING).getOpposite() == towardConductor;
        }
        if (state.getBlock() instanceof PistonBaseBlock) {
            // A piston reads every face except the one it points at.
            return BandSteps.facing(bands, state, PistonBaseBlock.FACING) != towardConductor;
        }
        if (readsAnyFace(state)) return true;
        // A source that is not one of the readers above reads no signal of its own: every vanilla source
        // that also reads one is a torch, dust, diode or observer, and those are handled already.
        if (state.isSignalSource() || state.hasAnalogOutputSignal()) return false;
        // A plain block has no behaviour beyond a block, so it cannot read. Any other block could, and an edge
        // the read turns out not to need only widens the set, so it gets the edge instead of a refusal.
        if (BandSteps.inert(state)) return false;
        // A block whose class reads no signal at all cannot depend on the conductor's weak power. These are the
        // ordinary terrain blocks - grass and podzol, plants, water and lava, sand and gravel, leaves, snow, a barrier
        // - and they do react to a block change, which is the notification family's dependency and not this one: this
        // edge says the receiver reads the conductor's power, and none of them can. Treating them as readers
        // published an edge on nearly every ordinary border and glued a normal world's tracked region into one
        // 588-chunk set, larger than the arbiter's set cap, so no unit in it could ever be claimed.
        if (BandSteps.readsNoSignal(state)) return false;
        // A block this rule cannot prove inert may read the conductor's weak power, so it gets the edge.
        // Publishing a read that turns out not to exist only widens the dependency set; a refused boundary
        // would leave every ordinary seam - grass, leaves, sand, water - unresolved instead.
        return true;
    }

    /** Mechanism families that read a signal from every face they touch. */
    private static boolean readsAnyFace(BlockState state) {
        var block = state.getBlock();
        return block instanceof RedstoneLampBlock || block instanceof DoorBlock || block instanceof TrapDoorBlock
                || block instanceof FenceGateBlock || block instanceof DispenserBlock
                || block instanceof NoteBlock || block instanceof PoweredRailBlock || block instanceof TntBlock
                || block instanceof HopperBlock || block instanceof CopperBulbBlock || block instanceof CrafterBlock
                || block instanceof CommandBlock;
    }

    /**
     * Whether a cell conducts. The fact plan carries this answer only for the certified classes, so an
     * everyday block outside that set - grass, leaves, sand, water - has no answer at all. An absent answer
     * cannot prove the cell is no conductor, and treating it as one only widens the edge set, so this asks
     * the band and falls back to true instead of refusing the whole boundary.
     */
    private boolean conductor(Bands bands, Position cell) {
        try {
            return bands.flag(new BandFacts.Fact(BandFacts.Query.CONDUCTOR, cell, cell, null));
        } catch (BorderBandIndex.UnsupportedDependency absent) {
            return true;
        }
    }

    /**
     * Whether a cell is a sturdy support for the face a component hangs on. Like the conductor answer, the
     * plan carries it only for the certified classes, so an absent answer falls back to supported: that
     * publishes a structural edge the boundary may not need, which only widens the dependency set.
     */
    private static boolean supported(Bands bands, Position support, Direction face) {
        try {
            return bands.flag(new BandFacts.Fact(BandFacts.Query.SUPPORT, support, support, BandFacts.Face.of(face)));
        } catch (BorderBandIndex.UnsupportedDependency absent) {
            return true;
        }
    }

    /**
     * Whether a horizontal face of a cell leaves the paired bands, which only a corner cell of a seam
     * column does. Only a horizontal step can reach the perpendicular chunk; a vertical step leaves the
     * build height, where no cell exists.
     */
    private static boolean hasOutsideNeighbour(Bands bands, Position cell) {
        for (var face : BandSteps.HORIZONTAL) {
            if (BandSteps.inside(bands, cell, face) == null) return true;
        }
        return false;
    }

}
