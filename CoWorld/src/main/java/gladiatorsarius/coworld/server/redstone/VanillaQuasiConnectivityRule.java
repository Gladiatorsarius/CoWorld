package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 quasi-connectivity rule: the virtual power-read node one cell above each piston,
 * sticky piston, dispenser and dropper, the eligible power reads into that node, and the separate
 * notification that carries a node change to the mechanism.
 *
 * <p>The node shares its column with the mechanism, so a dependency only spans chunks through a read from
 * the paired seam cell one step across the border: that cell's own signal toward the node, or a source
 * that strongly powers that cell and reaches the node through it as weak power. A source three adjacent
 * steps from the mechanism therefore stays one composed path instead of being cut at two.
 *
 * <p>Every answer is the game's own predicate read from the captured facts, so the version's own
 * source-side face exclusions apply without being modelled here. The fact plan carries a signal answer for
 * all six faces of a certified wire, repeater, comparator, observer or torch, so a sideways read is
 * answered rather than refused. The refusal surface is the rest of it: a non-air across cell whose block
 * is not certified, so its conductor fact is absent (chest, slab, piston, glass); a potential source whose
 * own signal or direct-signal fact is absent (lever, button, plate, detector rail, daylight detector); a
 * redstone block whose signal fact is absent, since the facts lane certifies its constant fifteen toward
 * every face and an absent fact still refuses; a seam column that leaves the build height; and a seam token
 * that names a QC mechanism and does not resolve. An absent answer refuses the whole boundary instead of
 * reading zero, because an absent answer is not an unpowered one.
 *
 * <p>Air of every kind reads provably zero, so an across cell or a neighbour that is air, cave air or void
 * air needs no captured fact and refuses nothing.
 *
 * <p>A cell that is itself a potential source answers with its own signal and is not also composed as a
 * conductor, so a source that is conductive too, such as a redstone block, adds neither a neighbour edge
 * nor a neighbour refusal: no conductor fact is asked for it.
 *
 * <p>That skip is vanilla-exact for every source the plan certifies. Vanilla composes the strong power a
 * cell receives from its neighbours only when the cell's own answer is below 15 and the cell is a
 * conductor; a wire, repeater, comparator, observer and torch are none of them conductors, and a redstone
 * block answers 15 on every face. A modded conductor that is also a source with a sub-15 output would
 * therefore under-connect here: its strong neighbours are not composed, and that mod's own rule has to
 * supply the edge.
 *
 * <p>Piston face exclusions are not modelled on the mechanism side: a source-side exclusion arrives as its
 * own per-face fact, but a version rule that excluded a face at the mechanism would over-connect by one
 * edge. docs/redstone.md records the gap against the 26.3 bundle.
 *
 * <p>The power reads are potential only: a notification is not proof of power, and a node that reads power
 * does not by itself extend the mechanism. No matches does not establish that the boundary is
 * disconnected.
 */
public final class VanillaQuasiConnectivityRule implements Rule {
    private static final String AIR = "minecraft:air";
    private static final String PISTON = "minecraft:piston";
    private static final String STICKY_PISTON = "minecraft:sticky_piston";
    private static final String DISPENSER = "minecraft:dispenser";
    private static final String DROPPER = "minecraft:dropper";
    private static final Direction[] FACES = Direction.values();

    private final VanillaObserverRule.StateResolver resolver;

    public VanillaQuasiConnectivityRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    @Override
    public List<Dependency> dependencies(Bands bands) {
        var boundary = bands.boundary();
        var across = boundary.first().x() != boundary.second().x() ? Direction.EAST : Direction.SOUTH;
        var edges = new ArrayList<Dependency>();
        collect(bands, bands.firstStates(), across, 15, edges);
        collect(bands, bands.secondStates(), across.getOpposite(), 0, edges);
        return List.copyOf(edges);
    }

    private void collect(Bands bands, Map<Position, String> states, Direction across, int column,
                         List<Dependency> edges) {
        boolean xBorder = across.getAxis() == Direction.Axis.X;
        for (var cell : states.entrySet()) {
            var mechanism = cell.getKey();
            int axis = xBorder ? mechanism.x() : mechanism.z();
            if ((axis & 15) != column) continue;
            // The StateResolver contract makes a token the block id followed by its state properties, so a
            // token naming none of the four cannot be a QC mechanism. Resolving only the candidates keeps
            // the mechanism scan off the state parser.
            if (!mayBeQcMechanism(cell.getValue())) continue;
            if (!isQcMechanism(resolve(bands, cell.getValue()))) continue;

            var node = step(bands, mechanism, Direction.UP);
            var virtualNode = new Node(node.position(), NodeType.VIRTUAL_QC);
            edges.add(new Dependency(Kind.POTENTIAL_QC, List.of(virtualNode, Node.block(mechanism))));
            // A change at the node's cell notifies the mechanism; the reads below do not. Keeping the
            // notification separate is what stops QC eligibility from becoming an activation path.
            edges.add(new Dependency(Kind.UPDATE, List.of(Node.block(node.position()), Node.block(mechanism))));
            read(bands, step(bands, node.position(), across), across.getOpposite(), virtualNode, edges);
        }
    }

