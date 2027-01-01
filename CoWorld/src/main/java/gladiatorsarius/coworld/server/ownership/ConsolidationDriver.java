package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner.UnitSources;
import gladiatorsarius.coworld.server.redstone.ConsolidationSourcePlanner.Plan;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision;
import gladiatorsarius.coworld.server.redstone.TopologyChangeDecision.Outcome;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Turns a topology change into a consolidation decision.
 *
 * <p>docs/redstone.md and docs/multi-client-arbitration.md keep a whole redstone set under one owner. When a border
 * starts conducting, two sets become one; when it stops, one set becomes two. The classifier decides what the
 * resulting sets are and which of them span more than one owner, and this driver holds those units for a bounded time
 * so no claim can split the set again while it is being brought back under one owner. It reserves and expires only:
 * the transfer itself stays with the handover path, which is the only thing that may move a member.
 *
 * <p>Nothing here runs while offloading is off, because the server installs the listener only then. Server thread
 * only, like the topology, the ledger and the classifier it reads.
 */
public final class ConsolidationDriver {
    /** Where one source session is reachable: the real server reaches it through that client's connection. */
    @FunctionalInterface
    public interface Peers {
        void deliver(SubServer source, CustomPacketPayload payload);
    }

    /**
     * Where a hold's expiry goes, when the caller wants to route it itself. Without one the driver releases the hold
     * through the ledger exactly as before.
     */
    @FunctionalInterface
    public interface Expiry {
        /** @return whether the expiry entered the abort path, so this hold is no longer one the driver acts on */
        boolean expire(ConsolidationHold hold, long now);
    }

    /**
     * Where a hold's cancellation goes when the set it covers grew past it: the reservation was granted for a unit
     * smaller than the set the change produced, so that attempt has to end before the set can be reserved whole.
     */
    @FunctionalInterface
    public interface Abort {
        /** @return whether the abort was entered, so this hold is no longer one the driver acts on */
        boolean abort(ConsolidationHold hold);
    }

    /** How many grown sets may wait for a reservation, and for how long: a grown set is rare and a hold is bounded. */
    private static final int MAX_PENDING = 8;
    private static final long PENDING_TICKS = 200;

    /** One resulting set whose reservation had to wait for the hold that covered part of it to be released. */
    private record Pending(BorderTopology topology, String dimensionKey, Identifier dimension,
                           Set<ChunkPos> chunks, long recordedAt) {
        Pending {
            chunks = Set.copyOf(chunks);
        }
    }

    private final OwnershipLedger ledger;
    private final int maxSetChunks;
    private Peers peers = (source, payload) -> { };
    private Expiry expiry;
    private Abort abort = hold -> ledger.abortConsolidation(hold).isPresent();
    private final List<Pending> pending = new ArrayList<>();
    private final Map<Identifier, TopologyChangeDecision> decisions = new HashMap<>();
    private final List<ConsolidationHold> holds = new ArrayList<>();

    public ConsolidationDriver(OwnershipLedger ledger, int maxSetChunks) {
        this.ledger = Objects.requireNonNull(ledger);
        this.expiry = (hold, now) -> this.ledger.expireConsolidation(hold, now).isPresent();
        if (maxSetChunks <= 0) throw new IllegalArgumentException("non-positive set cap");
        this.maxSetChunks = maxSetChunks;
    }

    /**
     * One boundary changed connectivity. The caller supplies the topology the bands belong to, the two accepted bands
     * that decided it and the current verified tick; the completed revisions come from the topology itself, so the
     * classifier checks the same stamps the graph holds.
     */
    public void boundaryChanged(BorderTopology topology, String dimensionKey, Boundary boundary, Summary first,
                                Summary second, long serverTick) {
        var dimension = Identifier.tryParse(dimensionKey);
        var graph = dimension == null ? null : topology.graph(dimensionKey);
        if (dimension == null || graph == null) {
            return;
        }
        var completedRevisions = completedRevisions(topology, graph, dimensionKey, boundary);
        if (completedRevisions == null) {
            return;
        }
        var decision = decisions.computeIfAbsent(dimension,
            key -> new TopologyChangeDecision(key, graph, ledger, maxSetChunks));
        var plan = ConsolidationSourcePlanner.plan(decision, boundary, first, second, completedRevisions, serverTick);
        if (plan.consolidations().isEmpty()) {
            if (plan.outcome() == Outcome.RESERVED) {
                // A member of the affected set is already reserved, so the classifier names nothing: the resulting set
                // is larger than the unit that hold was granted on, and it has to be reserved whole.
                grown(topology, graph, dimensionKey, boundary, serverTick);
            }
            return;
        }
        for (var unit : plan.consolidations().keySet()) {
            hold(unit, plan, serverTick);
        }
    }

