package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The piston moves this server is holding back, and when each one may be attempted again.
 *
 * <p>docs/redstone.md keeps a move that would join different owners deferred, and the 26.3 piston has no scheduled-tick
 * path to resume from: a move that is refused at its resolved proposal is simply not applied, and nothing asks again.
 * This book is what asks again. A deferred piston is re-triggered through the game's own neighbour path, so the move
 * is resolved and classified again from scratch before it can run - the re-trigger never resumes a half-applied move,
 * because there is no half-applied move to resume.
 *
 * <p>It holds nothing beyond the process. A server stop forgets every deferral, and a deferral never outlives one: the
 * book is cleared with the rest of the per-run state, and a piston that was held when the server stopped simply stays
 * where it is until the world next asks it to move, exactly as it would after any other stop.
 *
 * <p>Every entry is bounded twice: by how long one deferral may live (the ledger's own handover offer timeout, handed
 * in at install so consolidation has had its chance, and never a tick count of this book's own) and by how many the
 * book holds at once. A piston whose
 * deferral runs out is left unmoved and named at warn level, because holding it for ever would be a contraption that
 * silently stopped working with nothing in the log to say why.
 *
 * <p>Server thread only, like the proposal hold and the verdict book beside it.
 */
public final class PistonMoveDeferrals {
    /** How often one held piston is asked again, so a held move does not cost a resolve every tick. */
    public static final int RETRIGGER_TICKS = 10;
    /** How many deferrals the book holds at once. Reaching it means a contraption is stuck, not that this is normal. */
    public static final int MAX_DEFERRALS = 256;

    private static volatile PistonMoveDeferrals installed;

    private final Map<Held, Deferred> deferred = new LinkedHashMap<>();
    private final long maxDeferralTicks;

    private PistonMoveDeferrals(long maxDeferralTicks) {
        this.maxDeferralTicks = maxDeferralTicks;
    }

    /** One held piston in one dimension. */
    private record Held(String dimension, BlockPos position) {
    }

    /** One held move: where it points, when it was first held, and when it was last asked again. */
    private record Deferred(Direction direction, long since, long lastAsked, int attempts) {
    }

    /**
     * Starts holding deferred moves. Call where the ownership ledger exists, so a book is never on without it.
     *
     * @param maxDeferralTicks how long one deferral may live before the move is given up on: the ledger's own handover
     *                         offer timeout, so a hold outlives neither the offer it waits for nor the ledger's answer
     */
    public static void install(long maxDeferralTicks) {
        if (maxDeferralTicks <= 0) throw new IllegalArgumentException("non-positive deferral bound");
        installed = new PistonMoveDeferrals(maxDeferralTicks);
    }

    /** Forgets every deferral, so a stopped server holds nothing. */
    public static void clear() {
        installed = null;
    }

    /** Whether a book exists at all, which is what makes a deferral mean something. */
    public static boolean installed() {
        return installed != null;
    }

    /** Whether the book holds nothing, which is the ordinary case: a caller on a hot path returns here first. */
    public static boolean empty() {
        var deferrals = installed;
        return deferrals == null || deferrals.deferred.isEmpty();
    }

    /**
     * Holds one piston's move, or renews a hold it already has.
     *
     * @return whether the book has room for it; false when it is full, and then the caller lets the move through
     */
    public static boolean defer(String dimension, BlockPos position, Direction direction, long now) {
        var deferrals = installed;
        if (deferrals == null || dimension == null || position == null || direction == null || now < 0) return false;
        return deferrals.hold(dimension, position, direction, now);
    }

    /**
     * The pistons in this dimension whose move may be attempted again now, oldest first.
     *
     * <p>Asking consumes the attempt: a position this returns is not returned again until {@link #RETRIGGER_TICKS}
     * have passed, and one whose deferral has run out is dropped here instead, once.
     */
    public static List<BlockPos> due(String dimension, long now) {
        var deferrals = installed;
        if (deferrals == null || dimension == null || now < 0) return List.of();
        return deferrals.dueIn(dimension, now);
    }

    /**
     * Drops every hold in a dimension that is no longer offloaded: a level no session owns a chunk in has no handover
     * left to wait for, so a hold there would outlive the ownership it was made under.
     */
    public static void releaseDimensionsNotIn(Set<String> offloaded) {
        var deferrals = installed;
        if (deferrals == null || offloaded == null) return;
        deferrals.releaseOthers(offloaded);
    }

    private boolean hold(String dimension, BlockPos position, Direction direction, long now) {
        var key = new Held(dimension, position);
        var held = deferred.get(key);
        if (held != null) {
            // A renewed hold keeps the tick it was first deferred at, so renewing never restarts the clock; the
            // direction is the one this attempt pointed, and the renewal counts as the ask that just happened.
            deferred.put(key, new Deferred(direction, held.since(), now, held.attempts()));
            return true;
        }
        if (deferred.size() >= MAX_DEFERRALS) return false;
        deferred.put(key, new Deferred(direction, now, now, 0));
        return true;
    }

    private void releaseOthers(Set<String> offloaded) {
        deferred.keySet().removeIf(key -> !offloaded.contains(key.dimension()));
    }

    private List<BlockPos> dueIn(String dimension, long now) {
        var due = new ArrayList<BlockPos>();
        var iterator = deferred.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (!entry.getKey().dimension().equals(dimension)) continue;
            var held = entry.getValue();
            if (now - held.since() >= maxDeferralTicks) {
                iterator.remove();
                CoWorldLog.warn("[redstone] piston move given up position={} direction={} attempts={} held_ticks={}",
                    entry.getKey().position(), held.direction(), held.attempts(), now - held.since());
                continue;
            }
            if (now - held.lastAsked() < RETRIGGER_TICKS) continue;
            deferred.put(entry.getKey(),
                new Deferred(held.direction(), held.since(), now, held.attempts() + 1));
            due.add(entry.getKey().position());
        }
        return List.copyOf(due);
    }
}
