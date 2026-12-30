package gladiatorsarius.coworld.server.arbitration;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Owner;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Proposal;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.State;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Reservation;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ReservationStatus;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.UnitView;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Detached decisions only. The authoritative owner thread binds the graph to its dimension and
 * samples topology, ledger and external facts under the same serialization boundary. */
public final class LedgerBackedArbitration {
    private final Identifier dimension;
    private final RedstoneSetGraph topology;
    private final OwnershipLedger ledger;
    private final ClaimArbiter arbiter;
    /**
     * The candidate list whose uniqueness was last answered. Every unit of one round carries the same immutable
     * candidate list, so the same answer stands for all of them instead of one pair of sets per unit.
     */
    private java.util.List<Claimant> checkedCandidates;
    private boolean checkedUnique;

    public LedgerBackedArbitration(Identifier dimension, RedstoneSetGraph topology, OwnershipLedger ledger,
                                   ClaimArbiter arbiter) {
        this.dimension = Objects.requireNonNull(dimension);
        this.topology = Objects.requireNonNull(topology);
        this.ledger = Objects.requireNonNull(ledger);
        this.arbiter = Objects.requireNonNull(arbiter);
    }

    public record MemberSample(Revision completedRevision, boolean occupiedByVanillaPlayer) {
        public MemberSample {
            Objects.requireNonNull(completedRevision);
        }
    }

    /** External facts for the exact unit and current real-server tick. The caller supplies all
     * eligible-round candidates from authoritative session and position state, and only lists a
     * caught-up session after verifying every member's snapshot and ordered catch-up against the
     * sampled completed revisions. Missing readiness or a required owner position does not grant eligibility. */
    public record Sample(long tick, TransferUnit unit, Map<ChunkPos, MemberSample> members,
                         Map<UUID, Position> ownerPositions, List<Claimant> candidates, Set<UUID> caughtUpSessions,
                         Set<UUID> awaySessions) {
        public Sample {
            Objects.requireNonNull(unit);
            members = Map.copyOf(members);
            ownerPositions = Map.copyOf(ownerPositions);
            candidates = List.copyOf(candidates);
            caughtUpSessions = Set.copyOf(caughtUpSessions);
            awaySessions = Set.copyOf(awaySessions);
        }

        /** A sample from a round that ranked no away claim, which is {@code offload_level=default}. */
        public Sample(long tick, TransferUnit unit, Map<ChunkPos, MemberSample> members,
                      Map<UUID, Position> ownerPositions, List<Claimant> candidates, Set<UUID> caughtUpSessions) {
            this(tick, unit, members, ownerPositions, candidates, caughtUpSessions, Set.of());
        }
    }

    public List<Proposal> rank(ChunkPos member, Sample sample) {
        if (!matchesComponent(member, sample) || !uniqueCandidates(sample.candidates())) return List.of();
        var view = project(sample, ledger.view(sample.unit, sample.tick), null);
        return view == null ? List.of() : arbiter.rank(dimension, member, view, sample.candidates);
    }

    /**
     * The one proposal {@link #rank} would put first, or null. A claim round reserves the winner of each unit, so
     * this is the same decision without the sort and the per-candidate proposals the round never reads.
     */
    public Proposal rankWinner(ChunkPos member, Sample sample) {
        if (sample.candidates.isEmpty() || !matchesComponent(member, sample)
                || !uniqueCandidates(sample.candidates)) return null;
        var view = project(sample, ledger.view(sample.unit, sample.tick), null);
        return view == null ? null : arbiter.winner(dimension, member, view, sample.candidates);
    }

    /** Whether this list's candidates are unique, answered once per list instance. */
    private boolean uniqueCandidates(List<Claimant> candidates) {
        if (candidates != checkedCandidates) {
            checkedUnique = hasUniqueCandidates(candidates);
            checkedCandidates = candidates;
        }
        return checkedUnique;
    }

    /** Recheck the chosen destination only, using fresh external facts and the caller's own exact
     * ledger offer. This does not certify ledger phase/hand-over readiness or authorize stop. */
    public boolean recheck(ChunkPos member, Sample sample, Offer own) {
        if (!matchesComponentShape(member, sample) || !uniqueCandidates(sample.candidates)
                || own == null || !(own.destination() instanceof SubServer destination)) {
            return false;
        }
        var facts = ledger.revalidationView(sample.unit, own, sample.tick).orElse(null);
        if (facts == null) return false;
        var view = project(sample, facts, own);
        if (view == null) return false;
        for (var claimant : sample.candidates) {
            if (!destination.sessionId().equals(claimant.sessionId())) continue;
            var eligible = arbiter.winner(dimension, member, view, List.of(claimant));
            return eligible != null && eligible.source().equals(owner(own.source()));
        }
        return false;
    }

