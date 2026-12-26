package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.MemberView;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Read-only classification of the resulting sets for one pending boundary replacement. */
public final class TopologyChangeDecision {
    private final Identifier dimension;
    private final String graphDimension;
    private final RedstoneSetGraph graph;
    private final OwnershipLedger ledger;
    private final int maxSetChunks;

    public TopologyChangeDecision(Identifier dimension, RedstoneSetGraph graph, OwnershipLedger ledger,
                                  int maxSetChunks) {
        this.dimension = Objects.requireNonNull(dimension);
        this.graphDimension = dimension.toString();
        this.graph = Objects.requireNonNull(graph);
        this.ledger = Objects.requireNonNull(ledger);
        if (maxSetChunks <= 0) throw new IllegalArgumentException("non-positive set cap");
        this.maxSetChunks = maxSetChunks;
    }

    public enum Outcome { CLASSIFIED, UNRESOLVED_TOPOLOGY, INCOMPLETE_SAMPLE, STALE_SAMPLE, RESERVED }

    /** Refusals expose no candidate membership. A classification is not permission to resume. */
    public record Result(Outcome outcome, Set<TransferUnit> resultingUnits, Set<TransferUnit> requiresConsolidation) {
        public Result {
            resultingUnits = Set.copyOf(resultingUnits);
            requiresConsolidation = Set.copyOf(requiresConsolidation);
        }
    }

    record Sample(Result result, Map<ChunkPos, MemberView> members) {}

    /**
     * The real-server caller supplies exactly the affected members' trusted completed-state revisions
     * and current server tick, and keeps the graph, sample and ledger under one serialization boundary.
     * The caller must establish that the pending operation only affects this boundary. This result
     * does not publish topology, attest state installation, reserve a transfer or authorize a stop or resume.
     */
    public Result classify(Boundary boundary, Summary first, Summary second, Map<Chunk, Revision> completedRevisions,
                           long serverTick) {
        return sample(boundary, first, second, completedRevisions, serverTick).result();
    }

    // Share the verified view with the planner without exposing it in the public classifier API.
    Sample sample(Boundary boundary, Summary first, Summary second, Map<Chunk, Revision> completedRevisions,
                  long serverTick) {
        if (serverTick < 0) throw new IllegalArgumentException("negative server tick");
        var preview = graph.preview(boundary, first, second);
        if (preview.status() != Status.RESOLVED) {
            return refused(preview.status() == Status.STALE ? Outcome.STALE_SAMPLE : Outcome.UNRESOLVED_TOPOLOGY);
        }

        // A replacement can repartition, but cannot change the union of the fully resolved old components.
        int memberCount = 0;
        for (var component : preview.after()) {
            memberCount += component.chunks().size();
            for (var chunk : component.chunks()) {
                if (completedRevisions.get(chunk) == null) return refused(Outcome.INCOMPLETE_SAMPLE);
            }
        }
        if (memberCount != completedRevisions.size()) return refused(Outcome.INCOMPLETE_SAMPLE);

        var expectedByPosition = new HashMap<ChunkPos, Revision>();
        var resultingUnits = new HashSet<TransferUnit>();
        for (var component : preview.after()) {
            var members = new HashSet<ChunkPos>();
            for (var chunk : component.chunks()) {
                var expected = completedRevisions.get(chunk);
                if (!graph.matchesRevision(graphDimension, chunk, expected)) {
                    return refused(Outcome.STALE_SAMPLE);
                }
                var pos = new ChunkPos(chunk.x(), chunk.z());
                expectedByPosition.put(pos, expected);
                members.add(pos);
            }
            resultingUnits.add(new TransferUnit(dimension, members));
        }

        var facts = ledger.view(new TransferUnit(dimension, expectedByPosition.keySet()), serverTick).members();
        boolean reserved = false;
        for (var entry : facts.entrySet()) {
            var pos = entry.getKey();
            var fact = entry.getValue();
            if (fact.ownership().generation() != expectedByPosition.get(pos).generation()) {
                return refused(Outcome.STALE_SAMPLE);
            }
            reserved |= fact.reservation().isPresent();
        }
        if (reserved) return refused(Outcome.RESERVED);

        var consolidate = new HashSet<TransferUnit>();
        for (var unit : resultingUnits) {
            if (requiresConsolidation(unit, facts)) consolidate.add(unit);
        }
        return new Sample(new Result(Outcome.CLASSIFIED, resultingUnits, consolidate), facts);
    }

    private boolean requiresConsolidation(TransferUnit unit, Map<ChunkPos, MemberView> facts) {
        Owner firstOwner = null;
        boolean oversized = unit.chunks().size() > maxSetChunks;
        for (var pos : unit.chunks()) {
            var owner = facts.get(pos).ownership().owner();
            if ((oversized && owner instanceof SubServer) || (firstOwner != null && !firstOwner.equals(owner))) {
                return true;
            }
            firstOwner = owner;
        }
        return false;
    }

    private static Sample refused(Outcome outcome) {
        return new Sample(new Result(outcome, Set.of(), Set.of()), Map.of());
    }
}
