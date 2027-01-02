package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Footprint;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Bands;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;

import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Partial Minecraft 26.3 pistons-and-moving-blocks dependencies for one pending native proposal, plus
 * the ownership check that keeps that operation deferred while its positions join different owners.
 *
 * <p>This family cannot be a {@link DependencyRuleRegistry.Rule}: a completed band summary carries no
 * pending move list. The caller evaluates it for one pending operation instead, with the proposal bound
 * beside the two band summaries, straight through the band evaluation: the public
 * {@code BorderBandIndex.evaluate} refuses a {@code PARTIAL} registry, and this rule alone cannot make a
 * registry {@code COMPLETE} for a boundary's whole family set, so a registry holding only this family
 * would claim coverage it does not have. The {@link Footprint} names the
 * boundaries the operation touches, and a boundary it does not name refuses, because a proposal that
 * does not reach a boundary cannot prove what it leaves there.
 *
 * <p>Verified against the 26.3 bundle. {@code PistonStructureResolver} starts an extension at the base's
 * facing cell and a retraction at the second cell in front, moves every listed source one face-adjacent
 * step in the push direction ({@code direction} when extending, its opposite when retracting), and keeps
 * the slime/honey attachment line and its branching blocks in that same list, so sticky attachments are
 * the proposal's own moves rather than something this rule derives. The base is never in that list,
 * {@code MAX_PUSH_DEPTH} is 12, and a first block with a popped push reaction is reported as destroyed
 * instead of pushed. {@code PistonBaseBlock.moveBlocks} places the head at the base's facing cell on
 * extension, clears that cell on retraction, empties every moved source, and notifies the destroyed
 * cells and the moved sources, plus the head cell on extension. {@code ObserverBlock.updateShape}
 * schedules an observer's signal when the cell at {@code pos.relative(FACING)} changes.
 *
 * <p>What it publishes for one boundary: one {@code MOVEMENT} edge per proposed move whose source and
 * destination are the boundary's two chunks, including a move that stays inside the two seam columns;
 * one {@code MOVEMENT} edge from the base to the head cell when those two cells are the boundary's two
 * chunks; and one {@code UPDATE} edge from each affected cell to a stationary observer in the other
 * chunk whose watched face points at it, for a move source, a destination, the base, the head or a
 * destroyed cell. An observer the proposal itself touches is skipped: it is not a stationary reader,
 * and the proposal does not describe its post-change state, so the rule does not model its read.
 *
 * <p>What it does not do. It publishes no edge for a cell change that stays inside one chunk, and none
 * for a vertical read: a dust cell's support and a virtual QC node sit in the moved cell's own column,
 * so neither can span a horizontal boundary. Moving a conductor, a support or a mechanism changes other
 * families' inputs; those rules read the post-change band summary, which is why the footprint names the
 * boundaries to re-read. QC node relocation, the moving-piston block entity, vanilla's reverse
 * application order and every update order are not modelled. A footprint position outside this pair of
 * seam columns is not read; the boundary it actually spans publishes its own dependencies. It reads no
 * world, changes nothing, and an empty result never proves a boundary disconnected.
 */
public final class VanillaPistonMoveRule {

    /**
     * The family this rule supplies. It cannot sit in a registry's rule list, because it needs the resolved
     * proposal beside the bands, so the adapter names this family as bound instead.
     */
    public Family family() {
        return Family.PISTONS_MOVING_BLOCKS;
    }
    private static final Direction[] FACES = BandSteps.FACES;

    private final VanillaObserverRule.StateResolver resolver;

    public VanillaPistonMoveRule(VanillaObserverRule.StateResolver resolver) {
        this.resolver = Objects.requireNonNull(resolver);
    }

    /** {@code PROCEED} is not permission to execute: the caller still owns the topology recheck. */
    public enum DeferralOutcome { PROCEED, DEFER, UNRESOLVED }

    /** The proposal is missing a cell this rule must have. A refusal, never a partial answer. */
    public static final class IncompleteProposal extends RuntimeException {
        private IncompleteProposal() {
            super("Incomplete piston proposal", null, false, false);
        }
    }

    /** A refusal exposes no candidate chunks or owners. */
    public record Deferral(DeferralOutcome outcome, Set<Chunk> chunks, Set<Owner> owners) {
        public Deferral {
            Objects.requireNonNull(outcome);
            chunks = Set.copyOf(chunks);
            owners = Set.copyOf(owners);
        }
    }

    public List<Dependency> dependencies(Bands bands, Footprint footprint) {
        try {
            requireComplete(footprint);
        } catch (IncompleteProposal e) {
            throw bands.unsupported();
        }
        if (!footprint.bands().containsKey(bands.boundary())) throw bands.unsupported();
        var boundary = bands.boundary();
        var edges = new ArrayList<Dependency>();
        for (var move : footprint.moves()) {
            movement(boundary, move.source(), move.destination(), edges);
        }
        movement(boundary, footprint.base(), footprint.head(), edges);
        var affected = affected(footprint);
        for (var position : affected) {
            // A position outside this pair of seam columns is another boundary's to publish.
            if (inside(bands, position)) watch(bands, boundary, position, affected, edges);
        }
        return List.copyOf(edges);
    }

