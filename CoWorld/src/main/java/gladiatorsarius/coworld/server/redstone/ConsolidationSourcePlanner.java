package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph.BorderProposal;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision.Outcome;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision.Sample;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static java.util.stream.Collectors.toUnmodifiableMap;

/** Read-only source partitioning for complete resulting units that require consolidation. */
public final class ConsolidationSourcePlanner {
    private ConsolidationSourcePlanner() {}

    /** Source roles, not transfer units or shared logical tick boundaries. */
    public record UnitSources(Map<SubServer, Map<ChunkPos, Long>> remote, Map<ChunkPos, Long> local) {
        public UnitSources {
            remote = remote.entrySet().stream().collect(toUnmodifiableMap(Map.Entry::getKey,
                    entry -> Map.copyOf(entry.getValue())));
            local = Map.copyOf(local);
        }
    }

    /** A point-in-time plan. Neither a classification nor a plan authorizes any action. */
    public record Plan(Outcome outcome, Set<TransferUnit> resultingUnits, Map<TransferUnit, UnitSources> consolidations) {
        public Plan {
            resultingUnits = Set.copyOf(resultingUnits);
            consolidations = Map.copyOf(consolidations);
        }
    }

    /**
     * Invoke under the classifier's real-server serialization and completed-state proof boundary.
     * The classifier checks the whole affected sample and the planner shares that exact ledger read.
     * No topology, reservation, source or destination state is changed.
     */
    public static Plan plan(TopologyChangeDecision decision, Boundary boundary, Summary first, Summary second,
                            Map<Chunk, Revision> completedRevisions, long serverTick) {
        return plan(decision.sample(boundary, first, second, completedRevisions, serverTick));
    }

    /**
     * Corner entry point for one shared-corner edit. The classifier validates both proposals against
     * the graph's current revisions and recomputes the affected components; a caller-built preview is
     * never accepted as authority. Invoke under the same owner-thread serialization, trusted
     * completed-revision and current-tick preconditions as the single-border overload.
     */
    public static Plan plan(TopologyChangeDecision decision, BorderProposal first, BorderProposal second,
                            Map<Chunk, Revision> completedRevisions, long serverTick) {
        return plan(decision.sample(first, second, completedRevisions, serverTick));
    }

    private static Plan plan(Sample sample) {
        var result = sample.result();
        if (result.requiresConsolidation().isEmpty()) {
            return new Plan(result.outcome(), result.resultingUnits(), Map.of());
        }
        var consolidations = new HashMap<TransferUnit, UnitSources>();
        for (var unit : result.requiresConsolidation()) {
            var remote = new HashMap<SubServer, Map<ChunkPos, Long>>();
            var local = new HashMap<ChunkPos, Long>();
            for (var member : unit.chunks()) {
                var ownership = sample.members().get(member).ownership();
                if (ownership.owner() instanceof SubServer source) {
                    remote.computeIfAbsent(source, ignored -> new HashMap<>()).put(member, ownership.generation());
                } else {
                    local.put(member, ownership.generation());
                }
            }
            consolidations.put(unit, new UnitSources(remote, local));
        }
        return new Plan(result.outcome(), result.resultingUnits(), consolidations);
    }
}
