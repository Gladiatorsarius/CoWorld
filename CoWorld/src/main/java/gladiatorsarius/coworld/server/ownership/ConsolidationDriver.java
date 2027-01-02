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
import java.util.LinkedHashMap;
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
    /** How many ticks a refused classification waits before the boundary is classified again. */
    public static final int RETRY_TICKS = 5;
    /** How often one boundary change may be classified again after a refusal, before it is given up on. */
    static final int RETRY_ATTEMPTS = 3;
    /** How many refused changes one driver remembers, so a world that refuses everywhere cannot grow the table. */
    static final int RETRY_CAPACITY = 64;

    /**
     * Where a refused classification asks for a boundary's bands to be read again. Without one a retry classifies the
     * evidence the topology already holds, which is right when the refusal was about a reservation and useless when it
     * was about a band that has since moved.
     */
    @FunctionalInterface
    public interface Recapture {
        void boundary(String dimensionKey, Boundary boundary);
    }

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

    private final OwnershipLedger ledger;
    private final int maxSetChunks;
    private Peers peers = (source, payload) -> { };
    private Expiry expiry;
    private final Map<Identifier, TopologyChangeDecision> decisions = new HashMap<>();
    private final List<ConsolidationHold> holds = new ArrayList<>();
    private Recapture recapture = (dimensionKey, boundary) -> { };
    /** The topology the last reported change belonged to, which a retry classifies against. */
    private BorderTopology topology;
    /** The changes the classifier refused, by boundary, so one refusal cannot be remembered twice. */
    private final Map<RefusalKey, Refusal> refusals = new LinkedHashMap<>();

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
        // Before every return: a refusal remembered here is classified again from this topology on a later tick, and a
        // refusal whose sample could not be built returns below without ever reaching the plan.
        this.topology = topology;
        var completedRevisions = completedRevisions(topology, graph, dimensionKey, boundary);
        if (completedRevisions == null) {
            // A side's component is not resolved, or a member is not tracked: the sample cannot be built yet, and the
            // read that would settle it is the one the refusal asks for.
            // Remembered, but not re-read from here: the caller's bands are what this call was given, and revising
            // them inside it would drop the very summaries the caller is holding. The retry asks for the read when it
            // finds a side it cannot classify.
            refused(dimensionKey, boundary, serverTick, Outcome.UNRESOLVED_TOPOLOGY, false);
            return;
        }
        var decision = decisions.computeIfAbsent(dimension,
            key -> new TopologyChangeDecision(key, graph, ledger, maxSetChunks));
        var plan = ConsolidationSourcePlanner.plan(decision, boundary, first, second, completedRevisions, serverTick);
        if (plan.outcome() == Outcome.CLASSIFIED) {
            refusals.remove(new RefusalKey(dimensionKey, boundary));
        } else {
            // A refusal is not a verdict that the set is safe: the change was reported once, and whatever refused it
            // can end. A sample refused for evidence that has since moved asks for its bands again; a sample refused
            // because a member is reserved needs no re-read, because the reservation is what refused it and the
            // classification that follows the reservation's end is where the set it hid is named.
            refused(dimensionKey, boundary, serverTick, plan.outcome(), plan.outcome() != Outcome.RESERVED);
        }
        if (plan.consolidations().isEmpty()) {
            return;
        }
        for (var unit : plan.consolidations().keySet()) {
            hold(unit, plan, serverTick);
        }
    }

    /**

     * Remembers one refused change and asks for its bands to be read again. The first refusal schedules the retry; a
     * later one for the same boundary keeps the schedule it already has, so a boundary that keeps changing cannot push
     * its own retry out for ever.
     */
    private void refused(String dimensionKey, Boundary boundary, long serverTick, Outcome outcome, boolean reread) {
        var key = new RefusalKey(dimensionKey, boundary);
        var existing = refusals.get(key);
        if (existing == null) {
            if (refusals.size() >= RETRY_CAPACITY) {
                // Nothing will classify this change again, so the re-read is the only thing left that can decide it:
                // a refusal that cannot be retried must not also lose the evidence that would have settled it.
                CoWorldLog.debug("[redstone] consolidation refusal not remembered boundary={} dimension={}"
                    + " capacity={}", boundary, dimensionKey, RETRY_CAPACITY);
                if (reread) {
                    recapture.boundary(dimensionKey, boundary);
                }
                return;
            }
            refusals.put(key, new Refusal(serverTick + interval(outcome), outcome));
            // A refused classification is a set that is not held, which is the thing this driver exists to prevent, so
            // it is said once when it happens rather than only when the retries run out.
            CoWorldLog.debug("[redstone] consolidation refused boundary={} dimension={} outcome={} retry_at={}",
                boundary, dimensionKey, outcome, serverTick + interval(outcome));
        } else {
            existing.last = outcome;
            // A second refusal can be a different one, and its interval can be shorter: a reserved change that turns
            // stale must not keep the reservation's hundred-tick deadline.
            existing.retryAt = Math.min(existing.retryAt, serverTick + interval(outcome));
        }
        if (reread) {
            recapture.boundary(dimensionKey, boundary);
        }
    }

    /**
     * How long a refusal waits before it is classified again. A refusal about the evidence waits
     * {@link #RETRY_TICKS}, because the read it asked for lands within a tick or two. A reservation cannot change
     * before the ledger's own offer timeout - that is the deadline the hold it waits on expires at - so a reserved
     * sample waits exactly that, instead of being given up on while its reservation is still live.
     */
    private long interval(Outcome outcome) {
        return outcome == Outcome.RESERVED ? ledger.offerTimeoutTicks() : RETRY_TICKS;
    }

    /**
     * A tracked chunk's committed ownership moved, reported once the boundary it was re-stamped for has been read at
     * the new generation.
     *
     * <p>The topology reports a boundary's connectivity change exactly once, and ownership moving changes no
     * connectivity: a set whose members come to sit under two owners through handovers alone therefore never reaches
     * the classifier, and docs/redstone.md forbids leaving it that way - "do not leave a newly connected chunk with
     * another owner while the operation proceeds", and "one reservation for the complete resulting set". This is that
     * report, and the answer is the one a boundary change gets: one reservation for the whole component.
     *
     * <p>Refused, in this order, whenever the evidence is not current: the component is not resolved, a member is not
     * tracked, or a member's revision was read at a generation the ledger no longer holds. A hold on a set this server
     * has not read at its current ownership is a hold on a guess, and the pass that re-stamped the chunk reports again
     * once the boundary reads. Also refused when every member is already under one owner, which is what most moves
     * leave behind.
     */
    public boolean ownershipMoved(BorderTopology topology, String dimensionKey, Chunk chunk, long serverTick) {
        var dimension = Identifier.tryParse(dimensionKey);
        var graph = dimension == null ? null : topology.graph(dimensionKey);
        if (dimension == null || graph == null) {
            return false;
        }
        var component = graph.component(chunk);
        if (component.status() != Status.RESOLVED || component.chunks().isEmpty()) {
            return false;
        }
        var members = new HashMap<ChunkPos, Ownership>();
        var owners = new HashSet<Owner>();
        for (var member : component.chunks()) {
            var revision = topology.revision(dimensionKey, member);
            if (revision == null) {
                return false;
            }
            var position = new ChunkPos(member.x(), member.z());
            var ownership = ledger.ownership(dimension, position);
            if (ownership.generation() != revision.generation()) {
                return false;
            }
            members.put(position, ownership);
            owners.add(ownership.owner());
        }
        // The test the classifier applies to a resulting unit: more than one owner needs one reservation, and a set
        // over the cap that any source owns needs one too, because it cannot come home otherwise.
        boolean oversizedAway = members.size() > maxSetChunks
                && owners.stream().anyMatch(SubServer.class::isInstance);
        if (owners.size() < 2 && !oversizedAway) {
            return true;
        }
        var unit = new TransferUnit(dimension, Set.copyOf(members.keySet()));
        var remote = new HashMap<SubServer, Map<ChunkPos, Long>>();
        var local = new HashMap<ChunkPos, Long>();
        members.forEach((position, ownership) -> {
            if (ownership.owner() instanceof SubServer source) {
                remote.computeIfAbsent(source, ignored -> new HashMap<>()).put(position, ownership.generation());
            } else {
                local.put(position, ownership.generation());
            }
        });
        // A refused reservation is not a decision: a member can already be reserved by another unit's hold, which
        // covers a different set, and this set is then still split. A hold over exactly this unit is the one answer
        // that counts as decided - whether this call placed it or found it.
        if (live(dimension, Set.copyOf(expected.keySet())) != null) {
            return true;
        }
        return hold(unit, new UnitSources(remote, local), serverTick) != null;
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

    /** Route a refused classification's re-read through the caller, which owns the capture queue. */
    public void recapture(Recapture recapture) {
        this.recapture = Objects.requireNonNull(recapture);
    }

    /**
     * Expires every hold whose deadline passed, so a set is never pinned for longer than one decision needs, and
     * classifies again the changes the classifier refused once their retry is due.
     */
    public void tick(long now) {
        int held = holds.size();
        holds.removeIf(hold -> expiry.expire(hold, now));
        if (holds.size() != held) {
            // A hold ended - expired, aborted, or completed - so a change that was refused because of it may be
            // decidable now. That is the driver's own signal, and the only one that says a reservation is gone.
            rearmReserved(now);
        }
        retry(now);
    }

    /** Makes every change waiting on a reservation due again, now that a hold has ended. */
    private void rearmReserved(long now) {
        for (var refusal : refusals.values()) {
            if (refusal.last == Outcome.RESERVED) {
                refusal.retryAt = now;
                refusal.attempts = 0;
            }
        }
    }

    /**
     * One bounded retry per refused change: the boundary is classified again from the bands the topology holds now, and
     * its bands are asked for again while the sample is still refused. A change that stays refused is given up on after
     * {@link #RETRY_ATTEMPTS} tries with one line, so evidence that never satisfies the classifier cannot be classified
     * again on every tick for the life of the server.
     */
    private void retry(long now) {
        if (refusals.isEmpty()) {
            return;
        }
        for (var entry : List.copyOf(refusals.entrySet())) {
            var key = entry.getKey();
            var refusal = entry.getValue();
            if (now < refusal.retryAt) {
                continue;
            }
            // A reservation that ends gives the entry a fresh budget (see rearmReserved), so the attempts spent here
            // are the waits that outlived their reservation: three of those and the entry is dropped, which is what
            // bounds a reservation that never ends.
            if (refusal.attempts >= RETRY_ATTEMPTS) {
                refusals.remove(key);
                // What ended it, not only how often it was tried: a reservation that outlived the retry is not a
                // classification that failed.
                CoWorldLog.debug("[redstone] consolidation retry ended boundary={} dimension={} attempts={} last={}",
                    key.boundary(), key.dimensionKey(), refusal.attempts, refusal.last);
                continue;
            }
            refusal.attempts++;
            refusal.retryAt = now + interval(refusal.last);
            var first = topology.summary(key.dimensionKey(), key.boundary(), key.boundary().first());
            var second = topology.summary(key.dimensionKey(), key.boundary(), key.boundary().second());
            if (first == null || second == null) {
                // A side the retry needs is not held, so there is nothing to classify: ask for the read again.
                recapture.boundary(key.dimensionKey(), key.boundary());
                continue;
            }
            try {
                boundaryChanged(topology, key.dimensionKey(), key.boundary(), first, second, now);
            } catch (RuntimeException failure) {
                // The listener path reports a throw instead of taking the tick down, and a retry is the same call from
                // the same tick: one that throws is reported the same way, and the entry keeps the place it has.
                CoWorldLog.warn("[redstone] consolidation retry failed boundary={} error={}", key.boundary(),
                    failure.toString(), failure);
            }
        }
    }

    /** One boundary of one dimension, which is what a refusal is remembered by. */
    private record RefusalKey(String dimensionKey, Boundary boundary) {
        private RefusalKey {
            Objects.requireNonNull(dimensionKey);
            Objects.requireNonNull(boundary);
        }
    }

    /** When one refused change is classified again, and how often it already was. */
    private static final class Refusal {
        private long retryAt;
        private int attempts;
        /** What refused it last, so a retry that ends says what ended it rather than only how often it was tried. */
        private Outcome last;

        private Refusal(long retryAt, Outcome last) {
            this.retryAt = retryAt;
            this.last = last;
        }
    }

    private void hold(TransferUnit unit, Plan plan, long serverTick) {
        var sources = plan.consolidations().get(unit);
        if (sources == null) {
            return;
        }
        hold(unit, sources, serverTick);
    }

    /**
     * The one reservation path both callers share. A boundary change and an ownership move hold a unit the same way:
     * the ownership every member is expected to be at, the reservation itself, and the preparation request to each
     * source.
     */
    private ConsolidationHold hold(TransferUnit unit, UnitSources sources, long serverTick) {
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
