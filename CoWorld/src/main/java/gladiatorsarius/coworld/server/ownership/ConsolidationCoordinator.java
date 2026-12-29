package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Group;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Takes a live consolidation hold as far as one attempt: readiness, the whole source scope, and the group.
 *
 * <p>docs/redstone.md keeps a resulting set that spans owners under one hold until it is consolidated. Three things
 * have to be true before any source may be asked to stop, and each is the ledger's own check: the hold is live, every
 * remote source has reported the observation it prepared, and every source's admitted scope covers exactly its held
 * members. This asks those questions in that order and starts the attempt only when all three answer.
 *
 * <p>A hold with a member the real server owns does not begin here. The local partition's scope is not proven by any
 * lane yet, and an unproven scope is not an empty one, so the attempt waits rather than claiming the real server has
 * nothing to prepare. Only an all-remote hold reaches a group today.
 *
 * <p>It starts an attempt and nothing else: no offer is sent, no source is stopped, nothing is installed or committed.
 * Owner thread only, like the ledger it writes to.
 */
public final class ConsolidationCoordinator {
    /** Where a session's admitted scope is read from. */
    @FunctionalInterface
    public interface Receivers {
        Optional<CompletedCycles> of(SubServer session);
    }

    private final OwnershipLedger ledger;
    private final ConsolidationDriver holds;
    private final Receivers receivers;
    private final Map<ConsolidationHold, Group> groups = new LinkedHashMap<>();

    public ConsolidationCoordinator(OwnershipLedger ledger, ConsolidationDriver holds, Receivers receivers) {
        this.ledger = Objects.requireNonNull(ledger);
        this.holds = Objects.requireNonNull(holds);
        this.receivers = Objects.requireNonNull(receivers);
    }

    /** One tick: every live hold whose sources have all reported becomes one group. */
    public void tick(long now) {
        var live = holds.holds();
        if (live.isEmpty()) {
            if (!groups.isEmpty()) groups.clear();
            return;
        }
        // A hold that is gone was retired or expired by the ledger; its group is the ledger's to retire, not ours.
        groups.keySet().retainAll(live);
        for (var hold : live) {
            if (groups.containsKey(hold)) continue;
            begin(hold, now).ifPresent(group -> groups.put(hold, group));
        }
    }

    /** The group one hold reached, or empty while it has not reached one. */
    public Optional<Group> group(ConsolidationHold hold) {
        return Optional.ofNullable(groups.get(hold));
    }

    Optional<Group> begin(ConsolidationHold hold, long now) {
        var readiness = ledger.bindConsolidationReadiness(hold).orElse(null);
        // Every remote source has to have reported, or there is nothing to prove the destination is prepared.
        if (readiness == null || readiness.prepared().isEmpty()) return Optional.empty();
        var sources = new HashMap<SubServer, CompletedCycles>();
        for (var member : hold.members().values()) {
            if (!(member.ownership().owner() instanceof SubServer source)) return Optional.empty();
            if (sources.containsKey(source)) continue;
            var cycles = receivers.of(source).orElse(null);
            if (cycles == null) return Optional.empty();
            sources.put(source, cycles);
        }
        var scope = ConsolidationScopeProjection.compose(hold.unit(), hold.members(), sources, null, now)
                .orElse(null);
        if (scope == null) return Optional.empty();
        var group = ledger.beginConsolidation(hold, scope, now).orElse(null);
        if (group == null) return Optional.empty();
        CoWorldLog.debug("[redstone] consolidation began unit={} sources={} members={}",
            hold.unit().chunks().size(), sources.size(), hold.members().size());
        return Optional.of(group);
    }
}
