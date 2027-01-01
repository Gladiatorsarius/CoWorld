package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.protocol.ConsolidationPackets;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CancelEvidence;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Cancellation;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Endpoint;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Group;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Takes a live consolidation hold as far as its attempt: readiness, the whole source scope, the group, and then every
 * source's own answer that it holds the attempt.
 *
 * <p>docs/redstone.md keeps a resulting set that spans owners under one hold until it is consolidated. Three things
 * have to be true before any source may be asked to stop, and each is the ledger's own check: the hold is live, every
 * remote source has reported the observation it prepared, and every source's admitted scope covers exactly its held
 * members. This asks those questions in that order and starts the attempt only when all three answer.
 *
 * <p>Once the group exists, each source is offered its own attempt and answers whether it holds it, which the ledger
 * records as that endpoint's registration. Nothing is stopped yet: the destination cannot install a source's final
 * state, and a source told to stop with nothing able to install what it froze would only be frozen until the hold
 * expired. So the attempt ends where the ledger's own timeout puts it, and every exposed source is told to let the
 * attempt go; that release is the terminal observation the ledger needs before it releases the reservation.
 *
 * <p>A hold with a member the real server owns does not begin here. The local partition's scope is not proven by any
 * lane yet, and an unproven scope is not an empty one, so the attempt waits rather than claiming the real server has
 * nothing to prepare. Only an all-remote hold reaches a group today.
 *
 * <p>Owner thread only, like the ledger it writes to.
 */
public final class ConsolidationCoordinator {
    /** Where a source session is reachable: the real server reaches it through that client's connection. */
    @FunctionalInterface
    public interface Peers {
        void deliver(SubServer source, CustomPacketPayload payload);
    }

    /** Where a session's admitted scope is read from. */
    @FunctionalInterface
    public interface Receivers {
        Optional<CompletedCycles> of(SubServer session);
    }

    /** One hold that reached a group, with the endpoints it exposed to that group's sources. */
    private static final class Attempt {
        private final Group group;
        private final ConsolidationCancellationWork cancellations;
        private final Map<SubServer, Endpoint> exposed = new LinkedHashMap<>();
        private final Set<Long> told = new HashSet<>();
        /** The members of each endpoint that reached the real server's own world. */
        private final Map<Long, Set<ChunkPos>> installed = new LinkedHashMap<>();
        /** The state each source said it stopped at, which is what the ledger compares an installation against. */
        private final Map<Long, FinalState> stopped = new LinkedHashMap<>();
        private boolean everExposed;

        private Attempt(Group group, ConsolidationCancellationWork cancellations) {
            this.group = group;
            this.cancellations = cancellations;
        }
    }

    private final OwnershipLedger ledger;
    private final ConsolidationDriver holds;
    private final Receivers receivers;
    private Peers peers = (source, payload) -> { };
    private final Map<ConsolidationHold, Group> groups = new LinkedHashMap<>();
    private final Map<ConsolidationHold, Attempt> attempts = new LinkedHashMap<>();
    /** Every attempt id an offer carried, so a source's answer finds the endpoint it answers for. */
    private final Map<Long, Endpoint> endpoints = new LinkedHashMap<>();

    public ConsolidationCoordinator(OwnershipLedger ledger, ConsolidationDriver holds, Receivers receivers) {
        this.ledger = Objects.requireNonNull(ledger);
        this.holds = Objects.requireNonNull(holds);
        this.receivers = Objects.requireNonNull(receivers);
    }

    /** Route an attempt's offer and abort to a source session; without peers nothing is sent. */
    public void peers(Peers peers) {
        this.peers = Objects.requireNonNull(peers);
    }

    /** One tick: every live hold whose sources have all reported becomes one group, and every group is exposed. */
    public void tick(long now) {
        var live = holds.holds();
        // A hold that is gone was retired or expired by the ledger; its group is the ledger's to retire, not ours.
        groups.keySet().retainAll(live);
        for (var hold : live) {
            if (groups.containsKey(hold)) continue;
            begin(hold, now).ifPresent(group -> groups.put(hold, group));
        }
        for (var hold : live) {
            var group = groups.get(hold);
            if (group != null) expose(group, now);
        }
        for (var hold : live) {
            var group = groups.get(hold);
            if (group != null) requestStops(group, holds.holds().contains(hold), now);
        }
        // An attempt every exposed source has let go of is finished, and nothing about it is this class's to keep.
        attempts.values().removeIf(attempt -> attempt.everExposed && attempt.exposed.isEmpty());
        endpoints.values().removeIf(endpoint -> !attempts.containsKey(endpoint.group().hold()));
    }

