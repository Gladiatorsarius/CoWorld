package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 repeater and comparator dependencies: a comparator's analog rear input and its
 * declared through-one-conductor read, the side locking and comparison inputs of both diodes, and their
 * forward output.
 *
 * <p>Orientation comes from the 26.3 bundle. A diode's {@code FACING} is the side it reads and its output
 * face is {@code FACING.getOpposite()}: {@code DiodeBlock.getInputSignal} reads the cell at
 * {@code pos.relative(FACING)}, {@code getSignal} answers its own signal only toward a neighbour that asks
 * from that opposite face, and {@code updateNeighborsInFront} notifies the opposite face. A comparator's
 * output level is read from its own block entity, which is why no comparator signal fact is planned and why
 * this rule never reads one.
 *
 * <p>The rear input of a comparator is the analog read {@code ComparatorBlock.getInputSignal} performs: the
 * cell behind it answers {@code hasAnalogOutputSignal} and its own analog output is used, so a container's
 * contents can change the edge with no block-state change. When that cell is not analog but is a redstone
 * conductor, the comparator reads the cell one step further for a container's analog output or an item
 * frame there, which is the declared through-one-conductor path. That far read is an entity read as well as
 * a block read, so the rule publishes the potential edge and never a value. A repeater has neither read:
 * its rear input is the plain signal read the directed-signal and conductor families already publish.
 *
 * <p>A repeater's side input is {@code getControlInputSignal(..., diodesOnly = true)}, which answers only a
 * diode's direct signal toward that side, so a repeater or comparator that outputs into the side locks it.
 * A comparator's side input is {@code getControlInputSignal(..., diodesOnly = false)}: a redstone block
 * answers fifteen, a wire answers its power, a signal source answers its direct signal toward the side, and
 * a conductor answers nothing. A torch gives its direct signal only toward the block above it, so a torch
 * beside a diode never reaches its side. The remaining sources carry their own per-face condition, which
 * this rule does not model: they are published as potential side inputs, an over-approximation that only
 * widens the dependency set.
 *
 * <p>Every edge is potential. {@code POWERED}, {@code LOCKED} and the comparator's mode are not consulted,
 * so a dependency survives a locked or unpowered state; a locked repeater still depends on the diode that
 * locks it and an unpowered comparator still depends on its container. A diode-to-diode lock also coincides
 * with the locking diode's own output edge, so both paths may publish the same dependency.
 *
 * <p>An absent or unknown conductor answer the through-one-conductor read needs, a state token that does not
 * resolve, a diode that is neither a vanilla repeater nor a vanilla comparator, and a position outside the
 * paired bands all refuse the boundary instead of shortening the path. Every band cell's token is resolved,
 * as the observer rule does, because a diode cannot be recognised without resolving it. No matches does not
 * establish that the boundary is disconnected.
 */
public final class VanillaRepeaterComparatorRule implements Rule {
    private final VanillaObserverRule.StateResolver resolver;

    public VanillaRepeaterComparatorRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var edges = new ArrayList<Dependency>();
        // A band holds thousands of cells and the same token repeats across most of them, so a token is
        // resolved once per evaluation. The map is local, so the rule stays stateless and two evaluations
        // never see each other's answers.
        var resolved = new HashMap<String, BlockState>();
        collect(bands, bands.firstStates(), resolved, edges);
        collect(bands, bands.secondStates(), resolved, edges);
        return List.copyOf(edges);
    }

    private void collect(Bands bands, Map<Position, String> states, Map<String, BlockState> resolved,
                         List<Dependency> edges) {
        for (var cell : states.entrySet()) {
            var state = resolve(bands, cell.getValue(), resolved);
            if (!DiodeBlock.isDiode(state)) continue;
            // A diode this rule does not model is a modded subclass, and nothing here can vouch for it.
            if (!modelsDiode(state)) throw bands.unsupported();
            var diode = cell.getKey();
            var input = facing(bands, state, DiodeBlock.FACING);
            rearInput(bands, diode, state, input, resolved, edges);
            sideInput(bands, diode, input.getClockWise(), state.is(Blocks.REPEATER), resolved, edges);
            sideInput(bands, diode, input.getCounterClockWise(), state.is(Blocks.REPEATER), resolved, edges);
            output(bands, diode, input, edges);
        }
    }

    /**
     * The comparator's analog rear input and its through-one-conductor read. The analog cell takes
     * precedence, exactly as {@code ComparatorBlock.getInputSignal} does, so a conductor answer is asked
     * only for a cell that is not analog itself.
     */
    private void rearInput(Bands bands, Position diode, BlockState state, Direction input,
                           Map<String, BlockState> resolved, List<Dependency> edges) {
        if (!state.is(Blocks.COMPARATOR)) return; // A repeater reads no analog input.
        var rear = step(bands, diode, input);
        if (rear == null) return; // The rear cell is in this chunk, so no path of it can cross the boundary.
        var token = bands.stateAt(rear);
        if (air(token)) return; // Known air gives no input, analog or signal.
        var cell = resolve(bands, token, resolved);
        if (cell.hasAnalogOutputSignal()) {
            if (crosses(rear, diode)) {
                edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(rear), Node.block(diode))));
            }
            return;
        }
        var far = step(bands, rear, input);
        if (far == null) return; // The far cell is in this chunk, so neither step can cross the boundary.
        // Either step of the two-step path may be the one that crosses the seam.
        if (!crosses(rear, diode) && !crosses(far, diode)) return;
        // The engine also skips this read when the rear cell already answers fifteen; that is a value the
        // rule does not consult, so the potential edge is published either way.
        if (!bands.flag(new Fact(Query.CONDUCTOR, rear, rear, null))) return;
        // The far cell may hold a container or an item frame, which is an entity read the band cannot carry.
        // The dependency is the same either way, so only the potential edge is published.
        edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(far), Node.block(rear), Node.block(diode))));
    }

    private void sideInput(Bands bands, Position diode, Direction side, boolean repeater,
                           Map<String, BlockState> resolved, List<Dependency> edges) {
        var cell = step(bands, diode, side);
        if (cell == null || !crosses(cell, diode)) return;
        var token = bands.stateAt(cell);
        if (air(token)) return; // Known air reads nothing.
        if (reads(bands, repeater, resolve(bands, token, resolved), side)) {
            edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(cell), Node.block(diode))));
        }
    }

    /**
     * Whether a cell beside a diode reaches its side input, read from the state alone.
     * {@code towardSide} is the direction from the diode to that cell, which is the direction the game asks
     * the side cell about.
     */
    private boolean reads(Bands bands, boolean repeater, BlockState neighbour, Direction towardSide) {
        if (repeater) {
            // A repeater side takes a diode's direct signal only, and a diode gives it toward its output face.
            return DiodeBlock.isDiode(neighbour) && facing(bands, neighbour, DiodeBlock.FACING) == towardSide;
        }
        if (neighbour.is(Blocks.REDSTONE_BLOCK) || neighbour.is(Blocks.REDSTONE_WIRE)) return true;
        if (!neighbour.isSignalSource()) return false; // A conductor answers nothing for a diode side.
        // A torch gives its direct signal only toward the block above it, and a diode side is horizontal.
        if (neighbour.is(Blocks.REDSTONE_TORCH) || neighbour.is(Blocks.REDSTONE_WALL_TORCH)) return false;
        if (DiodeBlock.isDiode(neighbour)) return facing(bands, neighbour, DiodeBlock.FACING) == towardSide;
        if (neighbour.is(Blocks.OBSERVER)) return facing(bands, neighbour, ObserverBlock.FACING) == towardSide;
        // A source whose own per-face direct signal this rule does not model stays a potential input.
        return true;
    }

    /** The forward output, which leaves the diode on the face opposite the one it reads. */
    private void output(Bands bands, Position diode, Direction input, List<Dependency> edges) {
        var front = step(bands, diode, input.getOpposite());
        if (front == null || !crosses(diode, front)) return;
        if (air(bands.stateAt(front))) return; // Known air reads nothing.
        edges.add(new Dependency(Kind.SIGNAL, List.of(Node.block(diode), Node.block(front))));
    }

    /**
     * The vanilla diodes this rule models. {@code DiodeBlock.isDiode} finds every diode, and only
     * {@code RepeaterBlock} and {@code ComparatorBlock} extend it in 26.3, so any other diode is a modded
     * subclass whose behaviour this rule cannot vouch for. Package-private so the guard has a test of its own.
     */
    static boolean modelsDiode(BlockState state) {
        return state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR);
    }

    private BlockState resolve(Bands bands, String token, Map<String, BlockState> resolved) {
        var state = resolved.get(token);
        if (state != null) return state;
        state = resolver.resolve(token);
        if (state == null) throw bands.unsupported();
        resolved.put(token, state);
        return state;
    }

    private static boolean air(String token) {
        return "minecraft:air".equals(token) || "minecraft:cave_air".equals(token)
                || "minecraft:void_air".equals(token);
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

    private static Direction facing(Bands bands, BlockState state, EnumProperty<Direction> property) {
        if (!state.hasProperty(property)) throw bands.unsupported();
        return state.getValue(property);
    }
}
