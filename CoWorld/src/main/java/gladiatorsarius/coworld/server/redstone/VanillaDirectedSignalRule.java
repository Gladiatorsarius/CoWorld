package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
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
 * Partial Minecraft 26.3 rule for horizontal signal edges from diodes, observers, redstone blocks,
 * torches and dust into diode inputs, plus the potential edge a standing torch, a wall torch or a
 * redstone block makes into any other receiver across the seam.
 *
 * <p>A receiver that is not a diode takes a published potential edge instead of refusing the boundary
 * when the source is one this rule cannot prove: a standing torch, a wall torch or a redstone block is
 * constant or already face-checked, and a source the rule does not model at all - a lever, a button, a
 * pressure plate, a detector rail - may power the receiver across the seam on a face the rule cannot
 * project. Publishing widens the dependency set this unit keeps together; refusing would leave the
 * boundary unresolved for as long as the block stands. A modelled source into a receiver this rule
 * cannot characterise still refuses, because there the read is the one thing the rule could have
 * proved. A source this rule does not model at a diode input refuses too. No matches does not
 * establish that the boundary is disconnected.
 */
public final class VanillaDirectedSignalRule implements Rule {
    @Override
    public Family family() {
        return Family.SIGNAL;
    }

    private final VanillaObserverRule.StateResolver resolver;
    private final boolean dustLinksModelled;

    public VanillaDirectedSignalRule(VanillaObserverRule.StateResolver resolver) {
        this(resolver, false);
    }

    /**
     * @param dustLinksModelled whether the registry also carries the dust rule, which publishes a wire's own
     *                          drawn connection. A wire facing a wire is that rule's edge; without it the pair
     *                          stays refused rather than silently unmatched.
     */
    public VanillaDirectedSignalRule(VanillaObserverRule.StateResolver resolver, boolean dustLinksModelled) {
        this.resolver = Objects.requireNonNull(resolver);
        this.dustLinksModelled = dustLinksModelled;
    }

