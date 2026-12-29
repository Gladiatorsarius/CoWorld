package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.redstone.BandSummary;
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
import java.util.LinkedHashSet;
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
    /**
     * How long a proven proposal stays readable. It has to outlive the hold it was proven under: the release path
     * recaptures the released boundary, and that capture is the one that carries the proposal as its layer.
     */
    public static final int PROPOSAL_TICKS = HOLD_TICKS + 20;
    /**
     * How many proposals one boundary keeps at once. Two pistons on one border are ordinary and both have to reach
     * the evaluation, so they are kept as a list rather than one overwriting the other; the bound is what keeps a
     * pathological tick from growing it without limit. The wire form bounds the same list, so a layer that cannot
     * travel is never built.
     */
    public static final int MAX_PROPOSALS = BandSummary.MAX_PROPOSALS;

    private static volatile PistonProposalHold installed;

    private final Map<Held, Long> held = new HashMap<>();
    /**
     * The footprint the adapter proved for each proposal, keyed by the boundaries it names, so two pistons resolving
     * in one tick keep their own footprints. It outlives the hold on purpose and is dropped when a boundary's
     * evaluation binds it, or when it has sat longer than {@link #PROPOSAL_TICKS}.
     */
    private final Map<Held, List<Proven>> proven = new HashMap<>();
    /**
     * Boundaries whose proposals did not all fit. A move whose footprint was not kept would be missing from the
     * evaluation's edges, so the boundary refuses while this marker is live instead of resolving short a move.
     */
    private final Map<Held, Long> overflowed = new HashMap<>();
    private long now;
    /**
     * The earliest tick at which something this hold keeps can expire, or {@link Long#MAX_VALUE} while it keeps nothing.
     *
     * <p>{@link #advance} runs once per server tick and used to walk all three maps every tick whether or not anything
     * could have expired, allocating a set per tick and a bitset per proven boundary's list on the way. Every entry is
     * added with a deadline it never moves from, so the tick only has to compare the clock with the smallest deadline
     * there is: below it nothing can expire, and the walks are skipped. Adding an entry lowers this bound; only a walk
     * raises it, to the smallest deadline left.
     */
    private long nextExpiry = Long.MAX_VALUE;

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

    /** One proven proposal and the tick it stops being readable at. */
    private record Proven(VanillaPistonMoveFootprint.Footprint footprint, long until) {
    }

    /**
     * Keeps the footprint the adapter proved for the proposal that was just resolved, so the band capture of a
     * boundary the move touches carries it as that summary's proposal layer. A refused proposal stores nothing: the
     * boundaries it holds stay held, and their captures carry no layer.
     */
    public static void proven(String dimension, VanillaPistonMoveFootprint.Result result, long now) {
        var hold = installed;
        if (hold == null || dimension == null
                || !(result instanceof VanillaPistonMoveFootprint.Footprint footprint)) {
            return;
        }
        long until = now + PROPOSAL_TICKS;
        for (var boundary : footprint.bands().keySet()) {
            var key = new Held(dimension, boundary);
            var kept = hold.proven.computeIfAbsent(key, ignored -> new ArrayList<>());
            if (kept.size() >= MAX_PROPOSALS) {
                // Refused rather than dropped: a move missing from the evaluation's edges would publish a boundary
                // short a connection, so the boundary refuses while this marker is live and the overflow is named.
                hold.overflowed.put(key, until);
                hold.arm(until);
                CoWorldLog.warn("[redstone] piston proposal overflow boundary={} kept={} reason=too many on one boundary",
                    boundary, kept.size());
                continue;
            }
            kept.add(new Proven(footprint, until));
            hold.arm(until);
        }
    }

    /** Whether a proposal of this boundary could not be kept, which keeps the boundary unresolved while live. */
    public static boolean overflowed(String dimension, Boundary boundary) {
        var hold = installed;
        if (hold == null || dimension == null || boundary == null) {
            return false;
        }
        var key = new Held(dimension, boundary);
        var until = hold.overflowed.get(key);
        if (until == null) {
            return false;
        }
        if (until <= hold.now) {
            hold.overflowed.remove(key);
            return false;
        }
        return true;
    }

    /**
     * Drops the proven proposal of one boundary, once an evaluation has bound it. The layer describes a move that is
     * in the bands by then, so a later evaluation of the same boundary must not publish it again.
     */
    public static void consumed(String dimension, Boundary boundary) {
        var hold = installed;
        if (hold != null && dimension != null && boundary != null) {
            var key = new Held(dimension, boundary);
            hold.proven.remove(key);
            hold.overflowed.remove(key);
        }
    }

    /** Every proven footprint naming this boundary, empty when no proposal is waiting for its capture. */
    public static List<VanillaPistonMoveFootprint.Footprint> proposalsFor(String dimension, Boundary boundary) {
        var hold = installed;
        return hold == null ? List.of() : hold.proposals(dimension, boundary);
    }

    List<VanillaPistonMoveFootprint.Footprint> proposals(String dimension, Boundary boundary) {
        if (proven.isEmpty() || dimension == null || boundary == null) {
            return List.of();
        }
        var stored = proven.get(new Held(dimension, boundary));
        if (stored == null) {
            return List.of();
        }
        var live = new ArrayList<VanillaPistonMoveFootprint.Footprint>(stored.size());
        for (var proposal : stored) {
            if (proposal.until() > now) live.add(proposal.footprint());
        }
        return List.copyOf(live);
    }

    /**
     * One resolved native proposal: the piston, its facing, the direction it pushes and both lists the resolver
     * completed. The cells the move changes are the base, the head, every pushed block and its destination, and every
     * destroyed cell; each one holds the boundaries its own chunk band belongs to.
     */
    public static boolean resolved(Level level, BlockPos base, Direction facing, Direction pushDirection,
                                List<BlockPos> toPush, List<BlockPos> toDestroy, long now) {
        var hold = installed;
        if (hold == null || level == null || base == null || facing == null || pushDirection == null
                || toPush == null || toDestroy == null) {
            return false;
        }
        return hold.record(level, base, facing, pushDirection, toPush, toDestroy, now) > 0;
    }

    /**
     * Ages the hold, dropping every proposal whose move has had its ticks.
     *
     * @return the boundaries the hold released, so the caller can mark them for a capture again: the last capture
     *         refused them, and a refused boundary is only read again when something marks it
     */
    public List<Held> advance(long now) {
        this.now = now;
        // Nothing this hold keeps can expire before the earliest deadline it holds, so a tick below that bound is one
        // comparison instead of three walks over state that cannot have changed.
        if (now < nextExpiry) {
            return List.of();
        }
        proven.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(proposal -> proposal.until() <= now);
            return entry.getValue().isEmpty();
        });
        var released = new LinkedHashSet<Held>();
        for (var entry : held.entrySet()) {
            if (entry.getValue() <= now) {
                released.add(entry.getKey());
            }
        }
        held.entrySet().removeIf(entry -> entry.getValue() <= now);
        // An overflow marker that expires is a refusal that has outlived its cause: the boundary was refused for a
        // move the hold could not keep, and only a recapture reads it again. So it is released like a held boundary.
        for (var entry : overflowed.entrySet()) {
            if (entry.getValue() <= now) {
                released.add(entry.getKey());
            }
        }
        overflowed.entrySet().removeIf(entry -> entry.getValue() <= now);
        nextExpiry = earliestExpiry();
        return released.isEmpty() ? List.of() : List.copyOf(released);
    }

    /** Lowers the tick the next {@link #advance} has to walk at, for an entry that was just kept. */
    private void arm(long until) {
        if (until < nextExpiry) {
            nextExpiry = until;
        }
    }

    /** The smallest deadline this hold still keeps, which is the tick its next walk is due at. */
    private long earliestExpiry() {
        long earliest = Long.MAX_VALUE;
        for (var until : held.values()) {
            earliest = Math.min(earliest, until);
        }
        for (var until : overflowed.values()) {
            earliest = Math.min(earliest, until);
        }
        for (var proposals : proven.values()) {
            for (var proposal : proposals) {
                earliest = Math.min(earliest, proposal.until());
            }
        }
        return earliest;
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

    int record(Level level, BlockPos base, Direction facing, Direction pushDirection, List<BlockPos> toPush,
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
                arm(until);
                marks++;
            }
        }
        CoWorldLog.debug("[redstone] piston proposal holds boundaries cells={} marks={} until={}", cells.size(),
            marks, until);
        return marks;
    }

    private static void add(Set<Position> cells, BlockPos pos) {
        if (pos == null) {
            return;
        }
        cells.add(new Position(pos.getX(), pos.getY(), pos.getZ()));
    }
}