    /** The group one hold reached, or empty while it has not reached one. */
    public Optional<Group> group(ConsolidationHold hold) {
        return Optional.ofNullable(groups.get(hold));
    }

    /**
     * One source's answer about the consolidation attempt an offer named. A source that holds it is what the ledger
     * records as that endpoint's registration; a source that has let it go is the terminal observation the ledger
     * needs before it releases the reservation. An attempt this class holds no endpoint for, and an answer attributed
     * to another source, are both dropped rather than acted on.
     */
    public void received(SubServer reporter, ConsolidationPackets.Attempt answer, long now) {
        if (reporter == null || answer == null) return;
        var endpoint = endpoints.get(answer.attemptId());
        if (endpoint == null || !endpoint.source().offer().source().equals(reporter)) return;
        if (answer.held()) {
            if (!ledger.recordConsolidationRegistration(endpoint, reporter, now)) {
                CoWorldLog.debug("[redstone] consolidation registration refused attempt={} session={}",
                    answer.attemptId(), reporter.sessionId());
                return;
            }
            CoWorldLog.debug("[redstone] consolidation registered attempt={} session={}",
                answer.attemptId(), reporter.sessionId());
            return;
        }
        released(endpoint, reporter);
    }

    /** Whether this attempt id is one this server exposed, so a frame naming it belongs to a consolidation. */
    public boolean handles(long attemptId) {
        return endpoints.containsKey(attemptId);
    }

    /**
     * One source's final state at the completed tick it stopped at. The ledger records it only for the endpoint this
     * server exposed and only for the session that sources it, and the stop is the evidence an abort resumes from.
     *
     * @return whether the frame was this server's to act on, so the caller knows not to hand it to the handover book
     */
    public boolean received(SubServer reporter, HandoverPackets.FinalMarker marker, long now) {
        if (reporter == null || marker == null) return false;
        var endpoint = endpoints.get(marker.attemptId());
        if (endpoint == null || !endpoint.source().offer().source().equals(reporter)) return false;
        if (!ledger.recordConsolidationStopped(endpoint, reporter, ledgerFinalState(marker.state()), now)) {
            CoWorldLog.debug("[redstone] consolidation stop refused attempt={} session={}",
                marker.attemptId(), reporter.sessionId());
            return true;
        }
        var attempt = attempts.get(endpoint.group().hold());
        if (attempt != null) attempt.stopped.put(marker.attemptId(), ledgerFinalState(marker.state()));
        CoWorldLog.debug("[redstone] consolidation stopped attempt={} session={} chunks={}",
            marker.attemptId(), reporter.sessionId(), marker.state().boundary().chunks().size());
        return true;
    }

    /** The offer a live consolidation attempt holds for this session's chunk at this generation, or empty. */
    public Optional<OwnershipLedger.Offer> offerFor(java.util.UUID session, Identifier dimension, ChunkPos chunk,
            long generation, long now) {
        if (session == null || dimension == null || chunk == null) return Optional.empty();
        for (var endpoint : endpoints.values()) {
            var offer = endpoint.source().offer();
            if (!(offer.source() instanceof SubServer source) || !source.sessionId().equals(session)) continue;
            if (!offer.unit().dimension().equals(dimension) || !offer.unit().chunks().contains(chunk)) continue;
            var recorded = offer.sourceGenerations().get(chunk);
            if (recorded == null || recorded != generation) continue;
            return Optional.of(offer);
        }
        return Optional.empty();
    }

