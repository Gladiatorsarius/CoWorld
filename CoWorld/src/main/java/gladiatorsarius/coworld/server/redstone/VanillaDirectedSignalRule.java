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
 * torches and dust into diode inputs.
 * No matches does not establish that the boundary is disconnected.
 */
public final class VanillaDirectedSignalRule implements Rule {
    private static final String AIR = "minecraft:air";

    private final VanillaObserverRule.StateResolver resolver;

    public VanillaDirectedSignalRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var boundary = bands.boundary();
        var forward = boundary.first().x() != boundary.second().x() ? Direction.EAST : Direction.SOUTH;
        var edges = new ArrayList<Dependency>();
        collect(bands, bands.firstStates(), forward, 15, edges);
        collect(bands, bands.secondStates(), forward.getOpposite(), 0, edges);
        return List.copyOf(edges);
    }

    private void collect(Bands bands, Map<Position, String> states, Direction across, int column,
                         List<Dependency> edges) {
        var towardSource = across.getOpposite();
        boolean xBorder = across.getAxis() == Direction.Axis.X;
        for (var cell : states.entrySet()) {
            var from = cell.getKey();
            int axis = xBorder ? from.x() : from.z();
            if ((axis & 15) != column) continue;

            var source = resolve(bands, cell.getValue());
            boolean diodeSource = isVanillaDiode(source);
            if (!emitsAcross(bands, source, diodeSource, towardSource)) continue;

            // Paired seam columns are face adjacent and within the representable chunk range.
            var to = new Position(from.x() + across.getStepX(), from.y(), from.z() + across.getStepZ());
            var receiver = resolve(bands, bands.stateAt(to));
            if (receiver.is(Blocks.AIR) || receiver.is(Blocks.CAVE_AIR) || receiver.is(Blocks.VOID_AIR)) continue;
            // Observers watch block changes, not signal input. Their UPDATE rules are separate.
            if (receiver.is(Blocks.OBSERVER)) continue;
            // Dust reaches other blocks through its drawn connection shape, which this rule does not
            // model, so a non-diode receiver stays unresolved instead of silently unmatched.
            if (!isVanillaDiode(receiver)) throw bands.unsupported();

            var rear = facing(bands, receiver, DiodeBlock.FACING);
            if (rear == across) continue; // A diode does not read input from its output face.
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

    private static boolean emitsAcross(Bands bands, BlockState source, boolean diode, Direction towardSource) {
        // Vanilla looks up from receiver to source. Project possible output regardless of power or LIT.
        if (diode) return facing(bands, source, DiodeBlock.FACING) == towardSource;
        if (source.is(Blocks.OBSERVER)) return facing(bands, source, ObserverBlock.FACING) == towardSource;
        if (source.is(Blocks.REDSTONE_WALL_TORCH)) {
            return facing(bands, source, RedstoneWallTorchBlock.FACING) != towardSource;
        }
        // Dust offers power to every horizontal neighbour. The diode rear fallback and the comparator
        // side read take its power directly, so neither depends on its connection shape.
        if (source.is(Blocks.REDSTONE_WIRE)) return true;
        return source.is(Blocks.REDSTONE_BLOCK) || source.is(Blocks.REDSTONE_TORCH);
    }

    private BlockState resolve(Bands bands, String token) {
        if (AIR.equals(token)) return Blocks.AIR.defaultBlockState(); // Omitted summary cells are known air.
        var state = resolver.resolve(token);
        if (state == null) throw bands.unsupported();
        return state;
    }

    private static boolean isVanillaDiode(BlockState state) {
        return state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR);
    }

    private static Direction facing(Bands bands, BlockState state, EnumProperty<Direction> property) {
        if (!state.hasProperty(property)) throw bands.unsupported();
        return state.getValue(property);
    }
}