    /**
     * The completed revisions of every member this replacement can affect: the union of the two components the
     * boundary's sides are in now.
     *
     * <p>A replacement can repartition the sets, but it cannot change their union, which is the rule the classifier
     * samples by. Supplying the boundary's own two chunks instead refused every resulting set of three or more members
     * as an incomplete sample, so a border that joined a chunk to a set of two placed no hold at all and left the
     * joined set across owners, which docs/redstone.md forbids.
     *
     * <p>Null when either side's component is not resolved, or a member has no tracked revision: the classifier
     * refuses that sample anyway, and a member of an unresolved component has no revision this server can vouch for.
     */
    private static Map<Chunk, Revision> completedRevisions(BorderTopology topology, RedstoneSetGraph graph,
                                                          String dimensionKey, Boundary boundary) {
        var members = new HashSet<Chunk>();
        for (var chunk : List.of(boundary.first(), boundary.second())) {
            var component = graph.component(chunk);
            if (component.status() != Status.RESOLVED) {
                return null;
            }
            members.addAll(component.chunks());
        }
        var completedRevisions = new HashMap<Chunk, Revision>();
        for (var chunk : members) {
            var revision = topology.revision(dimensionKey, chunk);
            if (revision == null) {
                return null;
            }
            completedRevisions.put(chunk, revision);
        }
        return completedRevisions;
    }

    /** Every live hold, in the order they were placed. Read-only: the driver still owns expiry. */
    public java.util.List<ConsolidationHold> holds() {
        return java.util.Collections.unmodifiableList(holds);
    }

    /** Route a hold's preparation request to a source session; without peers nothing is asked. */
    public void peers(Peers peers) {
        this.peers = Objects.requireNonNull(peers);
    }

    /**
     * The live hold whose unit is exactly these chunks in this dimension, or null. A preparation observation arrives
     * without an attempt id - the hold is what it names - and a unit under a live hold is unique, because the ledger
     * refuses a second hold on any member.
     */
    public ConsolidationHold live(Identifier dimension, java.util.Set<ChunkPos> chunks) {
        if (dimension == null || chunks == null || chunks.isEmpty()) return null;
        for (var hold : holds) {
            if (hold.unit().dimension().equals(dimension) && hold.unit().chunks().equals(chunks)) return hold;
        }
        return null;
    }

    /** Route expiry through the caller, which retains the ledger's cancellation work for that hold. */
    public void expiry(Expiry expiry) {
        this.expiry = Objects.requireNonNull(expiry);
    }

    /**
     * Expires every hold whose deadline passed, so a set is never pinned for longer than one decision needs, and
     * reserves the sets that had to wait for such a hold to be released.
     */
    public void tick(long now) {
        if (!holds.isEmpty()) {
            holds.removeIf(hold -> expiry.expire(hold, now));
        }
        retryPending(now);
    }

    /**
     * The grown sets whose reservation could not be granted when the change was classified, because the abort that
     * ended the smaller hold had not released it yet. Retried here, bounded by count and by age: an abort whose
     * sources never answer is ended by the hold's own deadline, and this entry gives up then too.
     */
    private void retryPending(long now) {
        if (pending.isEmpty()) {
            return;
        }
        for (var entry : List.copyOf(pending)) {
            if (now - entry.recordedAt() > PENDING_TICKS
                    || holdComponent(entry.topology(), entry.dimensionKey(), entry.dimension(), entry.chunks(), now)) {
                pending.remove(entry);
            }
        }
    }

    /** Route a hold's cancellation to the caller that dispatches it; without one the ledger is asked directly. */
    public void abort(Abort abort) {
        this.abort = Objects.requireNonNull(abort);
    }

