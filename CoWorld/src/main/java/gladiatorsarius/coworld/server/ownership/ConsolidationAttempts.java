package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.HistoryBoundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Abort;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.HeldMember;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Detached, owner-thread bookkeeping. None of these values proves a native action or grants tick authority. */
final class ConsolidationAttempts {
    /** The ledger incarnation fences process restarts; the sequence shares the ordinary offer ID space. */
    record Id(UUID incarnation, long sequence) {}

    /** Whole histories selected by the server owner thread from the authoritative current scope. Never peer-trimmed. */
    record Scope(Map<History, CompletedCycles.Frontier> histories, Set<History> paused) {
        Scope {
            histories = Map.copyOf(histories);
            paused = Set.copyOf(paused);
        }
    }

    record Source(Id id, Offer offer, Map<History, CompletedCycles.Frontier> histories) {}
    record Group(Id id, ConsolidationHold hold, long grantedAt, Map<Owner, Source> sources, Ownership destination) {}
    record Endpoint(Group group, Source source, StopAttemptBinding binding) {}
    record Cancellation(Endpoint endpoint, Abort abort) {}

    record Stopped(FinalState state, Map<History, Long> historyTicks) {}
    record CommitPlan(Group group, long serverTick, Map<Owner, Stopped> installed) {}

    /** Only the trusted owner-thread path can attest the entire plan was committed natively. */
    record NativeCommit(CommitPlan plan) {}

    /** Exact terminal observations from the trusted endpoint path, not packet-level cancel replies. */
    sealed interface CancelEvidence {
        record Suppressed() implements CancelEvidence {}
        record Disarmed() implements CancelEvidence {}
        record Resumed(FinalState from) implements CancelEvidence {}
    }

    /** Separate native recovery; the old session's ability to publish and stop work must be revoked. */
    record Reclaim(Endpoint endpoint, Ownership ownership, Boundary installed) {}

    enum Terminal { CANCELED, RECLAIMED }

    static final class Progress {
        Endpoint endpoint;
        boolean registered;
        Stopped stopped;
        boolean installed;
        Terminal terminal;
    }

    final Group group;
    final Map<Owner, Progress> progress = new HashMap<>();
    boolean stopsRequested;
    boolean aborting;
    CommitPlan plan;

    ConsolidationAttempts(Group group) {
        this.group = group;
        group.sources().keySet().forEach(owner -> progress.put(owner, new Progress()));
    }

    /** Validate coverage against the held generation, ledger floors and destination preparation. */
    static boolean covers(String dimension, Map<ChunkPos, HeldMember> held, Scope scope,
                          Map<History, HistoryBoundary> ready) {
        if (ready != null && !ready.keySet().equals(scope.histories().keySet())) return false;
        var seen = new HashSet<ChunkPos>();
        for (var entry : scope.histories().entrySet()) {
            var history = entry.getKey();
            var frontier = entry.getValue();
            if (!dimension.equals(history.dimension()) || scope.paused().contains(history)
                    || !frontier.entityGroups().isEmpty() || frontier.chunks().isEmpty()
                    || frontier.tick() >= Long.MAX_VALUE - 1) return false;
            var prepared = ready == null ? null : ready.get(history);
            if (prepared != null && prepared.versions().size() != frontier.chunks().size()) return false;
            for (var member : frontier.chunks().entrySet()) {
                if (!dimension.equals(member.getKey().dimension())) return false;
                var pos = position(member.getKey());
                var old = held.get(pos);
                if (old == null || old.ownership().generation() != frontier.generation() || !seen.add(pos)) return false;
                var current = new Frontier(frontier.tick(), member.getValue().version());
                if (old.floor() != null && !current.atOrAfter(old.floor())) return false;
                if (prepared != null) {
                    var version = prepared.versions().get(pos);
                    if (version == null || !current.atOrAfter(new Frontier(prepared.completedTick(), version))) return false;
                }
            }
        }
        return seen.size() == held.size();
    }

    /** Check the actual next completed M separately for each whole history; do not derive a shared M. */
    static Optional<Stopped> checkedStop(Source source, FinalState state) {
        if (!coversMembers(source, state.boundary())
                || !source.offer().unit().chunks().equals(state.lastCompletedTicksAtStop().keySet())) {
            return Optional.empty();
        }
        var ticks = new HashMap<History, Long>();
        for (var entry : source.histories().entrySet()) {
            var history = entry.getValue();
            for (var member : history.chunks().entrySet()) {
                var pos = position(member.getKey());
                var actual = state.boundary().chunks().get(pos);
                long predecessor = state.lastCompletedTicksAtStop().get(pos);
                if (predecessor < history.tick() || actual.completedTick() == Long.MAX_VALUE
                        || actual.completedTick() - 1 != predecessor
                        || !actual.atOrAfter(new Frontier(history.tick(), member.getValue().version()))) {
                    return Optional.empty();
                }
                var prior = ticks.putIfAbsent(entry.getKey(), actual.completedTick());
                if (prior != null && prior != actual.completedTick()) return Optional.empty();
            }
        }
        return Optional.of(new Stopped(state, Map.copyOf(ticks)));
    }

    /** Reclaim may predate an uninstalled marker, but never the latest verified installation. */
    static boolean newerReclaim(Source source, Ownership ownership, Boundary installed, Stopped installedFinal) {
        if (ownership == null || ownership.owner() != OwnershipLedger.RealServer.INSTANCE
                || !coversMembers(source, installed)) return false;
        for (var history : source.histories().values()) {
            if (ownership.generation() <= history.generation()) return false;
            long tick = -1;
            for (var member : history.chunks().entrySet()) {
                var pos = position(member.getKey());
                var frontier = installed.chunks().get(pos);
                var floor = installedFinal == null ? new Frontier(history.tick(), member.getValue().version())
                        : installedFinal.state().boundary().chunks().get(pos);
                if (frontier.completedTick() == Long.MAX_VALUE || !frontier.atOrAfter(floor)
                        || (tick >= 0 && tick != frontier.completedTick())) return false;
                tick = frontier.completedTick();
            }
        }
        return true;
    }

    private static boolean coversMembers(Source source, Boundary boundary) {
        return boundary != null && source.offer().unit().chunks().equals(boundary.chunks().keySet());
    }

    private static ChunkPos position(CompletedCycles.Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
