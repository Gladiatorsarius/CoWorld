package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner.Plan;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph.BorderProposal;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Detached reservation step for one complete resulting redstone unit. */
public final class ConsolidationReservations {
    private final Identifier dimension;
    private final OwnershipLedger ledger;
    private final TopologyChangeDecision decision;

    public ConsolidationReservations(Identifier dimension, RedstoneSetGraph graph, OwnershipLedger ledger,
                                     int maxSetChunks) {
        this.decision = new TopologyChangeDecision(dimension, graph, ledger, maxSetChunks);
        this.dimension = dimension;
        this.ledger = ledger;
    }

    /**
     * Use on the ledger's owner thread. The caller holds the pending operation, verifies it affects only
     * this boundary, and supplies the whole authoritative completed-state sample and current server tick.
     * Recompute that decision here: neither an earlier plan nor caller-selected sources are authority.
     * Refuse operations that need more than one consolidation. Holding a unit does not publish topology,
     * authorize an operation to resume, or start any phase of handover.
     */
    public Optional<ConsolidationHold> reserve(TransferUnit target, Boundary boundary, Summary first, Summary second,
                                               Map<Chunk, Revision> completedRevisions, long serverTick) {
        if (!dimension.equals(target.dimension())) return Optional.empty();
        return hold(target, ConsolidationSourcePlanner.plan(decision, boundary, first, second, completedRevisions,
                serverTick));
    }

    /**
     * Corner entry point for one shared-corner edit. Use on the ledger's owner thread with the same
     * trusted completed-state sample and current tick as the single-border overload. The classifier
     * validates both proposals against the graph's current revisions and recomputes the affected
     * components, so neither an earlier plan nor a caller-built preview or source list is authority.
     * One complete resulting unit only; two or more required consolidations are refused. Holding
     * still publishes no topology and authorizes no stop, resume or clock change.
     */
    public Optional<ConsolidationHold> reserve(TransferUnit target, BorderProposal first, BorderProposal second,
                                               Map<Chunk, Revision> completedRevisions, long serverTick) {
        if (!dimension.equals(target.dimension())) return Optional.empty();
        return hold(target, ConsolidationSourcePlanner.plan(decision, first, second, completedRevisions, serverTick));
    }

    private Optional<ConsolidationHold> hold(TransferUnit target, Plan plan) {
        if (plan.consolidations().size() != 1) return Optional.empty();
        var sources = plan.consolidations().get(target);
        if (sources == null) return Optional.empty();
        var expected = new HashMap<ChunkPos, Ownership>();
        sources.remote().forEach((owner, members) -> members.forEach((pos, generation) ->
                expected.put(pos, new Ownership(owner, generation))));
        sources.local().forEach((pos, generation) -> expected.put(pos, new Ownership(RealServer.INSTANCE, generation)));
        return ledger.reserveConsolidation(target, expected);
    }

    /** Release this local pre-stop hold explicitly when abandoning it; no ordinary offer timer applies. */
    public boolean retire(ConsolidationHold hold) {
        return hold != null && dimension.equals(hold.unit().dimension()) && ledger.retireConsolidation(hold);
    }
}
