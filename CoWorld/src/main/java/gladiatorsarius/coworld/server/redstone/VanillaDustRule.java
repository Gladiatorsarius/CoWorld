package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BandFacts.Query;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 dust links: the horizontal link between two adjacent dust cells, and the one-up
 * and one-down links that a dust cell reaches through the cell beside it.
 *
 * <p>In 26.3 a wire's power comes from {@code RedstoneWireEvaluator.getIncomingWireSignal}, which for each
 * horizontal neighbour reads the wire there, and then either the wire above that neighbour (when the
 * neighbour is a redstone conductor and the wire's own cell above is clear) or the wire below it (when the
 * neighbour is not a conductor). None of those reads consults a connection shape, so the links hold
 * whatever arms the two cells currently draw. A one-up or one-down link is therefore two adjacent steps
 * through the neighbour, the corner the read passes through, and the read is recorded in the direction the
 * evaluator makes it: the far wire powers the near one. The other direction comes from the far cell's own
 * scan of its seam column, whose corner is the clearance cell beside it.
 *
 * <p>A link is potential, not proof of power: a wire takes the stronger of the signal it reads from its
 * neighbours and its incoming wire signal minus one, and this rule publishes neither number.
 *
 * <p>The reads are the captured conductor answer of the corner and of the clearance cell, plus the state
 * tokens of the cells the read names. Known air answers false without a fact, and so does a wire, whose
 * collision shape is empty, so a wire corner needs none either; an uncertified corner or clearance cell
 * has no answer and refuses the boundary. A token that cannot name a wire cannot create a link, so the
 * rule never resolves a state.
 *
 * <p>What this rule does not publish is the wire's own power into a mechanism or conductor across the
 * boundary. In 26.3 that answer is {@code getSignal}, which gates a horizontal face on the drawn
 * connection: the face above is provably zero and the face below carries the power unconditionally, but a
 * horizontal face asks {@code getConnectionState}, whose {@code shouldRedstoneWireConnectTo} predicate the
 * fact plan does not capture and which is neither derivable from {@code isSignalSource} nor orientation-free
 * (a repeater answers it only along its own axis and an observer only at its output face, while a
 * comparator, a lever, both torches and a redstone block answer it on every face). The receiver-side rules
 * keep that over-approximation, as {@link VanillaConductorRule} records. No matches does not establish that
 * the boundary is disconnected.
 */
public final class VanillaDustRule implements Rule {
    private static final String WIRE = "minecraft:redstone_wire";

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var boundary = bands.boundary();
        var across = boundary.first().x() != boundary.second().x() ? Direction.EAST : Direction.SOUTH;
        var edges = new ArrayList<Dependency>();
        collect(bands, bands.firstStates(), across, 15, edges);
        collect(bands, bands.secondStates(), across.getOpposite(), 0, edges);
        return List.copyOf(edges);
    }

    /** Only a seam column can hold a dust cell whose link crosses the boundary. */
    private void collect(Bands bands, Map<Position, String> states, Direction across, int column,
                         List<Dependency> edges) {
        boolean xBorder = across.getAxis() == Direction.Axis.X;
        for (var cell : states.entrySet()) {
            var dust = cell.getKey();
            int axis = xBorder ? dust.x() : dust.z();
            if ((axis & 15) != column) continue;
            // The StateResolver contract makes a token the block id followed by its state properties, so a
            // token that does not start with the wire's id cannot name a dust cell. The gate can only
            // over-admit, and it keeps the rule from needing a resolver at all.
            if (!cell.getValue().startsWith(WIRE)) continue;

            var corner = step(bands, dust, across);
            var cornerToken = bands.stateAt(corner);
            if (isWire(cornerToken)) {
                edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(corner), Node.block(dust))));
            }
            if (conductor(bands, cornerToken, corner)) {
                // A wire reads the wire above the conductor beside it only while its own cell above is clear.
                var clearance = step(bands, dust, Direction.UP);
                if (conductor(bands, bands.stateAt(clearance), clearance)) continue;
                var above = step(bands, corner, Direction.UP);
                if (isWire(bands.stateAt(above))) {
                    edges.add(new Dependency(Kind.SIGNAL,
                            List.of(Node.block(above), Node.block(corner), Node.block(dust))));
                }
            } else {
                var below = step(bands, corner, Direction.DOWN);
                if (isWire(bands.stateAt(below))) {
                    edges.add(new Dependency(Kind.SIGNAL,
                            List.of(Node.block(below), Node.block(corner), Node.block(dust))));
                }
            }
        }
    }

    /**
     * The conductor answer for one cell. Known air answers false without a captured fact, and so does a
     * wire: in 26.3 a wire's collision shape is empty, so the conductor predicate is false for it.
     */
    private static boolean conductor(Bands bands, String token, Position cell) {
        if (air(token) || isWire(token)) return false;
        return bands.flag(new BandFacts.Fact(Query.CONDUCTOR, cell, cell, null));
    }

    /** A step to a face-adjacent cell. Its caller reads the state there, which refuses outside the bands. */
    private static Position step(Bands bands, Position origin, Direction face) {
        var target = new Position(origin.x() + face.getStepX(), origin.y() + face.getStepY(),
                origin.z() + face.getStepZ());
        if (!origin.isFaceAdjacent(target)) throw bands.unsupported(); // Reject wrapped coordinates.
        return target;
    }

    private static boolean isWire(String token) {
        return token.startsWith(WIRE);
    }

    private static boolean air(String token) {
        return "minecraft:air".equals(token) || "minecraft:cave_air".equals(token)
                || "minecraft:void_air".equals(token);
    }
}
