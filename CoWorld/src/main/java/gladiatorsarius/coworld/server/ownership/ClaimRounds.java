package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ArbitrationRoundReservations;
import gladiatorsarius.coworld.server.arbitration.ArbitrationRoundReservations.Round;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.MemberSample;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * One claim round, assembled from the topology the server actually holds.
 *
 * <p>A claim can only be ranked against facts that were true together: the complete unit, each member's
 * completed revision, who stands where, which sessions are caught up and which members an unmodded player
 * occupies. This class samples those facts for the caller's seeds and hands them to
 * {@link ArbitrationRoundReservations}, which ranks and reserves. It reserves only: nothing is sent, no phase
 * advances and no chunk changes hands here.
 *
 * <p>A seed whose component is not resolved, is empty, or is missing a member revision is skipped instead of
 * ranked. A claim on a unit the server cannot prove complete is the case the topology refuses, and ranking it
 * anyway would hand out chunks on a boundary nobody proved.
 *
 * <p>The facts only the caller can sample arrive through {@link Facts}: the eligible candidates, the
 * authoritative player positions, the caught-up set and the occupied-chunk answers. An empty caught-up set
 * claims nothing, which is the safe direction while no lane can attest readiness yet.
 *
 * <p>Server thread only, like the topology, the ledger and the arbiter it reads.
 */
public final class ClaimRounds {
    /**
     * How many units one session may be offered away from itself in one round, across every dimension. An away unit
     * can be claimed from anywhere on the server, so without this bound one round at {@code offload_level=maximum}
     * would start an attempt for every loaded chunk outside every square at once. It is the same shape as the
     * hand-back drain's per-tick bound: a session gets a few, and the next round continues with the rest.
     */
    static final int AWAY_CLAIMS_PER_ROUND = 8;

    /** The facts a round needs that only its caller can sample. */
    public interface Facts {
        /** Every session eligible to claim this round: accepted, running, with its player position. */
        List<Claimant> candidates();

        /** Whether this session's snapshot and ordered catch-up for the unit are verified. */
        boolean caughtUp(UUID sessionId, TransferUnit unit);

        /** Whether an unmodded player occupies this member, which pins the unit for routine handover. */
        boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member);

        /**
         * Whether this unit lies outside every modded session's own square, so no client stands near it: a unit a chunk
         * loader holds, one a thrown pearl keeps loaded, or one loaded around a player without the mod.
         * {@code offload_level=maximum} is the only level that ranks such a unit for a claim away from a player.
         */
        default boolean awayFromEverySession(TransferUnit unit) {
            return false;
        }

        /**
         * Whether this session may simulate chunks away from itself at all: {@code offload_level=maximum}, a latest
         * completed ping sample at or below {@code max_ping}, and no TPS window failed. A caller with no such evidence
         * answers no, which is the documented default level.
         */
        default boolean mayClaimAway(UUID sessionId) {
            return false;
        }

