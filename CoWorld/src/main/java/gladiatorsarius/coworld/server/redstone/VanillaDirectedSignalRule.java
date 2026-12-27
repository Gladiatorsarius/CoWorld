package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 rule for direct repeater/comparator output into diode rear or side inputs.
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
            // DiodeBlock.getSignal compares FACING to the lookup direction (receiver to source).
            // This is potential power, so current POWERED, LOCKED and comparator output do not gate it.
            if (!isVanillaDiode(source) || rear(bands, source) != towardSource) continue;

            // Paired seam columns are face adjacent and within the representable chunk range.
            var to = new Position(from.x() + across.getStepX(), from.y(), from.z() + across.getStepZ());
            var receiver = resolve(bands, bands.stateAt(to));
            if (receiver.is(Blocks.AIR) || receiver.is(Blocks.CAVE_AIR) || receiver.is(Blocks.VOID_AIR)) continue;
            if (!isVanillaDiode(receiver)) throw bands.unsupported();

            // Vanilla reads rear plus both sides. Repeater sides require a diode; comparator sides
            // accept a diode's direct signal too. Neither reads a direct signal through its front.
            if (rear(bands, receiver) != across) {
                edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(to))));
            }
        }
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

    private static Direction rear(Bands bands, BlockState state) {
        if (!state.hasProperty(DiodeBlock.FACING)) throw bands.unsupported();
        return state.getValue(DiodeBlock.FACING);
    }
}
