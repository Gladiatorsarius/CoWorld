package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Turns one source's prepared observation into the ledger's preparation evidence for an exact consolidation hold, and
 * answers the receipt for it.
 *
 * <p>docs/redstone.md's preparation transport: the source reports the boundary it staged the destination at, and the
 * real server answers with the receipt for that exact observation. The ledger's evidence is the pair of observations -
 * what the source completed and what the destination applied - so both are built here from facts this server already
 * holds: a member's generation comes from the hold, never from the peer, and the applied side comes from the
 * destination's own installed scope, never from the message. The ledger compares the two, so a receipt means the
 * destination really is at the state the source prepared.
 *
 * <p>This records evidence only. It reserves nothing, stops nothing, installs nothing, commits nothing and authorizes
 * nothing; {@code beginConsolidation} is what may use it, and that is the next step. A retransmitted observation is
 * answered from the receipt already in hand, because the ledger refuses a second, different receipt for one source.
 *
 * <p>Owner thread only, like the ledger it writes to.
 */
public final class ConsolidationPreparation {
    private final OwnershipLedger ledger;
    private final Map<Held, ConsolidationReadiness.Receipt> receipts = new HashMap<>();

    public ConsolidationPreparation(OwnershipLedger ledger) {
        this.ledger = ledger;
    }

    /** One source's observation of one hold, which is the identity a retry arrives with. */
    private record Held(ConsolidationHold hold, SubServer source) {
    }

    /**
     * Records the observation and returns the receipt to send back.
     *
     * @param applied the destination's own installed scope for this session, read on this thread; never the message's
     * @return the receipt, or empty when the observation does not describe this hold, the destination is not at that
     *         state, or a different observation was already recorded for this source
     */
    public Optional<ConsolidationPackets.Applied> record(ConsolidationHold hold, SubServer source,
                                                         ConsolidationPackets.Prepared prepared,
                                                         CompletedCycles.InstalledScope applied, long now) {
        if (hold == null || source == null || prepared == null || applied == null || now < 0) return Optional.empty();
        var completed = completed(hold, source, prepared);
        if (completed.isEmpty()) return Optional.empty();
        var key = new Held(hold, source);
        var prior = receipts.get(key);
        if (prior != null) {
            // The same observation again: answer it, so a lost receipt does not become a lost hold.
            return prior.completed().equals(completed.get()) ? Optional.of(receipt(hold)) : Optional.empty();
        }
        var readiness = ledger.bindConsolidationReadiness(hold).orElse(null);
        if (readiness == null) return Optional.empty();
        var destination = destination(hold, source, applied);
        if (destination.isEmpty()) return Optional.empty();
        var receipt = new ConsolidationReadiness.Receipt(completed.get(), destination.get());
        if (!readiness.recordPrepared(receipt)) return Optional.empty();
        receipts.put(key, receipt);
        return Optional.of(receipt(hold));
    }

    private static ConsolidationPackets.Applied receipt(ConsolidationHold hold) {
        return new ConsolidationPackets.Applied(hold.unit().dimension(), hold.members().keySet(), true);
    }

    /** The source's own claim, with the generation supplied by the hold rather than by the peer. */
    private static Optional<ConsolidationReadiness.Observation> completed(ConsolidationHold hold, SubServer source,
                                                                         ConsolidationPackets.Prepared prepared) {
        var members = hold.members();
        var histories = new HashMap<History, ConsolidationReadiness.HistoryBoundary>();
        Set<ChunkPos> seen = new HashSet<>();
        for (var history : prepared.histories()) {
            if (!hold.unit().dimension().equals(history.dimension())) return Optional.empty();
            var versions = new HashMap<ChunkPos, Long>();
            long generation = -1;
            for (var member : history.versions().entrySet()) {
                var held = members.get(member.getKey());
                if (held == null || !source.equals(held.ownership().owner()) || !seen.add(member.getKey())) {
                    return Optional.empty();
                }
                if (generation < 0) {
                    generation = held.ownership().generation();
                } else if (generation != held.ownership().generation()) {
                    // One history shares a generation; a partition that mixes them is not one observation.
                    return Optional.empty();
                }
                versions.put(member.getKey(), member.getValue());
            }
            histories.put(new History(history.dimension().toString(), history.id()),
                    new ConsolidationReadiness.HistoryBoundary(generation, history.completedTick(), versions));
        }
        return seen.size() == members.size()
                ? Optional.of(new ConsolidationReadiness.Observation(hold, source, histories)) : Optional.empty();
    }

    /** What the destination actually installed, in the same shape, so equality is a real comparison. */
    private static Optional<ConsolidationReadiness.Observation> destination(ConsolidationHold hold, SubServer source,
                                                                           CompletedCycles.InstalledScope applied) {
        var members = hold.members();
        var histories = new HashMap<History, ConsolidationReadiness.HistoryBoundary>();
        Set<ChunkPos> seen = new HashSet<>();
        for (var entry : applied.frontiers().entrySet()) {
            var history = entry.getKey();
            var frontier = entry.getValue();
            if (!hold.unit().dimension().toString().equals(history.dimension())) continue;
            var versions = new HashMap<ChunkPos, Long>();
            for (var member : frontier.chunks().entrySet()) {
                var position = new ChunkPos(member.getKey().x(), member.getKey().z());
                if (!members.containsKey(position)) continue;
                versions.put(position, member.getValue().version());
                seen.add(position);
            }
            if (versions.isEmpty()) continue;
            histories.put(history, new ConsolidationReadiness.HistoryBoundary(frontier.generation(), frontier.tick(),
                    versions));
        }
        return seen.size() == members.size()
                ? Optional.of(new ConsolidationReadiness.Observation(hold, source, histories)) : Optional.empty();
    }
}