    /**
     * One member of a consolidation attempt was written into the real server's own world at the state its source
     * stopped at. Once the endpoint's whole unit is written the ledger records that installation, and once every
     * endpoint is installed the group commits as one set and every source is told.
     *
     * @return whether the offer belonged to an attempt this server exposed, so the caller knows it was not a hand-back
     */
    public boolean installed(OwnershipLedger.Offer offer, ChunkPos chunk, long now) {
        if (offer == null || chunk == null) return false;
        var endpoint = endpoints.get(offer.id());
        if (endpoint == null) return false;
        var attempt = attempts.get(endpoint.group().hold());
        if (attempt == null) return false;
        var members = attempt.installed.computeIfAbsent(offer.id(), ignored -> new HashSet<>());
        members.add(chunk);
        if (!members.containsAll(offer.unit().chunks())) return true;
        // Without the state the source stopped at there is nothing the ledger can compare this installation with, and
        // inventing one is exactly what it refuses. The members stay installed and the hold waits for its expiry.
        var stopped = attempt.stopped.get(offer.id());
        if (stopped == null) return true;
        if (!(offer.source() instanceof SubServer source)) return true;
        if (!ledger.recordConsolidationInstalled(endpoint, stopped, now)) {
            CoWorldLog.debug("[redstone] consolidation install refused attempt={} session={}", offer.id(),
                source.sessionId());
            return true;
        }
        CoWorldLog.debug("[redstone] consolidation installed attempt={} session={} chunks={}", offer.id(),
            source.sessionId(), members.size());
        commitIfComplete(attempt, now);
        return true;
    }

    /** Publish the whole group as one set once every source's state is installed, and tell each source. */
    private void commitIfComplete(Attempt attempt, long now) {
        var plan = ledger.prepareConsolidationCommit(attempt.group, now).orElse(null);
        if (plan == null) return;
        if (!ledger.commitConsolidation(attempt.group, new ConsolidationAttempts.NativeCommit(plan), now)) return;
        long generation = attempt.group.destination().generation();
        for (var entry : attempt.group.sources().entrySet()) {
            if (!(entry.getKey() instanceof SubServer source)) continue;
            peers.deliver(source, new HandoverPackets.Commit(entry.getValue().offer().id(),
                HandoverPackets.OwnerRef.REAL_SERVER, generation));
        }
        CoWorldLog.debug("[redstone] consolidation committed unit={} generation={}",
            attempt.group.hold().unit().chunks().size(), generation);
    }

    /**
     * Ask every source to stop once, after the ledger has accepted the whole group's stop request. The ledger refuses
     * the request until every exposed source has registered, and refuses it again once it has been taken, so this asks
     * each tick and sends only on the one where it answers.
     */
    void requestStops(Group group, boolean eligible, long now) {
        var endpointsToStop = ledger.requestConsolidationStops(group, eligible, now);
        if (endpointsToStop.isEmpty()) return;
        for (var endpoint : endpointsToStop.get()) {
            var offer = endpoint.source().offer();
            if (!(offer.source() instanceof SubServer source)) continue;
            peers.deliver(source, new HandoverPackets.Stop(offer.id(), offer.unit()));
            CoWorldLog.debug("[redstone] consolidation stop requested attempt={} session={} chunks={}",
                offer.id(), source.sessionId(), offer.unit().chunks().size());
        }
    }

    /**
     * The driver's expiry work for one hold. The ledger's abort path is entered here rather than by the driver, so the
     * cancellations it returns are retained and every exposed source is told to let the attempt go once. The hold
     * stops being one the driver acts on as soon as the abort is entered, which is what the return value says.
     */
    public boolean expire(ConsolidationHold hold, long now) {
        var attempt = attempts.get(hold);
        if (attempt == null) return ledger.expireConsolidation(hold, now).isPresent();
        if (!attempt.cancellations.expire(now)) return false;
        for (var cancellation : attempt.cancellations.pending()) {
            dispatch(attempt, cancellation);
        }
        return true;
    }

    /**
     * The driver's abort work for one hold whose unit is no longer the unit: the set it was granted on has grown, so
     * every source was asked to prepare a set that does not exist any more. Immediate, unlike expiry, because a
     * deadline is not what ends this hold.
     */
    public boolean abort(ConsolidationHold hold) {
        var attempt = attempts.get(hold);
        if (attempt == null) return ledger.abortConsolidation(hold).isPresent();
        if (!attempt.cancellations.abort()) return false;
        for (var cancellation : attempt.cancellations.pending()) {
            dispatch(attempt, cancellation);
        }
        return true;
    }

    Optional<Group> begin(ConsolidationHold hold, long now) {
        var readiness = ledger.bindConsolidationReadiness(hold).orElse(null);
        // Every remote source has to have reported, or there is nothing to prove the destination is prepared.
        if (readiness == null || readiness.prepared().isEmpty()) return Optional.empty();
        var sources = new HashMap<SubServer, CompletedCycles>();
        for (var member : hold.members().values()) {
            if (!(member.ownership().owner() instanceof SubServer source)) return Optional.empty();
            if (sources.containsKey(source)) continue;
            var cycles = receivers.of(source).orElse(null);
            if (cycles == null) return Optional.empty();
            sources.put(source, cycles);
        }
        var scope = ConsolidationScopeProjection.compose(hold.unit(), hold.members(), sources, null, now)
                .orElse(null);
        if (scope == null) return Optional.empty();
        var group = ledger.beginConsolidation(hold, scope, now).orElse(null);
        if (group == null) return Optional.empty();
        CoWorldLog.debug("[redstone] consolidation began unit={} sources={} members={}",
            hold.unit().chunks().size(), sources.size(), hold.members().size());
        return Optional.of(group);
    }

