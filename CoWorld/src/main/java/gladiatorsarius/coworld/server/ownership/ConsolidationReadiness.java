package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.HeldMember;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ReadinessBinding;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;

/** Detached destination preparation bookkeeping. Use only on the ledger's serialized owner thread. */
final class ConsolidationReadiness {
    /** Exact held projection of one history. Its members share a generation and logical tick. */
    record HistoryBoundary(long generation, long completedTick, Map<ChunkPos, Long> versions) {
        HistoryBoundary {
            versions = Map.copyOf(versions);
        }
    }

    /** One immutable observation for an exact hold and remote source session. */
    record Observation(ConsolidationHold hold, SubServer source, Map<History, HistoryBoundary> histories) {
        Observation {
            histories = Map.copyOf(histories);
        }
    }

    /** Local attestation, not a peer message. Reuse the same object for a retry. */
    record Receipt(Observation completed, Observation applied) {}

    /** Point-in-time evidence, not permission to stop or a claim that the frontier is still current. */
    record PreparedRoster(TransferUnit unit, Map<ChunkPos, Long> local,
                          Map<SubServer, Map<History, HistoryBoundary>> remote) {}

    private final ConsolidationHold hold;
    private final String dimension;
    private final Map<ChunkPos, Long> local;
    private final Map<SubServer, Map<ChunkPos, HeldMember>> remote = new HashMap<>();
    private final Map<SubServer, Receipt> receipts = new HashMap<>();
    private boolean active = true;
    private PreparedRoster prepared;

    ConsolidationReadiness(ReadinessBinding binding) {
        hold = binding.hold();
        dimension = hold.unit().dimension().toString();
        var alreadyLocal = new HashMap<ChunkPos, Long>();
        binding.members().forEach((chunk, member) -> {
            if (member.ownership().owner() instanceof SubServer source) {
                remote.computeIfAbsent(source, ignored -> new HashMap<>()).put(chunk, member);
            } else {
                alreadyLocal.put(chunk, member.ownership().generation());
            }
        });
        local = Map.copyOf(alreadyLocal);
    }

    /**
     * The trusted caller must independently certify the source session and completed observation,
     * and obtain the destination observation after applying the complete baseline and all ordered
     * changes through that boundary. Both must describe the same preparation lineage and state,
     * including unchanged members and required input bookkeeping. Metadata equality is necessary,
     * not proof of any of those facts. A lost or replaced staging baseline requires a new hold.
     */
    boolean recordPrepared(Receipt receipt) {
        if (!active || receipt == null) return false;
        var source = receipt.completed();
        var applied = receipt.applied();
        if (source == null || source.hold() != hold || source.source() == null || source == applied) return false;
        var prior = receipts.get(source.source());
        if (prior != null) return prior == receipt;
        var members = remote.get(source.source());
        if (members == null || !covers(members, source.histories()) || !source.equals(applied)) return false;

        receipts.put(source.source(), receipt);
        if (receipts.size() == remote.size()) {
            var frontiers = new HashMap<SubServer, Map<History, HistoryBoundary>>();
            receipts.forEach((owner, accepted) -> frontiers.put(owner, accepted.completed().histories()));
            prepared = new PreparedRoster(hold.unit(), local, Map.copyOf(frontiers));
        }
        return true;
    }

    Optional<PreparedRoster> prepared() {
        return Optional.ofNullable(prepared);
    }

    /** Only the ledger calls this after successful whole-hold retirement. */
    void retire() {
        active = false;
        receipts.clear();
        prepared = null;
    }

    private boolean covers(Map<ChunkPos, HeldMember> members, Map<History, HistoryBoundary> histories) {
        var seen = new HashSet<ChunkPos>();
        for (var entry : histories.entrySet()) {
            var boundary = entry.getValue();
            if (!dimension.equals(entry.getKey().dimension()) || boundary.versions().isEmpty()
                    || boundary.completedTick() < 0) return false;
            for (var chunk : boundary.versions().entrySet()) {
                var held = members.get(chunk.getKey());
                if (held == null || held.ownership().generation() != boundary.generation()
                        || chunk.getValue() < 0 || !seen.add(chunk.getKey())) return false;
                if (held.floor() != null && !new Frontier(boundary.completedTick(), chunk.getValue())
                        .atOrAfter(held.floor())) return false;
            }
        }
        return seen.size() == members.size();
    }
}