    /**
     * Whether every chunk this proposal touches already has one committed owner. Call it before any
     * transfer is offered for the operation: an offer made first leaves the answer {@code UNRESOLVED}
     * until it is retired. Use on the serialized server thread, including this read. More than one owner
     * keeps the operation deferred until the complete resulting set is consolidated onto the real server;
     * an active reservation or hold on any member is unresolved, which also keeps it deferred. This
     * classifies ownership only: it does not recompute topology, reserve a transfer, pause or resume
     * simulation, or authorize the move.
     *
     * @throws IncompleteProposal when the proposal is missing a cell this rule must have
     */
    public static Deferral deferral(Identifier dimension, OwnershipLedger ledger, long serverTick,
                                    Footprint footprint) {
        Objects.requireNonNull(dimension);
        Objects.requireNonNull(ledger);
        if (serverTick < 0) throw new IllegalArgumentException("negative server tick");
        requireComplete(footprint);

        var chunks = new LinkedHashSet<Chunk>();
        var positions = new LinkedHashSet<ChunkPos>();
        for (var position : affected(footprint)) {
            var chunk = chunk(position);
            chunks.add(chunk);
            positions.add(new ChunkPos(chunk.x(), chunk.z()));
        }

        var view = ledger.view(new TransferUnit(dimension, positions), serverTick);
        var owners = new LinkedHashSet<Owner>();
        for (var member : view.members().values()) {
            if (member.reservation().isPresent()) {
                return new Deferral(DeferralOutcome.UNRESOLVED, Set.of(), Set.of());
            }
            owners.add(member.ownership().owner());
        }
        return new Deferral(owners.size() > 1 ? DeferralOutcome.DEFER : DeferralOutcome.PROCEED, chunks, owners);
    }

    /** The cells the operation changes: the base, the head, every move endpoint and every destroyed cell. */
    private static Set<Position> affected(Footprint footprint) {
        var positions = new LinkedHashSet<Position>();
        positions.add(footprint.base());
        positions.add(footprint.head());
        for (var move : footprint.moves()) {
            positions.add(move.source());
            positions.add(move.destination());
        }
        positions.addAll(footprint.destroyed());
        return positions;
    }

    /** The one-step move a piston performs, published only when it spans this boundary. */
    private static void movement(Boundary boundary, Position source, Position destination, List<Dependency> edges) {
        if (!spans(boundary, source, destination)) return;
        edges.add(new Dependency(Kind.MOVEMENT, List.of(Node.block(source), Node.block(destination))));
    }

    /** A stationary observer whose watched face points at an affected cell depends on that cell's change. */
    private void watch(Bands bands, Boundary boundary, Position position, Set<Position> affected,
                       List<Dependency> edges) {
        for (var face : FACES) {
            var observer = step(position, face);
            if (observer == null || !inside(bands, observer) || affected.contains(observer)) continue;
            var state = BandSteps.state(bands, bands.stateAt(observer), resolver);
            if (!state.is(Blocks.OBSERVER)) continue;
            if (!position.equals(step(observer, facing(state)))) continue;
            if (!spans(boundary, position, observer)) continue;
            edges.add(new Dependency(Kind.UPDATE, List.of(Node.block(position), Node.block(observer))));
        }
    }

    /** The proposal carries every cell the operation needs; an incomplete one refuses in one type. */
    private static void requireComplete(Footprint footprint) {
        if (footprint == null || footprint.base() == null || footprint.head() == null) throw new IncompleteProposal();
        for (var move : footprint.moves()) {
            if (move.source() == null || move.destination() == null) throw new IncompleteProposal();
        }
        for (var position : footprint.destroyed()) {
            if (position == null) throw new IncompleteProposal();
        }
    }

    private static boolean inside(Bands bands, Position position) {
        if (position.y() < bands.minY() || aboveBand(bands, position)) return false;
        var boundary = bands.boundary();
        return boundary.includes(boundary.first(), position) || boundary.includes(boundary.second(), position);
    }

    /**
     * Whether the cell sits at or above the band's exclusive height. A cell there cannot reach this rule: the index
     * refuses a proposal cell outside the dimension's height before the rule runs, and a band summary cannot carry one
     * at all, so no input distinguishes this comparison from a strict one. The gate excludes this helper alone; the
     * lower bound stays in {@link #inside} with the rest of the decision.
     */
    private static boolean aboveBand(Bands bands, Position position) {
        return position.y() >= bands.maxYExclusive();
    }

    /** Whether the two cells are the two chunks of this boundary, in either order. */
    private static boolean spans(Boundary boundary, Position from, Position to) {
        var source = chunk(from);
        var destination = chunk(to);
        return (source.equals(boundary.first()) && destination.equals(boundary.second()))
                || (source.equals(boundary.second()) && destination.equals(boundary.first()));
    }

    private static Chunk chunk(Position position) {
        return new Chunk(position.x() >> 4, position.z() >> 4);
    }

    /**
     * The y a face steps to. A vertical step keeps the cell in the same chunk as the one it watches, and a watch edge
     * is published only when {@link #spans} holds for the two cells, so no vertical observer can ever produce an edge
     * and this term cannot change an output. The gate excludes this helper alone; the x and z arithmetic stay in
     * {@link #step} and are killed.
     */
    private static long steppedY(Position origin, Direction face) {
        return (long) origin.y() + face.getStepY();
    }

    /** A face-adjacent step, or null when the coordinate would wrap. */
    private static Position step(Position origin, Direction face) {
        long x = (long) origin.x() + face.getStepX();
        long y = steppedY(origin, face);
        long z = (long) origin.z() + face.getStepZ();
        if (x != (int) x || y != (int) y || z != (int) z) return null;
        var target = new Position((int) x, (int) y, (int) z);
        return origin.isFaceAdjacent(target) ? target : null;
    }

    private static Direction facing(BlockState state) {
        return state.getValue(ObserverBlock.FACING);
    }
}