    /** The eligible power reads into one virtual node from the paired seam cell one step across. */
    private void read(Bands bands, Step cell, Direction towardNode, Node virtualNode, List<Dependency> edges) {
        var state = resolve(bands, cell.token());
        if (state.isAir()) return; // Every air reads provably zero.
        if (potentialSource(state)) {
            if (bands.level(new Fact(Query.SIGNAL, cell.position(), cell.position(), Face.of(towardNode))) > 0) {
                edges.add(new Dependency(Kind.POTENTIAL_QC, List.of(Node.block(cell.position()), virtualNode)));
            }
            // A source answers with its own signal. Composing it as a conductor as well would add the
            // strong power of its neighbours, which the node does not read through a source, and would
            // refuse on a neighbour whose direct-signal fact the plan does not carry.
            return;
        }
        // A conductor answers zero for its own signal and carries strong power as weak power, so the one
        // conductor step is composed here instead of being read as the conductor's signal.
        if (!bands.flag(new Fact(Query.CONDUCTOR, cell.position(), cell.position(), null))) return;
        for (var face : FACES) {
            var source = step(bands, cell.position(), face);
            var neighbour = resolve(bands, source.token());
            if (neighbour.isAir() || !potentialSource(neighbour)) continue;
            var towardConductor = Face.of(face.getOpposite());
            if (bands.level(new Fact(Query.DIRECT_SIGNAL, source.position(), source.position(), towardConductor)) > 0) {
                edges.add(new Dependency(Kind.POTENTIAL_QC,
                        List.of(Node.block(source.position()), Node.block(cell.position()), virtualNode)));
            }
        }
    }

    /** A face-adjacent step with the token read there once, so the caller does not read the cell again. */
    private record Step(Position position, String token) {}

    /**
     * A step to a face-adjacent cell of the paired bands. A position the bands do not cover refuses rather
     * than shortening the read, and a wrapped coordinate is not a step at all.
     */
    private static Step step(Bands bands, Position origin, Direction face) {
        var target = new Position(origin.x() + face.getStepX(), origin.y() + face.getStepY(),
                origin.z() + face.getStepZ());
        if (!origin.isFaceAdjacent(target)) throw bands.unsupported();
        return new Step(target, bands.stateAt(target));
    }

    private BlockState resolve(Bands bands, String token) {
        if (AIR.equals(token)) return Blocks.AIR.defaultBlockState(); // Omitted summary cells are known air.
        var state = resolver.resolve(token);
        if (state == null) throw bands.unsupported();
        return state;
    }

    /** Quasi-connectivity belongs to these four mechanisms only until a supported rule says otherwise. */
    private static boolean isQcMechanism(BlockState state) {
        return state.is(Blocks.PISTON) || state.is(Blocks.STICKY_PISTON)
                || state.is(Blocks.DISPENSER) || state.is(Blocks.DROPPER);
    }

    /**
     * The token gate that runs before the state resolver. It rests on the {@link VanillaObserverRule.StateResolver}
     * contract that a token is the block id followed by its state properties, so it can only over-admit and
     * never skip a mechanism: the four block ids are exactly what the resolver would have to report as one
     * of them. Package-private so the gate has a test of its own.
     */
    static boolean mayBeQcMechanism(String token) {
        return token.startsWith(PISTON) || token.startsWith(STICKY_PISTON)
                || token.startsWith(DISPENSER) || token.startsWith(DROPPER);
    }

    /**
     * Whether a cell can power the node at all. A cell that cannot reads provably zero, so it needs no fact;
     * a wire is named because it is the source a node reads most often and a state predicate alone is not a
     * complete list of what can power one. A container's analog output is not power the node reads, so it
     * stays out: naming it only buys false refusals.
     */
    private static boolean potentialSource(BlockState state) {
        return state.is(Blocks.REDSTONE_WIRE) || state.is(Blocks.REDSTONE_BLOCK)
                || state.is(Blocks.REDSTONE_TORCH) || state.is(Blocks.REDSTONE_WALL_TORCH)
                || state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR) || state.is(Blocks.OBSERVER)
                || state.isSignalSource();
    }
}
