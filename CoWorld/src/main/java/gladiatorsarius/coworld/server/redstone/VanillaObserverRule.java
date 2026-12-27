package gladiatorsarius.coworld.server.redstone;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Minecraft 26.3 observer watched-face updates only. An empty result means no cross-border
 * watched-face edge was found, not that the boundary is disconnected. A separate signal rule
 * must cover the observer's rear output before the registry can be marked complete.
 */
public final class VanillaObserverRule implements Rule {
    @Override
    public Family family() {
        return Family.UPDATES_OBSERVERS;
    }

    @FunctionalInterface
    public interface StateResolver {
        /**
         * Resolve an exact summary token without world access, or return null if it cannot be resolved.
         * A token is the block id followed by its state properties, as in
         * {@code minecraft:redstone_lamp[lit=true]}, so the block id prefixes every token of that block.
         */
        BlockState resolve(String token);
    }

    private final StateResolver resolver;

    public VanillaObserverRule(StateResolver resolver) {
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
            var face = state.getValue(ObserverBlock.FACING);
            var watched = new Position(observer.x() + face.getStepX(), observer.y() + face.getStepY(),
                    observer.z() + face.getStepZ());
            // A watch outside the paired bands is unresolved, not silently truncated.
            bands.stateAt(watched);
            if ((watched.x() >> 4) != (observer.x() >> 4) || (watched.z() >> 4) != (observer.z() >> 4)) {
                edges.add(new Dependency(Kind.UPDATE, List.of(Node.block(watched), Node.block(observer))));
            }
        }
    }
}
