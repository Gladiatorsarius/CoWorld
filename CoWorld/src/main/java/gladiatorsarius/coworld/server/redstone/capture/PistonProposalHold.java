package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The boundaries one resolved piston proposal holds, so a band is never published as a completed summary while the
 * move it depends on is still pending.
 *
 * <p>docs/redstone.md keeps a piston move out of the band-summary families: the move is a single pending proposal, and
 * until it completes the bands it touches describe a state that is about to change. A boundary in this hold is
 * therefore held unresolved instead of published, and the hold expires on its own, so a move that never completes
 * costs a few refused boundaries and never a wrong set.
 *
 * <p>The static entry point exists because the mixin that calls it cannot hold an instance. It does nothing until
 * {@link #install} runs and nothing again after {@link #clear}. Server thread only.
 */
public final class PistonProposalHold {
    /** How long one proposal holds its boundaries. A piston move finishes within a few ticks. */
    public static final int HOLD_TICKS = 4;

    private static volatile PistonProposalHold installed;

    private final Map<Held, Long> held = new HashMap<>();
    /**
     * The footprint the adapter proved for each pending proposal, keyed by the boundaries it names, on the same expiry
     * as the hold itself. Keyed per boundary so two pistons resolving in one tick keep their own footprints.
     */
    private final Map<Held, Proven> proven = new HashMap<>();
    private long now;

    /** Makes the native entry point report to this hold. Call once the border capture exists. */
    public static void install(PistonProposalHold hold) {
        installed = hold;
    }

    /** Stops reporting, so a stopped server holds nothing. */
    public static void clear() {
        installed = null;
    }

    /** The installed hold, or null while the server has none. */
    public static PistonProposalHold installed() {
        return installed;
    }

    /** One boundary a proposal holds, in the dimension it was captured in. */
    public record Held(String dimension, Boundary boundary) {
    }

    /** One proven proposal, kept exactly as long as the boundaries it holds. */
    private record Proven(VanillaPistonMoveFootprint.Footprint footprint, long until) {
    }

    /**
     * Keeps the footprint the adapter proved for the proposal that was just resolved, so the bands the move touches
     * are evaluated with the family it belongs to instead of refusing them for a proposal they cannot see. A refused
     * proposal stores nothing, and the boundaries it holds are still held, so the family is not consulted for them.
     */
    public static void proven(String dimension, VanillaPistonMoveFootprint.Result result, long now) {
        var hold = installed;
        if (hold == null || dimension == null
                || !(result instanceof VanillaPistonMoveFootprint.Footprint footprint)) {
            return;
        }
        long until = now + HOLD_TICKS;
        for (var boundary : footprint.bands().keySet()) {
            hold.proven.put(new Held(dimension, boundary), new Proven(footprint, until));
        }
    }

    /** The proven footprint naming this boundary, or null when no pending proposal touches it. */
    public static VanillaPistonMoveFootprint.Footprint proposalFor(String dimension, Boundary boundary) {
        var hold = installed;
        return hold == null ? null : hold.proposal(dimension, boundary);
    }

    VanillaPistonMoveFootprint.Footprint proposal(String dimension, Boundary boundary) {
        if (proven.isEmpty() || dimension == null || boundary == null) {
            return null;
        }
        var stored = proven.get(new Held(dimension, boundary));
        return stored == null || stored.until() <= now ? null : stored.footprint();
    }

    /**
     * One resolved native proposal: the piston, its facing, the direction it pushes and both lists the resolver
     * completed. The cells the move changes are the base, the head, every pushed block and its destination, and every
     * destroyed cell; each one holds the boundaries its own chunk band belongs to.
     */
    public static void resolved(Level level, BlockPos base, Direction facing, Direction pushDirection,
                                List<BlockPos> toPush, List<BlockPos> toDestroy, long now) {
        var hold = installed;
        if (hold == null || level == null || base == null || facing == null || pushDirection == null
                || toPush == null || toDestroy == null) {
            return;
        }
        hold.record(level, base, facing, pushDirection, toPush, toDestroy, now);
    }

    /**
     * Ages the hold, dropping every proposal whose move has had its ticks.
     *
     * @return the boundaries the hold released, so the caller can mark them for a capture again: the last capture
     *         refused them, and a refused boundary is only read again when something marks it
     */
    public List<Held> advance(long now) {
        this.now = now;
        proven.entrySet().removeIf(entry -> entry.getValue().until() <= now);
        if (held.isEmpty()) {
            return List.of();
        }
        var released = new ArrayList<Held>();
        for (var entry : held.entrySet()) {
            if (entry.getValue() <= now) {
                released.add(entry.getKey());
            }
        }
        if (released.isEmpty()) {
            return List.of();
        }
        held.entrySet().removeIf(entry -> entry.getValue() <= now);
        return List.copyOf(released);
    }

    /** Whether a pending proposal holds this boundary. */
    public boolean pending(String dimension, Boundary boundary) {
        if (held.isEmpty() || dimension == null || boundary == null) {
            return false;
        }
        var until = held.get(new Held(dimension, boundary));
        return until != null && until > now;
    }

    /** How many boundaries the hold currently pins, for a caller that reports it. */
    public int size() {
        return held.size();
    }

    void record(Level level, BlockPos base, Direction facing, Direction pushDirection, List<BlockPos> toPush,
                List<BlockPos> toDestroy, long now) {
        this.now = now;
        var dimension = level.dimension().identifier().toString();
        var cells = new HashSet<Position>();
        add(cells, base);
        add(cells, base.relative(facing));
        for (var pushed : toPush) {
            add(cells, pushed);
            add(cells, pushed.relative(pushDirection));
        }
        for (var destroyed : toDestroy) {
            add(cells, destroyed);
        }
        long until = now + HOLD_TICKS;
        int marks = 0;
        for (var cell : cells) {
            var chunk = new Chunk(cell.x() >> 4, cell.z() >> 4);
            for (var boundary : Boundary.around(chunk)) {
                if (!boundary.includes(chunk, cell)) {
                    continue;
                }
                held.put(new Held(dimension, boundary), until);
                marks++;
            }
        }
        CoWorldLog.debug("[redstone] piston proposal holds boundaries cells={} marks={} until={}", cells.size(),
            marks, until);
    }

    private static void add(Set<Position> cells, BlockPos pos) {
        if (pos == null) {
            return;
        }
        cells.add(new Position(pos.getX(), pos.getY(), pos.getZ()));
    }
}
