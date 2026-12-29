package gladiatorsarius.coworld.server.arbitration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Proposal;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/** Detached reservation step. Use one instance for the ledger's rounds, on its serialized owner thread. */
public final class ArbitrationRoundReservations {
    private final OwnershipLedger ledger;
    private final Map<Identifier, LedgerBackedArbitration> dimensions;
    private long closedTick = -1;
    /** The candidate list whose uniqueness was last answered, so one round checks one list. */
    private List<Claimant> checkedCandidates;
    private boolean checkedUnique;
    /** Scratch state for one round's validation, kept so a round over many units reuses its collections. */
    private final Map<Identifier, Set<ChunkPos>> claimedChunks = new HashMap<>();

    public ArbitrationRoundReservations(OwnershipLedger ledger, ClaimArbiter arbiter,
                                        Map<Identifier, RedstoneSetGraph> graphs) {
        this.ledger = Objects.requireNonNull(ledger);
        Objects.requireNonNull(arbiter);
        var views = new HashMap<Identifier, LedgerBackedArbitration>();
        graphs.forEach((dimension, graph) -> views.put(dimension, new LedgerBackedArbitration(dimension, graph, ledger, arbiter)));
        dimensions = Map.copyOf(views);
    }

    /**
     * The caller attests that this is the entire authoritative end-of-tick sample, with the same
     * session and position facts across units, and that no topology join is pending. The current
     * resolved graph cannot attest to pending operations or omitted candidates. Supply one sample
     * per exact unit, including all claimants for it. Keep the sample, the graphs and this ledger
     * under the same owner-thread boundary and do not skip an earlier unprocessed round.
     */
    public record Round(long tick, boolean verifiedCompleteAndJoinFree, List<Sample> units) {
        public Round {
            units = List.copyOf(units);
        }
    }

    /**
     * Close the current round once and return its actual ledger offers, in unit-sample order.
     * Malformed, out-of-order or ID-capacity-rejected rounds leave the cursor and ledger unchanged.
     * A rejected round returns empty; a closed round with no offers returns a present empty list.
     * A future caller must handle the offers in this tick. This starts the ledger timeout only;
     * it sends nothing, never advances a handover phase and grants no tick permission.
     */
    public Optional<List<Offer>> reserve(Round round) {
        if (round.tick <= closedTick || !round.verifiedCompleteAndJoinFree || !validUnits(round)) {
            return Optional.empty();
        }
        var winners = new ArrayList<Proposal>();
        for (var sample : round.units) {
            var unit = sample.unit();
            var winner = dimensions.get(unit.dimension()).rankWinner(unit.chunks().iterator().next(), sample);
            if (winner != null) winners.add(winner);
        }
        // Check the whole batch before the first write. Independent units cannot consume one
        // another's reservations, and only this owner thread can consume the checked ID capacity.
        if (!ledger.hasOfferIdCapacity(winners.size())) return Optional.empty();
        var offers = new ArrayList<Offer>(winners.size());
        closedTick = round.tick;
        for (var winner : winners) {
            var session = winner.source().sessionId();
            Owner source = session == null ? RealServer.INSTANCE : new SubServer(session);
            ledger.offer(winner.unit(), source, new SubServer(winner.destinationSessionId()), round.tick).ifPresent(offers::add);
        }
        return Optional.of(List.copyOf(offers));
    }

    private boolean validUnits(Round round) {
        claimedChunks.values().forEach(Set::clear);
        for (var sample : round.units) {
            var unit = sample.unit();
            if (sample.tick() != round.tick || !dimensions.containsKey(unit.dimension())
                    || !unit.chunks().equals(sample.members().keySet())
                    || !uniqueCandidates(sample.candidates())) return false;
            var chunks = claimedChunks.computeIfAbsent(unit.dimension(), ignored -> new HashSet<>());
            for (var member : unit.chunks()) {
                if (!chunks.add(member)) return false;
            }
        }
        return true;
    }

    /** Whether this list's candidates are unique, answered once per list instance. */
    private boolean uniqueCandidates(List<Claimant> candidates) {
        if (candidates != checkedCandidates) {
            checkedUnique = LedgerBackedArbitration.hasUniqueCandidates(candidates);
            checkedCandidates = candidates;
        }
        return checkedUnique;
    }
}
