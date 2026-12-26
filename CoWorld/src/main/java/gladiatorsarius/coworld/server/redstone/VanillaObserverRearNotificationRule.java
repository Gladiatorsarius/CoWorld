package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/** Detached, partial Minecraft 26.3 observer rear notifications. Not a signal or conductor rule. */
public final class VanillaObserverRearNotificationRule implements Rule {
    private static final Direction[] FACES = Direction.values();

    private final VanillaObserverRule.StateResolver resolver;

    public VanillaObserverRearNotificationRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var edges = new ArrayList<Dependency>();
        collect(bands, bands.firstStates(), edges);
        collect(bands, bands.secondStates(), edges);
        return List.copyOf(edges);
    }

    private void collect(Bands bands, Map<Position, String> states, List<Dependency> edges) {
        for (var cell : states.entrySet()) {
            var state = resolver.resolve(cell.getValue());
            if (state == null) throw bands.unsupported();
            if (!state.is(Blocks.OBSERVER)) continue;

            var observer = cell.getKey();
            var watchedFace = state.getValue(ObserverBlock.FACING);
            var rear = step(bands, observer, watchedFace.getOpposite());
            boolean rearCrosses = crosses(observer, rear);
            if (rearCrosses) {
                edges.add(new Dependency(Kind.UPDATE, List.of(Node.block(observer), Node.block(rear))));
            }
            // Vanilla notifies the rear block, then its neighbors except back toward the observer.
            // This is a projected notification path, not evidence that the rear block emits or conducts.
            for (var face : FACES) {
                if (face == watchedFace) continue;
                var target = step(bands, rear, face);
                if (rearCrosses || crosses(rear, target)) {
                    edges.add(new Dependency(Kind.UPDATE,
                            List.of(Node.block(observer), Node.block(rear), Node.block(target))));
                }
            }
        }
    }

    private static Position step(Bands bands, Position origin, Direction face) {
        var target = new Position(origin.x() + face.getStepX(), origin.y() + face.getStepY(),
                origin.z() + face.getStepZ());
        if (!origin.isFaceAdjacent(target)) throw bands.unsupported(); // Reject wrapped coordinates.
        bands.stateAt(target); // A known-air position can still be notified; an uncovered position cannot be proven.
        return target;
    }

    private static boolean crosses(Position from, Position to) {
        return (from.x() >> 4) != (to.x() >> 4) || (from.z() >> 4) != (to.z() >> 4);
    }
}
