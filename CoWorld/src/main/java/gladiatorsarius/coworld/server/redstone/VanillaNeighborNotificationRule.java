package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.StructureBlock;
import net.minecraft.world.level.block.TestBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 neighbour-notification rule: a completed state change at a cell notifies every
 * face-adjacent cell, and a component that reacts to a notification depends on that change even when no
 * signal edge exists. Verified against the 26.3 bundle: {@code ServerLevel.updateNeighborsAt} forwards to
 * {@code CollectingNeighborUpdater.updateNeighborsAtExceptFromFacing} with a null facing, so every face of
 * the changed cell is notified, and that updater bounds a chain with its own
 * {@code maxChainedNeighborUpdates}. The default entry point a receiver implements is
 * {@code BlockBehaviour.BlockStateBase.handleNeighborChanged}.
 *
 * <p>The rule is receiver-gated: it emits an edge from a cross-border neighbour to a modelled receiver,
 * because the sender of a notification needs no rule of its own. Known air reacts to nothing, but a break
 * or a placement across the border does notify, so a known-air neighbour still sends the edge. A cell that
 * is neither a modelled receiver nor provably inert refuses when a cross-border neighbour is a potential
 * signal source, since an unmodelled reaction there could be the dependency the boundary needs. A cell
 * with no cross-border neighbour can never produce a chunk edge.
 *
 * <p>{@link #reacts} is the set this rule models: the redstone readers and mechanisms the bundle gives a
 * {@code neighborChanged} override, plus the shelf, skull, bell, dripleaf, structure and test block, which
 * the bundle also gives that override; a structure block reacts because its own {@code neighborChanged}
 * checks for a neighbour signal and triggers. The bundle also overrides it in the sponge, frosted-ice and
 * liquid blocks, which this rule leaves out because a change to them is not a redstone dependency the
 * boundary has to keep together; an unmodelled reaction still refuses through the inert test rather than
 * silently reading as inert.
 *
 * <p>Only one step is modelled. An arbitrary solid block forwards nothing, so this rule never infers
 * propagation through a chain of blocks. An observer's watched face and its rear notification stay in
 * {@link VanillaObserverRule} and {@link VanillaObserverRearNotificationRule}; an observer has no
 * {@code neighborChanged} override in the bundle, so this rule adds nothing for it. No matches does not
 * establish that the boundary is disconnected.
 */
public final class VanillaNeighborNotificationRule implements Rule {
    private static final Direction[] FACES = Direction.values();

    private final VanillaObserverRule.StateResolver resolver;

    public VanillaNeighborNotificationRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var states = new States(bands, resolver);
        var edges = new ArrayList<Dependency>();
        collect(bands, states, bands.firstStates(), 15, edges);
        collect(bands, states, bands.secondStates(), 0, edges);
        return List.copyOf(edges);
    }

    /** Only a seam column can hold a receiver whose notification crosses the boundary. */
    private void collect(Bands bands, States states, Map<Position, String> cells, int column,
                         List<Dependency> edges) {
        boolean alongX = bands.boundary().first().x() != bands.boundary().second().x();
        for (var cell : cells.keySet()) {
            if (((alongX ? cell.x() : cell.z()) & 15) != column) continue;
            var receiver = states.at(cell);
            if (receiver.isAir()) continue; // Air reacts to nothing.
            boolean reacts = reacts(receiver);
            if (!reacts && inert(receiver)) continue;
            for (var face : FACES) {
                var sender = step(bands, cell, face);
                if (sender == null || !crosses(sender, cell)) continue;
                if (reacts) {
                    edges.add(new Dependency(Kind.UPDATE, List.of(Node.block(sender), Node.block(cell))));
                } else if (potentialSource(states.at(sender))) {
                    // An unmodelled block next to a signal source may react to its notification.
                    throw bands.unsupported();
                }
            }
        }
    }

    /** Whether the cell's own block reacts to a neighbour notification at all. */
    private static boolean reacts(BlockState state) {
        var block = state.getBlock();
        return state.is(Blocks.REDSTONE_WIRE) || block instanceof RedstoneTorchBlock
                || block instanceof DiodeBlock || block instanceof PistonBaseBlock
                || block instanceof PistonHeadBlock || block instanceof DispenserBlock
                || block instanceof NoteBlock || block instanceof RedstoneLampBlock
                || block instanceof DoorBlock || block instanceof TrapDoorBlock
                || block instanceof FenceGateBlock || block instanceof TntBlock
                || block instanceof HopperBlock || block instanceof CommandBlock
                || block instanceof CopperBulbBlock || block instanceof CrafterBlock
                || block instanceof BaseRailBlock || block instanceof ShelfBlock
                || block instanceof AbstractSkullBlock || block instanceof BellBlock
                || block instanceof BigDripleafBlock || block instanceof TestBlock
                || block instanceof StructureBlock;
    }

    /** A plain block is the same test the certified fact set uses for a block with no behaviour of its own. */
    private static boolean inert(BlockState state) {
        return state.getBlock().getClass() == Block.class
                && !state.hasBlockEntity() && !state.isSignalSource() && !state.hasAnalogOutputSignal();
    }

    /** Whether a change at the sending cell can matter to a component that reacts to notifications. */
    private static boolean potentialSource(BlockState state) {
        return state.isSignalSource() || reacts(state);
    }

    /** Each cell's token resolved once per evaluation, so a seam cell is not parsed again as a sender. */
    private static final class States {
        private final Bands bands;
        private final VanillaObserverRule.StateResolver resolver;
        private final Map<Position, BlockState> resolved = new HashMap<>();

        private States(Bands bands, VanillaObserverRule.StateResolver resolver) {
            this.bands = bands;
            this.resolver = resolver;
        }

        private BlockState at(Position position) {
            var cached = resolved.get(position);
            if (cached != null) return cached;
            var token = bands.stateAt(position);
            // Omitted cells are known air.
            var state = "minecraft:air".equals(token) ? Blocks.AIR.defaultBlockState() : resolver.resolve(token);
            if (state == null) throw bands.unsupported();
            resolved.put(position, state);
            return state;
        }
    }

    /** The adjacent cell inside the paired bands, or null when the step leaves them. */
    private static Position step(Bands bands, Position origin, Direction face) {
        var target = new Position(origin.x() + face.getStepX(), origin.y() + face.getStepY(),
                origin.z() + face.getStepZ());
        if (!origin.isFaceAdjacent(target)) throw bands.unsupported(); // Reject wrapped coordinates.
        if (target.y() < bands.minY() || target.y() >= bands.maxYExclusive()) return null;
        var boundary = bands.boundary();
        return boundary.includes(boundary.first(), target) || boundary.includes(boundary.second(), target)
                ? target : null;
    }

    private static boolean crosses(Position from, Position to) {
        return (from.x() >> 4) != (to.x() >> 4) || (from.z() >> 4) != (to.z() >> 4);
    }
}