    /** What a seam source can offer toward the opposite chunk. */
    private enum Output { ACROSS, NONE, UNMODELLED }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var forward = BandSteps.across(bands);
        var edges = new ArrayList<Dependency>();
        collect(bands, bands.firstStates(), forward, 15, edges);
        collect(bands, bands.secondStates(), forward.getOpposite(), 0, edges);
        return List.copyOf(edges);
    }

    private void collect(Bands bands, Map<Position, String> states, Direction across, int column,
                         List<Dependency> edges) {
        var towardSource = across.getOpposite();
        for (var cell : states.entrySet()) {
            var from = cell.getKey();
            if (!BandSteps.onSeam(bands, from, column)) continue;

            var source = BandSteps.state(bands, cell.getValue(), resolver);
            var output = outputAcross(bands, source, towardSource);
            if (output == Output.NONE) continue;

            // Paired seam columns are face adjacent and within the representable chunk range.
            var to = new Position(from.x() + across.getStepX(), from.y(), from.z() + across.getStepZ());
            var receiver = BandSteps.state(bands, bands.stateAt(to), resolver);
            if (receiver.is(Blocks.AIR) || receiver.is(Blocks.CAVE_AIR) || receiver.is(Blocks.VOID_AIR)) continue;
            // Observers watch block changes, not signal input. Their UPDATE rules are separate.
            if (receiver.is(Blocks.OBSERVER)) continue;
            // Dust reaches other blocks through its drawn connection shape, which this rule does not
            // model, so a non-diode receiver stays unresolved instead of silently unmatched.
            // A wire facing a wire across the seam is the dust family's edge, so with the dust rule present this
            // rule leaves it alone. Without that rule the pair stays refused instead of silently unmatched, and
            // refusing it with the dust rule present would refuse every border a wire crosses.
            if (source.is(Blocks.REDSTONE_WIRE) && receiver.is(Blocks.REDSTONE_WIRE)) {
                if (dustLinksModelled) continue;
                throw bands.unsupported("wire into wire across the seam without the dust family: " + receiver);
            }
            // The receiver is neither air nor a diode, so this rule cannot characterise its read: a mechanism reads a
            // source's signal on its own face, a conductor carries it, and a block that reads nothing is inert.
            if (!isVanillaDiode(receiver)) {
                // A wire's power into a non-diode keeps refusing: the dust rule publishes only a wire's own drawn
                // connection, and what a wire does to a mechanism or a conductor across the seam is the read this
                // rule cannot prove, so it stays refused rather than guessed (docs/redstone.md).
                // A torch and a redstone block publish their own potential edge: a standing torch gives its signal
                // to every face of the cell beside it, a wall torch to every face except the one it is attached to
                // (which outputAcross already checks), and a redstone block fifteen to every face. A mechanism
                // across the seam reads one of them whatever the contraption is doing, and no other rule publishes
                // that edge, so publishing it widens the dependency set where refusing would leave the border
                // unresolved for as long as the block stands.
                if (source.is(Blocks.REDSTONE_TORCH) || source.is(Blocks.REDSTONE_WALL_TORCH)
                        || source.is(Blocks.REDSTONE_BLOCK)) {
                    edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(to))));
                    continue;
                }
                // A source this rule does not model may power the receiver across the seam, and which faces its
                // direct signal reaches is not modelled, so the edge is published instead of refused: that widens
                // the dependency set this unit keeps together, while refusing would leave the boundary unresolved
                // for as long as the block stands.
                if (output == Output.UNMODELLED) {
                    edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(to))));
                    continue;
                }
                throw bands.unsupported("a modelled source at a receiver this rule cannot characterise: " + source
                    + " at " + from + " into " + receiver);
            }

            var rear = BandSteps.facing(bands, receiver, DiodeBlock.FACING);
            if (rear == across) continue; // A diode does not read input from its output face.
            if (output == Output.UNMODELLED) {
                // A rear read takes any signal source, so this source may power the diode. A
                // comparator side read is refused as a guard: which directions an unmodelled
                // source's direct signal reaches is not modelled, so the read cannot be proven 0.
                if (rear == towardSource || receiver.is(Blocks.COMPARATOR)) {
                    throw bands.unsupported("an unmodelled source faces a diode read this rule cannot prove zero: "
                        + receiver + " at " + to);
                }
                continue; // A repeater side takes diode direct signals only.
            }
            boolean diodeSource = isVanillaDiode(source);
            // A diode's rear read falls back to a wire's own power, so dust feeds any diode rear.
            // Repeater sides take diodes only. Comparator sides also take direct observer output,
            // the redstone-block special case and wire power, but not horizontal weak torch power.
            if (rear == towardSource || diodeSource || (receiver.is(Blocks.COMPARATOR)
                    && (source.is(Blocks.OBSERVER) || source.is(Blocks.REDSTONE_BLOCK)
                    || source.is(Blocks.REDSTONE_WIRE)))) {
                edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(to))));
            }
        }
    }

    private static Output outputAcross(Bands bands, BlockState source, Direction towardSource) {
        // Vanilla looks up from receiver to source. Project possible output regardless of power or LIT.
        if (isVanillaDiode(source)) {
            return BandSteps.facing(bands, source, DiodeBlock.FACING) == towardSource ? Output.ACROSS : Output.NONE;
        }
        if (source.is(Blocks.OBSERVER)) {
            return BandSteps.facing(bands, source, ObserverBlock.FACING) == towardSource ? Output.ACROSS : Output.NONE;
        }
        if (source.is(Blocks.REDSTONE_WALL_TORCH)) {
            return BandSteps.facing(bands, source, RedstoneWallTorchBlock.FACING) != towardSource
                    ? Output.ACROSS : Output.NONE;
        }
        // Dust offers power to every horizontal neighbour. The diode rear fallback and the comparator
        // side read take its power directly, so neither depends on its connection shape.
        if (source.is(Blocks.REDSTONE_WIRE) || source.is(Blocks.REDSTONE_BLOCK)
                || source.is(Blocks.REDSTONE_TORCH)) {
            return Output.ACROSS;
        }
        // Pressure plates, levers, buttons, detector rails, analog-output blocks and every other
        // source this rule does not model can power a diode from its rear, and none of them can be
        // proven to read 0 from a comparator side. They must refuse, not stay silent.
        return (source.isSignalSource() || source.hasAnalogOutputSignal()) ? Output.UNMODELLED : Output.NONE;
    }

    private static boolean isVanillaDiode(BlockState state) {
        return state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR);
    }

}
