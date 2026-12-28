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
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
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
    /** The facts a round needs that only its caller can sample. */
    public interface Facts {
        /** Every session eligible to claim this round: accepted, running, with its player position. */
        List<Claimant> candidates();

        /** Whether this session's snapshot and ordered catch-up for the unit are verified. */
        boolean caughtUp(UUID sessionId, TransferUnit unit);

        /** Whether an unmodded player occupies this member, which pins the unit for routine handover. */
        boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member);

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
        var members = new java.util.LinkedHashSet<ChunkPos>();
        for (var boundary : topology.tracked(dimension.toString())) {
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
        var samples = new ArrayList<Sample>(seeds.size());
        var byUnit = new HashMap<TransferUnit, Sample>(seeds.size());
        for (var seed : seeds) {
            var sample = sample(tick, seed, facts);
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

    /** Why one seed has no sample. A round that offers nothing refused every seed for one of these reasons. */
    public enum Refusal {
        /** The dimension has no set graph yet, so nothing says which chunks form a unit. */
        NO_GRAPH,
        /** The rule registry itself is not resolved, so no border of the dimension can be. */
        REGISTRY_UNRESOLVED,
        /** The seed's component holds no chunk. */
        COMPONENT_EMPTY,
        /** A border of the component was never evaluated, so the component is not proven closed. */
        BORDER_MISSING,
        /** A border of the component is stale: its captured summary no longer matches the chunk's revision. */
        BORDER_STALE,
        /** A border of the component is at a height or in a world the rules cannot evaluate. */
        BORDER_UNSUPPORTED,
        /** A border of the component was evaluated and left unresolved, so the rules could not prove it. */
        BORDER_UNRESOLVED,
        /** A chunk of the component has no captured revision, so the unit cannot be attested. */
        MISSING_REVISION
    }

    /**
     * Why this seed has no sample, or empty when it has one. This is the single place that refusal is decided, so a
     * round that offers nothing can say which condition refused it instead of only that it did.
     */
    public Optional<Refusal> refusal(Seed seed) {
        var dimension = seed.dimension().toString();
        var graph = topology.graph(dimension);
        if (graph == null) {
            return Optional.of(Refusal.NO_GRAPH);
        }
        if (graph.registryStatus() != Status.RESOLVED) {
            return Optional.of(Refusal.REGISTRY_UNRESOLVED);
        }
        var component = graph.component(new Chunk(seed.member().x(), seed.member().z()));
        if (component.status() != Status.RESOLVED) {
            return borderRefusal(graph, component);
        }
        if (component.chunks().isEmpty()) {
            return Optional.of(Refusal.COMPONENT_EMPTY);
        }
        for (var chunk : component.chunks()) {
            if (topology.revision(dimension, chunk) == null) {
                return Optional.of(Refusal.MISSING_REVISION);
            }
        }
        return Optional.empty();
    }

    /**
     * Why a component that holds chunks is still unresolved: the first border around one of its chunks that this
     * graph has no resolved edge for. A component is resolved only when every border around every member is, so the
     * answer names the border that refuses it and not only that something did.
     */
    /**
     * The detail the graph holds for the border that refuses this seed, which names the cell or fact that stopped it.
     * Empty when the seed has a sample or the refusal is not a border's.
     */
    public Optional<String> refusalDetail(Seed seed) {
        var dimension = seed.dimension().toString();
        var graph = topology.graph(dimension);
        if (graph == null) {
            return Optional.empty();
        }
        var component = graph.component(new Chunk(seed.member().x(), seed.member().z()));
        var seen = new HashSet<Boundary>();
        for (var chunk : component.chunks()) {
            for (var boundary : Boundary.around(chunk)) {
                if (!seen.add(boundary)) {
                    continue;
                }
                var status = graph.borderStatus(boundary);
                if (status == Status.RESOLVED) {
                    continue;
                }
                var named = boundary.first().x() + "," + boundary.first().z() + "|"
                    + boundary.second().x() + "," + boundary.second().z() + " ";
                return Optional.of(status == null ? named + "no edge evaluated"
                    : named + status + " " + graph.borderDetail(boundary).orElse(""));
            }
        }
        return Optional.empty();
    }

    private static Optional<Refusal> borderRefusal(RedstoneSetGraph graph, RedstoneSetGraph.Component component) {
        var seen = new HashSet<Boundary>();
        for (var chunk : component.chunks()) {
            for (var boundary : Boundary.around(chunk)) {
                if (!seen.add(boundary)) {
                    continue;
                }
                var status = graph.borderStatus(boundary);
                if (status == null) {
                    return Optional.of(Refusal.BORDER_MISSING);
                }
                switch (status) {
                    case STALE -> {
                        return Optional.of(Refusal.BORDER_STALE);
                    }
                    case UNSUPPORTED, WORLD_UNSUPPORTED -> {
                        return Optional.of(Refusal.BORDER_UNSUPPORTED);
                    }
                    case MISSING -> {
                        return Optional.of(Refusal.BORDER_MISSING);
                    }
                    case RESOLVED -> {
                    }
                }
            }
        }
        return Optional.of(Refusal.BORDER_UNRESOLVED);
    }

    private Sample sample(long tick, Seed seed, Facts facts) {
        var dimension = seed.dimension().toString();
        if (refusal(seed).isPresent()) {
            return null;
        }
        var graph = topology.graph(dimension);
        var component = graph.component(new Chunk(seed.member().x(), seed.member().z()));
        var chunks = new HashSet<ChunkPos>();
        for (var chunk : component.chunks()) {
            chunks.add(new ChunkPos(chunk.x(), chunk.z()));
        }
        var unit = new TransferUnit(seed.dimension(), chunks);
        var members = new HashMap<ChunkPos, MemberSample>();
        for (var chunk : component.chunks()) {
            var position = new ChunkPos(chunk.x(), chunk.z());
            members.put(position, new MemberSample(topology.revision(dimension, chunk),
                    facts.occupiedByVanillaPlayer(unit, position)));
        }
        var candidates = facts.candidates();
        var positions = new HashMap<UUID, Position>();
        var caughtUp = new HashSet<UUID>();
        for (var candidate : candidates) {
            var position = facts.ownerPosition(candidate.sessionId());
            if (position != null) {
                positions.put(candidate.sessionId(), position);
            }
            if (facts.caughtUp(candidate.sessionId(), unit)) {
                caughtUp.add(candidate.sessionId());
            }
        }
        return new Sample(tick, unit, members, positions, candidates, caughtUp);
    }

    /**
     * The reservations for the dimensions in this round's seeds. The topology discovers dimensions lazily, so the
     * set is rebuilt when a round names a dimension it has not ranked before; the round cursor starts over with
     * the new instance, which is why a rebuild only happens before that tick's round is reserved.
     */
    private ArbitrationRoundReservations reservations(List<Seed> seeds) {
        var wanted = new HashSet<Identifier>();
        for (var seed : seeds) wanted.add(seed.dimension());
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
