package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.log.CoWorldLog;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ArbitrationRoundReservations;
import gladiatorsarius.coworld.server.arbitration.ArbitrationRoundReservations.Round;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.MemberSample;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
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

        /**
         * Whether this session's execution files are admitted. An admitted session is offered a unit before its
         * catch-up is done, because the offer is what lets it install that unit's chunks; readiness is still
         * required before the stop and the commit.
         */
        default boolean admitted(UUID sessionId) {
            return false;
        }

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

    /**
     * What the round that ran last found before it reserved anything, so a server that reserves nothing can say
     * where it lost the round instead of only that it did. Every counter describes the same single round.
     *
     * <p>{@code readyCandidates} counts the sessions the round could offer to, which since offers may go to an
     * admitted session before its catch-up finishes is "ready or admitted", not "ready" alone. {@code pending}
     * counts the components held back because a seam of theirs was still queued for capture.
     */
    public record Measure(int components, int units, int noGraph, int unresolved, int noRevision,
                          int pending, int readyCandidates, int largest, boolean refused, int offers,
                          int unresolvedOwned) {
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
    /** The dimension set the cached reservations were built for, so a round over the same dimensions rebuilds nothing. */
    private Set<Identifier> lastDimensions = Set.of();
    /** The counters of the round that ran last, reset at its start and read by the caller afterwards. */
    private int measureComponents;
    private int measureUnits;
    private int measureNoGraph;
    private int measureUnresolved;
    /** How many of the unresolved components this round met are refused by a seam this server cannot read. */
    private int measureUnresolvedOwned;
    private int measureNoRevision;
    /** How many components this round held back because one of their seams was still queued for capture. */
    private int measurePending;
    private boolean measureRefused;
    private int measureOffers;
    /** The chunk count of the largest unit the round sampled, against the arbiter's set cap. */
    private int measureLargest;
    private final Set<UUID> measureReady = new HashSet<>();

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
        // The measure is this round's, not the process's: the line it feeds says where this round lost its seeds.
        resetMeasure();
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
            // One sample per component: this is the number of components the seeds fell into, which is what
            // makes "every component was unresolved" readable off the round line instead of inferred from it.
            measureComponents++;
            var sample = sample(tick, seed, component, round);
            if (sample != null && byUnit.putIfAbsent(sample.unit(), sample) == null) {
                samples.add(sample);
                measureReady.addAll(sample.caughtUpSessions());
            }
        }
        measureUnits = samples.size();
        if (samples.isEmpty()) {
            return Optional.empty();
        }
        var reserved = reservations(seeds).reserve(new Round(tick, completeAndJoinFree, samples));
        if (reserved.isEmpty()) {
            measureRefused = true;
            return Optional.empty();
        }
        var won = new ArrayList<Won>(reserved.get().size());
        for (var offer : reserved.get()) {
            var sample = byUnit.get(offer.unit());
            if (sample != null) won.add(new Won(offer, sample));
        }
        measureOffers = won.size();
        if (won.isEmpty()) {
            reportUnranked(samples);
        }
        return Optional.of(List.copyOf(won));
    }

    /** The units already reported as unranked, so one unit writes one line rather than one per round. */
    private final Set<String> reportedUnranked = new HashSet<>();

    /**
     * Says why a unit this round sampled won no offer, once per unit for the life of the process. A round that
     * sampled units, had a candidate in reach and still offered nothing is the state the offload chain stops in, and
     * the round line alone cannot say which of the arbiter's conditions refused: reach, readiness, a reservation, or
     * the ledger's ownership generation against the revision the band was captured at.
     */
    private void reportUnranked(List<Sample> samples) {
        for (var sample : samples) {
            var unit = sample.unit();
            var candidates = sample.candidates();
            if (candidates.isEmpty()) continue;
            var claimant = candidates.getFirst();
            long nearest = Long.MAX_VALUE;
            for (var chunk : unit.chunks()) {
                nearest = Math.min(nearest, ClaimArbiter.chunkDistance(chunk, claimant.position()));
            }
            var owned = new StringBuilder();
            var revisions = new StringBuilder();
            for (var chunk : unit.chunks()) {
                var ownership = ledger.ownership(unit.dimension(), chunk);
                if (owned.length() > 0) owned.append(',');
                owned.append(ownership.owner()).append('@').append(ownership.generation());
                var member = sample.members().get(chunk);
                if (revisions.length() > 0) revisions.append(',');
                revisions.append(chunk).append('@').append(member == null ? "none" : member.completedRevision());
            }
            if (!reportedUnranked.add(unit.dimension() + "|" + unit.chunks() + "|" + nearest + "|" + owned)) continue;
            boolean reserved = false;
            for (var member : ledger.view(unit, sample.tick()).members().values()) {
                if (member.reservation().isPresent()) {
                    reserved = true;
                    break;
                }
            }
            CoWorldLog.debug(
                "[ownership] claim unit unranked unit={} chunks={} nearest={} radius={} caught_up={} reserved={}"
                    + " owned={} revisions={}", unit, unit.chunks().size(), nearest, claimant.radius(),
                sample.caughtUpSessions().contains(claimant.sessionId()), reserved, owned, revisions);
        }
    }

    /**
     * The counters of the round that ran last. The caller reads this right after {@link #round}, which is what makes
     * the counters describe one round: a later round resets them.
     */
    public Measure measure() {
        return new Measure(measureComponents, measureUnits, measureNoGraph, measureUnresolved,
            measureNoRevision, measurePending, measureReady.size(), measureLargest, measureRefused, measureOffers,
            measureUnresolvedOwned);
    }

    private void resetMeasure() {
        measureComponents = 0;
        measureUnits = 0;
        measureNoGraph = 0;
        measureUnresolved = 0;
        measureUnresolvedOwned = 0;
        measureNoRevision = 0;
        measurePending = 0;
        measureRefused = false;
        measureOffers = 0;
        measureLargest = 0;
        measureReady.clear();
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

    /** The boundaries whose refusal was already reported, so one broken seam writes one line, not one per round. */
    private static final java.util.Set<String> reportedUnresolved = new java.util.HashSet<>();

    /**
     * Whether the seam that refuses this component is one this server can never read: a boundary whose neighbour
     * it does not track and a unit of this server owns. A component refused only by seams between chunks this
     * server tracks is a capture that has not happened yet; one refused by an owned neighbour needs that owner's
     * band, which no capture on this server produces.
     */
    private boolean ownsUnreadableSeam(String key, RedstoneSetGraph.Component component) {
        for (var chunk : component.chunks()) {
            for (var boundary : Boundary.around(chunk)) {
                if (topology.status(key, boundary) == Status.RESOLVED) continue;
                if (topology.revision(key, boundary.first()) == null
                        && topology.ownedElsewhere(key, boundary.first())) {
                    return true;
                }
                if (topology.revision(key, boundary.second()) == null
                        && topology.ownedElsewhere(key, boundary.second())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Names the seam a round could not rank on, once per boundary for the life of the process. A component that
     * is not RESOLVED refuses every seed in it, and the round line alone says only how many there were; the
     * boundary, its status and the size of the component it holds are what says which seam to look at.
     */
    private void reportUnresolvedComponent(String key, Identifier dimension, RedstoneSetGraph.Component component) {
        for (var chunk : component.chunks()) {
            for (var boundary : Boundary.around(chunk)) {
                var status = topology.status(key, boundary);
                if (status == Status.RESOLVED) continue;
                // Only a seam that can refuse is worth naming. A boundary toward a chunk this server does not
                // track is the region edge and refuses nothing, so reporting it points at the wrong border while
                // the real refusal sits somewhere else in the component. A region edge a unit owns is named.
                var firstTracked = topology.revision(key, boundary.first()) != null;
                var secondTracked = topology.revision(key, boundary.second()) != null;
                if (!(firstTracked && secondTracked)
                        && !((!firstTracked && topology.ownedElsewhere(key, boundary.first()))
                            || (!secondTracked && topology.ownedElsewhere(key, boundary.second())))) {
                    continue;
                }
                if (reportedUnresolved.add(dimension + ":" + boundary)) {
                    // Which side the verdict is missing for decides where to look: a tracked side with no summary
                    // never had its band accepted, an untracked side was retired before its band was read.
                    CoWorldLog.info(
                        "[redstone] claim component unresolved dimension={} status={} boundary={} chunks={}"
                            + " first_tracked={} first_summary={} first_owned={}"
                            + " second_tracked={} second_summary={} second_owned={} queued={} visits={}",
                        dimension, status, boundary, component.chunks().size(),
                        topology.revision(key, boundary.first()) != null,
                        topology.summary(key, boundary, boundary.first()) != null,
                        topology.ownedElsewhere(key, boundary.first()),
                        topology.revision(key, boundary.second()) != null,
                        topology.summary(key, boundary, boundary.second()) != null,
                        topology.ownedElsewhere(key, boundary.second()),
                        topology.queuedEver(key, boundary), topology.visits(key, boundary));
                }
                return;
            }
        }
    }

    /** The component a seed ranks, or null when this server has no graph for its dimension. */
    private RedstoneSetGraph.Component component(Seed seed, RoundFacts round) {
        var graph = topology.graph(round.dimensionKey(seed.dimension()));
        if (graph == null) {
            measureNoGraph++;
            return null;
        }
        return graph.component(new Chunk(seed.member().x(), seed.member().z()));
    }

    private Sample sample(long tick, Seed seed, RedstoneSetGraph.Component component, RoundFacts round) {
        var dimension = seed.dimension();
        var key = round.dimensionKey(dimension);
        if (component.status() != Status.RESOLVED) {
            measureUnresolved++;
            if (ownsUnreadableSeam(key, component)) {
                measureUnresolvedOwned++;
            }
            reportUnresolvedComponent(key, dimension, component);
            return null;
        }
        if (topology.pendingSeam(key, component.chunks())) {
            // A boundary still queued is a join this round has not seen: the capture can still change what this
            // component is, so a unit that touches one waits for that band instead of being ranked on a graph that
            // is about to move. Only the components that touch a queued seam wait, so a server whose capture queue
            // never empties still ranks the units nothing is pending on.
            measurePending++;
            return null;
        }
        var chunks = new HashSet<ChunkPos>(capacityForMembers(component.chunks().size()));
        for (var chunk : component.chunks()) {
            if (topology.revision(key, chunk) == null) {
                measureNoRevision++;
                return null;
            }
            chunks.add(new ChunkPos(chunk.x(), chunk.z()));
        }
        var unit = new TransferUnit(dimension, chunks);
        // A unit larger than the arbiter's set cap is sampled and then refused by every rank, which is a round that
        // offers nothing while its seeds, its candidates and its readiness all look healthy. The largest unit is
        // reported against that cap in the round line.
        measureLargest = Math.max(measureLargest, unit.chunks().size());
        var sampled = new HashMap<ChunkPos, MemberSample>(capacityForMembers(chunks.size()));
        for (var position : unit.chunks()) {
            var revision = topology.revision(key, new Chunk(position.x(), position.z()));
            sampled.put(position, new MemberSample(revision,
                    round.facts.occupiedByVanillaPlayer(unit, position)));
        }
        var members = Map.copyOf(sampled);
        var candidates = round.candidates;
        var caughtUp = new HashSet<UUID>(capacityForMembers(candidates.size()));
        for (var candidate : candidates) {
            // An admitted session is rankable even before its catch-up finishes: the offer is what lets it install
            // the unit's chunks, so waiting for the catch-up first would wait for the offer's own result.
            if (round.facts.caughtUp(candidate.sessionId(), unit)
                    || round.facts.admitted(candidate.sessionId())) {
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
        var away = new HashSet<UUID>(capacityForMembers(candidates.size()));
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
        var wanted = new HashSet<Identifier>();
        for (var seed : seeds) wanted.add(seed.dimension());
        var wantedSet = Set.copyOf(wanted);
        // Reuse only reservations built for exactly this request: the same dimension set, and a graph for every one
        // of them. The middle test is what makes a per-dimension caller correct - the server loops over dimensions,
        // so a round for B must not read the reservations that closed the tick for A.
        if (reservations != null && wantedSet.equals(lastDimensions) && wantedSet.equals(graphs.keySet())) {
            return reservations;
        }
        var current = new HashMap<Identifier, RedstoneSetGraph>();
        for (var dimension : wanted) {
            var graph = topology.graph(dimension.toString());
            if (graph != null) current.put(dimension, graph);
        }
        var rebuiltGraphs = Map.copyOf(current);
        // Built before anything is assigned, so a constructor failure leaves the cache exactly as it was.
        var rebuilt = new ArbitrationRoundReservations(ledger, arbiter, rebuiltGraphs);
        graphs = rebuiltGraphs;
        reservations = rebuilt;
        lastDimensions = wantedSet;
        return reservations;
    }

    /**
     * The initial capacity for a set or map that takes one entry per member, doubled so the table does not resize
     * once while it fills. The doubled value is a hint to the table, not part of what the collection holds: a
     * mutation that halves it changes only how often the table resizes, never a result, so the gate excludes this
     * method by name (build.gradle, excludedMethods) with this argument beside it. The four call sites are the only
     * place in this class where the choice of capacity could be mutated. The name is specific rather than generic so
     * the name-based exclusion cannot reach a future method that happens to be called capacity.
     */
    private static int capacityForMembers(int size) {
        return size * 2;
    }
}
