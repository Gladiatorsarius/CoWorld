package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Scope;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.HeldMember;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.world.level.ChunkPos;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Projects exact history metadata for proposed consolidation sources. */
final class ConsolidationScopeProjection {
    private ConsolidationScopeProjection() {}

    /**
     * On the serialized owner thread, supply the exact live hold's unit and captured members, the
     * current real-server tick, and the current authoritative receivers keyed by accepted session.
     * If the real server owns members, supply its whole partition's independently captured current
     * local scope for this same hold, or null if unproven. Never derive it from a receiver or the held floors.
     * This checks metadata, not hold liveness, receiver provenance, local capture provenance, readiness,
     * preparation lineage or native stop authority. Do not cache or reuse the candidate as proof.
     */
    static Optional<Map<Owner, Scope>> compose(TransferUnit unit, Map<ChunkPos, HeldMember> held,
                                              Map<SubServer, CompletedCycles> receivers, Scope provenLocal, long now) {
        if (unit == null || held == null || receivers == null || now < 0 || !unit.chunks().equals(held.keySet())) {
            return Optional.empty();
        }
        var partitions = new HashMap<Owner, Map<ChunkPos, HeldMember>>();
        for (var entry : held.entrySet()) {
            var member = entry.getValue();
            if (member == null || member.ownership() == null || member.ownership().owner() == null) {
                return Optional.empty();
            }
            partitions.computeIfAbsent(member.ownership().owner(), ignored -> new HashMap<>())
                    .put(entry.getKey(), member);
        }
        if (partitions.containsKey(RealServer.INSTANCE) != (provenLocal != null)) return Optional.empty();

        var dimension = unit.dimension().toString();
        var result = new HashMap<Owner, Scope>();
        var wholeHistories = new HashSet<History>();
        for (var entry : partitions.entrySet()) {
            var owner = entry.getKey();
            Scope scope;
            if (owner instanceof SubServer source) {
                var receiver = receivers.get(source);
                if (receiver == null || receiver.timedOut(now)) return Optional.empty();
                scope = project(dimension, source, entry.getValue(), receiver).orElse(null);
                if (scope == null) return Optional.empty();
            } else {
                scope = provenLocal;
                if (!scope.paused().isEmpty()
                        || !ConsolidationAttempts.covers(dimension, entry.getValue(), scope, null)) return Optional.empty();
            }
            for (var history : scope.histories().keySet()) {
                if (!wholeHistories.add(history)) return Optional.empty();
            }
            result.put(owner, scope);
        }
        return Optional.of(Map.copyOf(result));
    }

    /**
     * Call on the owner thread with the expected remote session's receiver and proposed held members.
     * The caller still proves the source binding, live hold, preparation lineage and native stop tail.
     * A local RealServer partition needs separate evidence.
     */
    static Optional<Scope> project(String dimension, SubServer source, Map<ChunkPos, HeldMember> held,
                                   CompletedCycles cycles) {
        var installed = cycles.installedScope(source.sessionId());
        if (installed.isEmpty() || held.isEmpty()) return Optional.empty();
        var snapshot = installed.orElseThrow();
        var targets = new HashSet<Chunk>();
        for (var member : held.entrySet()) {
            if (!source.equals(member.getValue().ownership().owner())) return Optional.empty();
            var pos = member.getKey();
            targets.add(new Chunk(dimension, pos.x(), pos.z()));
        }

        var histories = new HashMap<History, Frontier>();
        for (var entry : snapshot.frontiers().entrySet()) {
            if (!Collections.disjoint(targets, entry.getValue().chunks().keySet())) {
                if (snapshot.paused().contains(entry.getKey())) return Optional.empty();
                histories.put(entry.getKey(), entry.getValue());
            }
        }

        // Validate whole, exact coverage, including held floors; readiness is checked when the hold starts.
        var scope = new Scope(histories, Set.of());
        return ConsolidationAttempts.covers(dimension, held, scope, null) ? Optional.of(scope) : Optional.empty();
    }
}
