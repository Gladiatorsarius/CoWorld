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
     * Refuse operations that need more than one consolidation. This untimed hold cannot start an attempt.
     * Holding a unit does not publish topology or authorize an operation to resume.
     */
    public Optional<ConsolidationHold> reserve(TransferUnit target, Boundary boundary, Summary first, Summary second,
                                               Map<Chunk, Revision> completedRevisions, long serverTick) {
        return reserve(target, boundary, first, second, completedRevisions, serverTick, false);
    }

    /**
     * Corner entry point for one shared-corner edit. Use on the ledger's owner thread with the same
     * trusted completed-state sample and current tick as the single-border overload. The classifier
     * validates both proposals against the graph's current revisions and recomputes the affected
     * components, so neither an earlier plan nor a caller-built preview or source list is authority.
     * One complete resulting unit only; two or more required consolidations are refused. This untimed
     * hold cannot start an attempt, publish topology or authorize a stop, resume or clock change.
     */
    public Optional<ConsolidationHold> reserve(TransferUnit target, BorderProposal first, BorderProposal second,
                                               Map<Chunk, Revision> completedRevisions, long serverTick) {
        return reserve(target, first, second, completedRevisions, serverTick, false);
    }

    /**
     * Single-border timed hold. On the ledger's owner thread, supply the same exact completed-state
     * proof as for an untimed reservation and the current verified real-server tick. The same tick is
     * used for classification and grant. A grant starts the deadline, not an attempt. Release uses
     * the ledger's consolidation expiry or abort path, not {@link #retire}.
     */
    Optional<ConsolidationHold> reserveTimed(TransferUnit target, Boundary boundary, Summary first, Summary second,
                                            Map<Chunk, Revision> completedRevisions, long serverTick) {
        return reserve(target, boundary, first, second, completedRevisions, serverTick, true);
    }

    /** Shared-corner timed hold, with the same owner-thread, proof, tick and release requirements. */
    Optional<ConsolidationHold> reserveTimed(TransferUnit target, BorderProposal first, BorderProposal second,
                                            Map<Chunk, Revision> completedRevisions, long serverTick) {
        return reserve(target, first, second, completedRevisions, serverTick, true);
    }

    private Optional<ConsolidationHold> reserve(TransferUnit target, Boundary boundary, Summary first, Summary second,
                                               Map<Chunk, Revision> completedRevisions, long serverTick, boolean timed) {
        if (!dimension.equals(target.dimension())) return Optional.empty();
        return hold(target, ConsolidationSourcePlanner.plan(decision, boundary, first, second, completedRevisions,
                serverTick), serverTick, timed);
    }

    private Optional<ConsolidationHold> reserve(TransferUnit target, BorderProposal first, BorderProposal second,
                                               Map<Chunk, Revision> completedRevisions, long serverTick, boolean timed) {
        if (!dimension.equals(target.dimension())) return Optional.empty();
        return hold(target, ConsolidationSourcePlanner.plan(decision, first, second, completedRevisions, serverTick),
                serverTick, timed);
    }

    private Optional<ConsolidationHold> hold(TransferUnit target, Plan plan, long serverTick, boolean timed) {
        if (plan.consolidations().size() != 1) return Optional.empty();
        var sources = plan.consolidations().get(target);
        if (sources == null) return Optional.empty();
        var expected = new HashMap<ChunkPos, Ownership>();
        sources.remote().forEach((owner, members) -> members.forEach((pos, generation) ->
                expected.put(pos, new Ownership(owner, generation))));
        sources.local().forEach((pos, generation) -> expected.put(pos, new Ownership(RealServer.INSTANCE, generation)));
        return timed ? ledger.reserveConsolidation(target, expected, serverTick)
                : ledger.reserveConsolidation(target, expected);
    }

    /** Release an untimed hold explicitly when abandoning it. Timed holds use ledger expiry or abort. */
    public boolean retire(ConsolidationHold hold) {
        return hold != null && dimension.equals(hold.unit().dimension()) && ledger.retireConsolidation(hold);
    }
}
