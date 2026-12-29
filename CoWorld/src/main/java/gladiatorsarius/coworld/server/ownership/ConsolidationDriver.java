package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner.Plan;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Turns a topology change into a consolidation decision.
 *
 * <p>docs/redstone.md and docs/multi-client-arbitration.md keep a whole redstone set under one owner. When a border
 * starts conducting, two sets become one; when it stops, one set becomes two. The classifier decides what the
 * resulting sets are and which of them span more than one owner, and this driver holds those units for a bounded time
 * so no claim can split the set again while it is being brought back under one owner. It reserves and expires only:
 * the transfer itself stays with the handover path, which is the only thing that may move a member.
 *
 * <p>Nothing here runs while offloading is off, because the server installs the listener only then. Server thread
 * only, like the topology, the ledger and the classifier it reads.
 */
public final class ConsolidationDriver {
    /** How long one resulting unit is held. Long enough for a hand-back to be decided, short enough to never pin a set. */
    public static final int HOLD_TICKS = 40;

    private final OwnershipLedger ledger;
    private final int maxSetChunks;
    private final Map<Identifier, TopologyChangeDecision> decisions = new HashMap<>();
    private final List<ConsolidationHold> holds = new ArrayList<>();

    public ConsolidationDriver(OwnershipLedger ledger, int maxSetChunks) {
        this.ledger = Objects.requireNonNull(ledger);
        if (maxSetChunks <= 0) throw new IllegalArgumentException("non-positive set cap");
        this.maxSetChunks = maxSetChunks;
    }

    /**
     * One boundary changed connectivity. The caller supplies the topology the bands belong to, the two accepted bands
     * that decided it and the current verified tick; the completed revisions come from the topology itself, so the
     * classifier checks the same stamps the graph holds.
     */
    public void boundaryChanged(BorderTopology topology, String dimensionKey, Boundary boundary, Summary first,
                                Summary second, long serverTick) {
        var dimension = Identifier.tryParse(dimensionKey);
        var graph = dimension == null ? null : topology.graph(dimensionKey);
        if (dimension == null || graph == null) {
            return;
        }
        var completedRevisions = new HashMap<Chunk, Revision>();
        for (var chunk : List.of(boundary.first(), boundary.second())) {
            var revision = topology.revision(dimensionKey, chunk);
            if (revision == null) {
                return;
            }
            completedRevisions.put(chunk, revision);
        }
        var decision = decisions.computeIfAbsent(dimension,
            key -> new TopologyChangeDecision(key, graph, ledger, maxSetChunks));
        var plan = ConsolidationSourcePlanner.plan(decision, boundary, first, second, completedRevisions, serverTick);
        if (plan.consolidations().isEmpty()) {
            return;
        }
        for (var unit : plan.consolidations().keySet()) {
            hold(unit, plan, serverTick);
        }
    }

    /** Expires every hold whose deadline passed, so a set is never pinned for longer than one decision needs. */
    public void tick(long now) {
        if (holds.isEmpty()) {
            return;
        }
        holds.removeIf(hold -> ledger.expireConsolidation(hold, now).isPresent());
    }

    /** How many resulting units this driver currently holds, for a caller that reports it. */
    public int held() {
        return holds.size();
    }

    private void hold(TransferUnit unit, Plan plan, long serverTick) {
        var sources = plan.consolidations().get(unit);
        if (sources == null) {
            return;
        }
        var expected = new HashMap<ChunkPos, Ownership>();
        sources.remote().forEach((owner, members) -> members.forEach((position, generation) ->
            expected.put(position, new Ownership(owner, generation))));
        sources.local().forEach((position, generation) ->
            expected.put(position, new Ownership(RealServer.INSTANCE, generation)));
        var hold = ledger.reserveConsolidation(unit, expected, serverTick).orElse(null);
        if (hold == null) {
            return;
        }
        holds.add(hold);
        CoWorldLog.debug("[redstone] consolidation held unit={} owners={} members={} until={}",
            unit.chunks().size(), sources.remote().size() + (sources.local().isEmpty() ? 0 : 1),
            unit.chunks().size(), serverTick + HOLD_TICKS);
    }
}