    /**
     * A set that grew past a live hold. The classifier refuses a sample that touches a reserved member, because a
     * reservation is an attempt already in flight, and that attempt was granted for a unit smaller than the set this
     * change produced: docs/redstone.md asks for one reservation for the complete resulting set, so the hold that
     * covers part of it is aborted and the resulting set is reserved whole.
     *
     * <p>Only a hold whose unit is a proper subset of the resulting component is ended. A change that splits a held
     * set leaves every resulting unit smaller than the hold, and nothing about the hold is wrong then.
     */
    private void grown(BorderTopology topology, RedstoneSetGraph graph, String dimensionKey, Boundary boundary,
                       long serverTick) {
        var dimension = Identifier.tryParse(dimensionKey);
        var component = dimension == null ? null : graph.component(boundary.first());
        if (component == null || component.status() != Status.RESOLVED) {
            return;
        }
        var chunks = new HashSet<ChunkPos>();
        for (var member : component.chunks()) {
            chunks.add(new ChunkPos(member.x(), member.z()));
        }
        boolean grew = false;
        for (var hold : List.copyOf(holds)) {
            var held = hold.unit().chunks();
            if (!hold.unit().dimension().equals(dimension) || held.size() >= chunks.size()
                    || !chunks.containsAll(held)) {
                continue;
            }
            if (!abort.abort(hold)) {
                continue;
            }
            holds.remove(hold);
            grew = true;
        }
        if (!grew) {
            return;
        }
        if (holdComponent(topology, dimensionKey, dimension, chunks, serverTick)) {
            return;
        }
        // The abort was entered but has not released the smaller hold yet: the grown set waits for it, bounded.
        if (pending.size() < MAX_PENDING) {
            pending.add(new Pending(topology, dimensionKey, dimension, chunks, serverTick));
        }
    }

    /**
     * Reserves the whole component these chunks are, when the ownership every member is held at is the ownership its
     * band was read under. Answers whether the component is held, or needs no hold, so a caller that has to wait for a
     * reservation to be released knows whether to come back.
     */
    private boolean holdComponent(BorderTopology topology, String dimensionKey, Identifier dimension,
                                  Set<ChunkPos> members, long serverTick) {
        var expected = new HashMap<ChunkPos, Ownership>();
        var owners = new HashSet<Owner>();
        for (var position : members) {
            var revision = topology.revision(dimensionKey, new Chunk(position.x(), position.z()));
            if (revision == null) {
                return false;
            }
            var ownership = ledger.ownership(dimension, position);
            if (ownership.generation() != revision.generation()) {
                return false;
            }
            expected.put(position, ownership);
            owners.add(ownership.owner());
        }
        // The test the classifier applies to a resulting unit: more than one owner needs one reservation, and a set
        // over the cap that any source owns needs one too, because it cannot come home otherwise.
        boolean oversizedAway = members.size() > maxSetChunks
                && owners.stream().anyMatch(SubServer.class::isInstance);
        if (owners.size() < 2 && !oversizedAway) {
            return true;
        }
        var remote = new HashMap<SubServer, Map<ChunkPos, Long>>();
        var local = new HashMap<ChunkPos, Long>();
        expected.forEach((position, ownership) -> {
            if (ownership.owner() instanceof SubServer source) {
                remote.computeIfAbsent(source, ignored -> new HashMap<>()).put(position, ownership.generation());
            } else {
                local.put(position, ownership.generation());
            }
        });
        return hold(new TransferUnit(dimension, members), new UnitSources(remote, local), serverTick) != null;
    }

    private void hold(TransferUnit unit, Plan plan, long serverTick) {
        var sources = plan.consolidations().get(unit);
        if (sources == null) {
            return;
        }
        hold(unit, sources, serverTick);
    }

    /**
     * The one reservation path every caller shares: a boundary change, and a set that grew past a hold, reserve a unit
     * the same way.
     *
     * @return the granted hold, or null when the ledger refused it
     */
    private ConsolidationHold hold(TransferUnit unit, UnitSources sources, long serverTick) {
        var expected = new HashMap<ChunkPos, Ownership>();
        var sources = plan.consolidations().get(unit);
        if (sources == null) {
            return;
        }
        var expected = new HashMap<ChunkPos, Ownership>();
        sources.remote().forEach((owner, members) -> members.forEach((position, generation) ->
            expected.put(position, new Ownership(owner, generation))));
        sources.local().forEach((position, generation) ->
            expected.put(position, new Ownership(RealServer.INSTANCE, generation)));
        var hold = ledger.reserveConsolidation(unit, expected, serverTick).orElse(null);
        if (hold == null) {
            return null;
        }
        holds.add(hold);
        // A hold is only useful once its sources have said what they prepared, and a source cannot know a hold was
        // placed, so the request goes out with the hold itself.
        var request = new ConsolidationPackets.PrepareRequest(unit.dimension(), unit.chunks());
        sources.remote().keySet().forEach(source -> peers.deliver(source, request));
        // The expiry is the ledger's, not this driver's: the hold expires at the ledger's handover offer timeout
        // (handover_offer_timeout_ticks, 100 ticks by default), so naming a tick count here would be a second,
        // wrong answer to a question the ledger already owns.
        CoWorldLog.debug("[redstone] consolidation held unit={} owners={} members={} granted_at={}",
            unit.chunks().size(), sources.remote().size() + (sources.local().isEmpty() ? 0 : 1),
            unit.chunks().size(), serverTick);
        return hold;
    }
}
