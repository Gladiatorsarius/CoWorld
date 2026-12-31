package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint.Footprint;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveRule;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveRule.DeferralOutcome;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * The ownership verdict of every resolved piston proposal, recorded for the boundaries the move touches.
 *
 * <p>docs/redstone.md keeps a move that would join different owners deferred. The proposal is the only moment the
 * move's cells are known before anything changes, so {@link VanillaPistonMoveRule#deferral} is asked here, straight
 * from the native proposal the hold already proved, and its answer is kept per boundary for as long as that
 * proposal's layer stays readable ({@link PistonProposalHold#PROPOSAL_TICKS}).
 *
 * <p>Recording the verdict is what makes the cross-owner case visible to the rest of the server: the band capture
 * that carries the proposal layer names it, and the deferral lane that pauses and resumes the native move reads the
 * same record. The verdict itself authorizes nothing - it is a read of the committed owners at one tick, not a
 * reservation, a pause, a transfer or permission to execute.
 *
 * <p>The static entry point exists because the mixin that calls it cannot hold an instance, exactly as the hold's
 * does. Server thread only.
 */
public final class PistonMoveDeferral {
    /**
     * How long one verdict stays readable. It matches the proposal layer it describes: a layer that is gone has no
     * capture left to bind, and a verdict without a layer would describe a move no band evaluation can see.
     */
    public static final int VERDICT_TICKS = PistonProposalHold.PROPOSAL_TICKS;
    /**
     * How many boundaries keep a verdict at once. A proposal names at most the few boundaries its cells touch, so
     * reaching this means the book was never read again; dropping it costs a debug line, not a decision.
     */
    public static final int MAX_VERDICTS = 256;

    private static volatile PistonMoveDeferral installed;

    private final OwnershipLedger ledger;
    private final Map<Held, Record> verdicts = new HashMap<>();

    private PistonMoveDeferral(OwnershipLedger ledger) {
        this.ledger = ledger;
    }

    /** Makes the native entry point report to this book. Call once the ownership ledger exists. */
    public static void install(OwnershipLedger ledger) {
        installed = ledger == null ? null : new PistonMoveDeferral(ledger);
    }

    /** Stops reporting, so a stopped server keeps no verdict. */
    public static void clear() {
        installed = null;
    }

    /** One boundary a verdict was recorded for, in the dimension the proposal was resolved in. */
    public record Held(String dimension, Boundary boundary) {
    }

    /** One recorded verdict and the tick it stops being readable at. */
    private record Record(DeferralOutcome outcome, int owners, long until) {
    }

    /**
     * Classify one proven proposal and record its verdict on every boundary it names.
     *
     * @return the outcome, or {@code UNRESOLVED} when this server has no book or the proposal cannot be classified,
     *         which is the fail-closed answer and never permission to execute
     */
    public static DeferralOutcome classify(String dimension, Footprint footprint, long now) {
        var deferral = installed;
        if (deferral == null || dimension == null || footprint == null || now < 0) return DeferralOutcome.UNRESOLVED;
        return deferral.record(dimension, footprint, now);
    }

    /**
     * The verdict recorded for this boundary, or null when none is live.
     *
     * @param now the current server tick, so an expired verdict is never read as a current one
     */
    public static DeferralOutcome verdict(String dimension, Boundary boundary, long now) {
        var deferral = installed;
        return deferral == null ? null : deferral.read(dimension, boundary, now);
    }

    private DeferralOutcome record(String dimension, Footprint footprint, long now) {
        var key = Identifier.tryParse(dimension);
        if (key == null) return DeferralOutcome.UNRESOLVED;
        DeferralOutcome outcome;
        int owners = 0;
        try {
            var deferral = VanillaPistonMoveRule.deferral(key, ledger, now, footprint);
            outcome = deferral.outcome();
            owners = deferral.owners().size();
        } catch (VanillaPistonMoveRule.IncompleteProposal incomplete) {
            // A proposal this rule cannot read is a refusal, never a partial answer.
            outcome = DeferralOutcome.UNRESOLVED;
        }
        prune(now);
        long until = now + VERDICT_TICKS;
        for (var boundary : footprint.bands().keySet()) {
            verdicts.put(new Held(dimension, boundary), new Record(outcome, owners, until));
        }
        CoWorldLog.debug("[redstone] piston move deferral outcome={} boundaries={} owners={}", outcome,
            footprint.bands().size(), owners);
        return outcome;
    }

    private DeferralOutcome read(String dimension, Boundary boundary, long now) {
        if (dimension == null || boundary == null) return null;
        var key = new Held(dimension, boundary);
        var record = verdicts.get(key);
        if (record == null) return null;
        if (record.until() <= now) {
            verdicts.remove(key);
            return null;
        }
        return record.outcome();
    }

    private void prune(long now) {
        verdicts.values().removeIf(record -> record.until() <= now);
        if (verdicts.size() >= MAX_VERDICTS) {
            // A tick that resolved more proposals than this book holds is pathological; a stale verdict is worth
            // less than an unbounded map, and the next proposal re-records what it touches.
            verdicts.clear();
        }
    }
}
