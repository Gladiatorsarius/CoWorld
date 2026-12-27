package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Scope;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.HeldMember;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.world.level.ChunkPos;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Projects installed cycle metadata for one proposed remote source partition. */
final class ConsolidationScopeProjection {
    private ConsolidationScopeProjection() {}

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