        /** The authoritative position of a session's player, or null when it is unavailable. */
        Position ownerPosition(UUID sessionId);
    }

    /**
     * One reserved offer together with the exact sample it was ranked from. Eligibility and adoption both need
     * the sample: a recheck at stop time has to compare the offer against the facts it won on, not against a
     * fresh sample that could describe a different unit.
     */
    public record Won(Offer offer, Sample sample) {
        public Won {
            Objects.requireNonNull(offer);
            Objects.requireNonNull(sample);
        }
    }

    /** One chunk to rank: the unit is the topology component that holds it. */
    public record Seed(Identifier dimension, ChunkPos member) {
        public Seed {
            Objects.requireNonNull(dimension);
            Objects.requireNonNull(member);
        }
    }

    private final OwnershipLedger ledger;
    private final ClaimArbiter arbiter;
    private final BorderTopology topology;
    private Map<Identifier, RedstoneSetGraph> graphs = Map.of();
    private ArbitrationRoundReservations reservations;
    /** The tick the away counts below belong to, so one round across every dimension shares one bound. */
    private long awayCountTick = Long.MIN_VALUE;
    /** How many units each session was offered away from itself in that tick's round. */
    private final Map<UUID, Integer> awayUnitsThisRound = new HashMap<>();
    /** The seeds of each dimension, kept while the tracked boundaries of that dimension are unchanged. */
    private final Map<Identifier, TrackedSeeds> seedCache = new HashMap<>();
    /** The seed list and dimension set of the previous round, so a repeat round over the same list rebuilds neither. */
    private List<Seed> lastSeeds;
    private Set<Identifier> lastDimensions = Set.of();

    /** One dimension's seeds, with the tracked boundary list they were built from. */
    private record TrackedSeeds(java.util.List<gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary> tracked,
                                List<Seed> seeds) {
    }

    public ClaimRounds(OwnershipLedger ledger, ClaimArbiter arbiter, BorderTopology topology) {
        this.ledger = Objects.requireNonNull(ledger);
        this.arbiter = Objects.requireNonNull(arbiter);
        this.topology = Objects.requireNonNull(topology);
    }

    /**
     * The seeds a round should rank for one dimension: every chunk a tracked boundary joins. A chunk appears
     * once however many boundaries it takes part in, and a boundary of an untracked dimension is no seed.
     */
    public static List<Seed> seeds(BorderTopology topology, Identifier dimension) {
        Objects.requireNonNull(topology);
        Objects.requireNonNull(dimension);
        return seedsOf(topology.tracked(dimension.toString()), dimension);
    }

    /**
     * The seeds of one dimension, rebuilt only when that dimension's tracked boundaries change. A round runs on a
     * cadence over a topology that usually did not change since the previous round, so the list is normally read
     * rather than rebuilt.
     */
    public List<Seed> seeds(Identifier dimension) {
        Objects.requireNonNull(dimension);
        var tracked = topology.tracked(dimension.toString());
        var cached = seedCache.get(dimension);
        if (cached != null && cached.tracked() == tracked) {
            return cached.seeds();
        }
        var seeds = seedsOf(tracked, dimension);
        seedCache.put(dimension, new TrackedSeeds(tracked, seeds));
        return seeds;
    }

    private static List<Seed> seedsOf(java.util.List<gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary> tracked,
                                      Identifier dimension) {
        var members = new java.util.LinkedHashSet<ChunkPos>();
        for (var boundary : tracked) {
            members.add(new ChunkPos(boundary.first().x(), boundary.first().z()));
            members.add(new ChunkPos(boundary.second().x(), boundary.second().z()));
        }
        var seeds = new ArrayList<Seed>(members.size());
        for (var member : members) {
            seeds.add(new Seed(dimension, member));
        }
        return List.copyOf(seeds);
    }

    /**
     * Ranks and reserves one tick's round. The caller attests {@code completeAndJoinFree}: that these seeds are
     * the entire authoritative sample for the tick and that no topology join is pending.
     *
     * @return the offers this round reserved, empty when the round was refused, absent when a seed dimension
     *         has no graph yet or the round carried no claimable unit
     */
    public Optional<List<Won>> round(long tick, boolean completeAndJoinFree, List<Seed> seeds, Facts facts) {
        Objects.requireNonNull(seeds);
        Objects.requireNonNull(facts);
        if (tick != awayCountTick) {
            awayUnitsThisRound.clear();
            awayCountTick = tick;
        }
        var round = new RoundFacts(facts);
        var samples = new ArrayList<Sample>(seeds.size());
        var byUnit = new HashMap<TransferUnit, Sample>(seeds.size());
        // One sample per component: every seed inside the same unit would rank the same unit with the same facts.
        var sampled = new java.util.IdentityHashMap<RedstoneSetGraph.Component, Boolean>();
        for (var seed : seeds) {
            var component = component(seed, round);
            if (component == null || sampled.put(component, Boolean.TRUE) != null) {
                continue;
            }
            var sample = sample(tick, seed, component, round);
            if (sample != null && byUnit.putIfAbsent(sample.unit(), sample) == null) {
                samples.add(sample);
            }
        }
        if (samples.isEmpty()) {
            return Optional.empty();
        }
        return reservations(seeds).reserve(new Round(tick, completeAndJoinFree, samples))
            .map(offers -> {
                var won = new ArrayList<Won>(offers.size());
                for (var offer : offers) {
                    var sample = byUnit.get(offer.unit());
                    if (sample != null) won.add(new Won(offer, sample));
                }
                return List.copyOf(won);
            });
    }

    /**
     * The facts one round samples once and shares across every unit in it: the eligible candidates, their
     * authoritative positions, and the dimension keys the topology is asked by. A round's candidates are the same
     * for every unit, so asking for them per unit was the round paying once per seed for an answer that cannot
     * change inside the round.
     */
    private static final class RoundFacts {
        private final Facts facts;
        private final List<Claimant> candidates;
        private final Map<UUID, Position> positions;
        private final Map<Identifier, String> dimensionKeys = new HashMap<>();
        /** The candidates whose session may claim away at all, asked once for the whole round. */
        private final Set<UUID> awayPermitted;

        private RoundFacts(Facts facts) {
            this.facts = facts;
            this.candidates = facts.candidates();
            var sampled = new HashMap<UUID, Position>(candidates.size() * 2);
            for (var candidate : candidates) {
                var position = facts.ownerPosition(candidate.sessionId());
                if (position != null) {
                    sampled.put(candidate.sessionId(), position);
                }
            }
            this.positions = sampled;
            var permitted = new HashSet<UUID>(candidates.size() * 2);
            for (var candidate : candidates) {
                if (facts.mayClaimAway(candidate.sessionId())) permitted.add(candidate.sessionId());
            }
            this.awayPermitted = Set.copyOf(permitted);
        }

        private String dimensionKey(Identifier dimension) {
            return dimensionKeys.computeIfAbsent(dimension, Identifier::toString);
        }
    }

    /** The component a seed ranks, or null when this server has no graph for its dimension. */
    private RedstoneSetGraph.Component component(Seed seed, RoundFacts round) {
        var graph = topology.graph(round.dimensionKey(seed.dimension()));
        return graph == null ? null : graph.component(new Chunk(seed.member().x(), seed.member().z()));
    }

    private Sample sample(long tick, Seed seed, RedstoneSetGraph.Component component, RoundFacts round) {
        var dimension = seed.dimension();
        var key = round.dimensionKey(dimension);
        if (component.status() != Status.RESOLVED || component.chunks().isEmpty()) {
            return null;
        }
        var chunks = new HashSet<ChunkPos>(component.chunks().size() * 2);
        for (var chunk : component.chunks()) {
            if (topology.revision(key, chunk) == null) {
                return null;
            }
            chunks.add(new ChunkPos(chunk.x(), chunk.z()));
        }
        var unit = new TransferUnit(dimension, chunks);
        var sampled = new HashMap<ChunkPos, MemberSample>(chunks.size() * 2);
        for (var position : unit.chunks()) {
            var revision = topology.revision(key, new Chunk(position.x(), position.z()));
            sampled.put(position, new MemberSample(revision,
                    round.facts.occupiedByVanillaPlayer(unit, position)));
        }
        var members = Map.copyOf(sampled);
        var candidates = round.candidates;
        var caughtUp = new HashSet<UUID>(candidates.size() * 2);
        for (var candidate : candidates) {
            if (round.facts.caughtUp(candidate.sessionId(), unit)) {
                caughtUp.add(candidate.sessionId());
            }
        }
        return new Sample(tick, unit, members, round.positions, candidates, caughtUp, away(round, unit, candidates));
    }

    /**
     * The candidates that may claim this unit although it lies outside their own square. The unit has to be away from
     * every session first, so a chunk another client stands near is never handed to a client that is not near it, and
     * then each candidate answers for itself: its session may claim away, its player stands in the unit's dimension,
     * and the session has not already been offered its share of away units this round.
     *
     * <p>The dimension rule is the one the rest of a claim already follows: a square only reaches chunks of its own
     * dimension, and a session simulates the world its player is in. An away claim never crosses dimensions.
     */
    private Set<UUID> away(RoundFacts round, TransferUnit unit, List<Claimant> candidates) {
        if (candidates.isEmpty() || round.awayPermitted.isEmpty() || !round.facts.awayFromEverySession(unit)) {
            return Set.of();
        }
        var away = new HashSet<UUID>(candidates.size() * 2);
        for (var candidate : candidates) {
            var sessionId = candidate.sessionId();
            if (!round.awayPermitted.contains(sessionId)) continue;
            var position = round.positions.get(sessionId);
            if (position == null || !unit.dimension().equals(position.dimension())) continue;
            if (awayUnitsThisRound.getOrDefault(sessionId, 0) >= AWAY_CLAIMS_PER_ROUND) continue;
            away.add(sessionId);
            awayUnitsThisRound.merge(sessionId, 1, Integer::sum);
        }
        return Set.copyOf(away);
    }

    /**
     * The reservations for the dimensions in this round's seeds. The topology discovers dimensions lazily, so the
     * set is rebuilt when a round names a dimension it has not ranked before; the round cursor starts over with
     * the new instance, which is why a rebuild only happens before that tick's round is reserved.
     */
    private ArbitrationRoundReservations reservations(List<Seed> seeds) {
        if (seeds == lastSeeds && reservations != null && lastDimensions.equals(graphs.keySet())) {
            return reservations;
        }
        var wanted = new HashSet<Identifier>();
        for (var seed : seeds) wanted.add(seed.dimension());
        lastSeeds = seeds;
        lastDimensions = Set.copyOf(wanted);
        if (reservations != null && wanted.equals(graphs.keySet())) {
            return reservations;
        }
        var current = new HashMap<Identifier, RedstoneSetGraph>();
        for (var dimension : wanted) {
            var graph = topology.graph(dimension.toString());
            if (graph != null) current.put(dimension, graph);
        }
        graphs = Map.copyOf(current);
        reservations = new ArbitrationRoundReservations(ledger, arbiter, graphs);
        return reservations;
    }
}