    /** Offer each source its own attempt once, so a stop would be one the source can answer. */
    void expose(Group group, long now) {
        var attempt = attempts.computeIfAbsent(group.hold(),
            hold -> new Attempt(group, new ConsolidationCancellationWork(ledger, hold)));
        for (var owner : group.sources().keySet()) {
            if (!(owner instanceof SubServer source) || attempt.exposed.containsKey(source)) continue;
            var endpoint = ledger.exposeConsolidationAttempt(group, source, epoch(group), now).orElse(null);
            if (endpoint == null) continue;
            attempt.exposed.put(source, endpoint);
            attempt.everExposed = true;
            var offer = endpoint.source().offer();
            endpoints.put(offer.id(), endpoint);
            peers.deliver(source, new HandoverPackets.Offer(offer.id(), offer.unit(),
                new HandoverPackets.OwnerRef(source.sessionId()), HandoverPackets.OwnerRef.REAL_SERVER,
                offer.sourceGenerations()));
            CoWorldLog.debug("[redstone] consolidation offered attempt={} session={} chunks={}",
                offer.id(), source.sessionId(), offer.unit().chunks().size());
        }
    }

    private void released(Endpoint endpoint, SubServer reporter) {
        var attempt = attempts.get(endpoint.group().hold());
        if (attempt == null) return;
        if (!attempt.cancellations.recordCanceled(endpoint, reporter, new CancelEvidence.Suppressed())) {
            CoWorldLog.debug("[redstone] consolidation release ignored attempt={} session={}",
                endpoint.source().offer().id(), reporter.sessionId());
            return;
        }
        attempt.exposed.remove(reporter);
        endpoints.remove(endpoint.source().offer().id());
        CoWorldLog.debug("[redstone] consolidation released attempt={} session={}",
            endpoint.source().offer().id(), reporter.sessionId());
    }

    private void dispatch(Attempt attempt, Cancellation cancellation) {
        var abort = cancellation.abort();
        if (!(cancellation.endpoint().source().offer().source() instanceof SubServer source)) return;
        if (!attempt.told.add(abort.offer().id())) return;
        peers.deliver(source, new HandoverPackets.Abort(abort.offer().id(), abort.cancelStop(),
            abort.stopped().map(ConsolidationCoordinator::wireFinalState).orElse(null)));
        CoWorldLog.debug("[redstone] consolidation abort attempt={} session={} cancel_stop={}",
            abort.offer().id(), source.sessionId(), abort.cancelStop());
    }

    /**
     * The epoch a stop binding carries for one group: the ledger's own sequence for that group, which it issues and
     * never reuses. No message carries a source's epoch, and a peer's claim about it is not something this server can
     * verify, so the epoch here is this server's own identity for the attempt rather than a peer's.
     */
    private static long epoch(Group group) {
        return group.id().sequence();
    }

    private static FinalState ledgerFinalState(HandoverPackets.FinalState state) {
        var chunks = new HashMap<ChunkPos, OwnershipLedger.Frontier>(state.boundary().chunks().size());
        state.boundary().chunks().forEach((chunk, frontier) ->
            chunks.put(chunk, new OwnershipLedger.Frontier(frontier.completedTick(), frontier.version())));
        return new FinalState(state.lastCompletedTicksAtStop(), new OwnershipLedger.Boundary(chunks),
            state.stateId());
    }

    private static HandoverPackets.FinalState wireFinalState(FinalState state) {
        var chunks = new HashMap<ChunkPos, HandoverPackets.Frontier>(state.boundary().chunks().size());
        state.boundary().chunks().forEach((chunk, frontier) ->
            chunks.put(chunk, new HandoverPackets.Frontier(frontier.completedTick(), frontier.version())));
        return new HandoverPackets.FinalState(state.lastCompletedTicksAtStop(),
            new HandoverPackets.Boundary(chunks), state.stateId());
    }
}