    /**
     * The unit is still the same resolved component with the same members, and no member's band is behind the sample.
     *
     * <p>The recheck ranks the destination against fresh facts, so a band captured again since the round is not a
     * reason to refuse: the source keeps ticking the unit until the stop, and a redstone change in a member - or the
     * capture that follows it - moves that member's revision a tick or two after every round. Demanding the exact
     * sampled revision made the stop unreachable on a live unit: readiness arrived, the recheck refused with "member
     * X no longer rechecks" on every tick, and the attempt expired having never asked the source to stop. What the
     * sample still has to prove is that the unit is the same component and that the topology has not gone backwards.
     */
    private boolean matchesComponentShape(ChunkPos member, Sample sample) {
        if (member == null || sample.tick < 0 || !dimension.equals(sample.unit.dimension())) return false;
        Chunk start;
        try {
            start = new Chunk(member.x(), member.z());
        } catch (IllegalArgumentException unrepresentable) {
            return false;
        }
        var component = topology.component(start);
        var chunks = sample.unit.chunks();
        if (component.status() != Status.RESOLVED || component.chunks().size() > arbiter.maxSetChunks()
                || component.chunks().size() != chunks.size() || !chunks.equals(sample.members.keySet())) {
            return false;
        }
        String graphDimension = dimension.toString();
        for (var chunk : component.chunks()) {
            var pos = new ChunkPos(chunk.x(), chunk.z());
            if (!chunks.contains(pos)) return false;
            var sampled = sample.members.get(pos).completedRevision;
            var current = topology.revision(graphDimension, chunk);
            if (current == null || current.compareTo(sampled) < 0) return false;
        }
        return true;
    }

    private boolean matchesComponent(ChunkPos member, Sample sample) {
        if (member == null || sample.tick < 0 || !dimension.equals(sample.unit.dimension())) return false;
        Chunk start;
        try {
            start = new Chunk(member.x(), member.z());
        } catch (IllegalArgumentException unrepresentable) {
            return false;
        }
        var component = topology.component(start);
        var chunks = sample.unit.chunks();
        if (component.status() != Status.RESOLVED || component.chunks().size() > arbiter.maxSetChunks()
                || component.chunks().size() != chunks.size() || !chunks.equals(sample.members.keySet())) return false;
        String graphDimension = dimension.toString();
        for (var chunk : component.chunks()) {
            var pos = new ChunkPos(chunk.x(), chunk.z());
            if (!chunks.contains(pos) || !topology.matchesRevision(graphDimension, chunk, sample.members.get(pos).completedRevision)) {
                return false;
            }
        }
        return true;
    }

    static boolean hasUniqueCandidates(List<Claimant> candidates) {
        var sessions = new HashSet<UUID>();
        var players = new HashSet<UUID>();
        for (var claimant : candidates) {
            if (!sessions.add(claimant.sessionId()) || !players.add(claimant.playerId())) return false;
        }
        return true;
    }

    private static View project(Sample sample, UnitView facts, Offer own) {
        if (!sample.unit.equals(facts.unit()) || !sample.members.keySet().equals(facts.members().keySet())) return null;
        var states = new HashMap<ChunkPos, State>();
        for (var entry : facts.members().entrySet()) {
            var external = sample.members.get(entry.getKey());
            var fact = entry.getValue();
            if (external.completedRevision.generation() != fact.ownership().generation()) return null;
            var reservation = fact.reservation().orElse(null);
            if (own != null && (!(reservation instanceof Reservation ordinary)
                    || ordinary.status() != ReservationStatus.ACTIVE || !ordinary.offer().equals(own))) return null;
            states.put(entry.getKey(), new State(owner(fact.ownership().owner()), own == null && reservation != null,
                external.occupiedByVanillaPlayer));
        }
        return new View(sample, states);
    }

    private static Owner owner(OwnershipLedger.Owner owner) {
        return owner instanceof SubServer subServer ? new Owner(subServer.sessionId()) : Owner.REAL_SERVER;
    }

    private record View(Sample sample, Map<ChunkPos, State> states) implements ClaimArbiter.View {
        @Override
        public TransferUnit completeUnit(Identifier dimension, ChunkPos member) {
            return sample.unit.dimension().equals(dimension) && states.containsKey(member) ? sample.unit : null;
        }

        @Override
        public State state(Identifier dimension, ChunkPos chunk) {
            return sample.unit.dimension().equals(dimension) ? states.get(chunk) : null;
        }

        @Override
        public Position ownerPosition(UUID sessionId) {
            return sample.ownerPositions.get(sessionId);
        }

        @Override
        public boolean caughtUp(UUID sessionId, TransferUnit unit) {
            return sample.unit.equals(unit) && sample.caughtUpSessions.contains(sessionId);
        }

        @Override
        public boolean awayClaimable(UUID sessionId, TransferUnit unit) {
            return sample.unit.equals(unit) && sample.awaySessions.contains(sessionId);
        }
    }
}
