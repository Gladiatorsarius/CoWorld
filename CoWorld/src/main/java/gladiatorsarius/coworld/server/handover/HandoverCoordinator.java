package gladiatorsarius.coworld.server.handover;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Real-server side of one coordinated ownership transfer. Use on the serialized server thread,
 * including reads. It turns each inbound handover message into the matching exact ledger transition
 * and sends the next message of that attempt: offer, readiness, stop, final marker, installation
 * confirmation, committed owner generation, and abort with its confirmation.
 *
 * <p>An attempt starts either here ({@link #begin}) or as an offer another real-server producer
 * already reserved ({@link #adopt}, for example an arbitration round). Both produce the same offer
 * payload and the same phases.
 *
 * <p>Every step is bound to the attempt ID the ledger issued, and a message for an attempt this
 * coordinator is not holding is ignored rather than answered. Readiness only leads to a stop after
 * the caller's synchronous eligibility recheck, and the ledger decides every phase: commit needs the
 * destination's exact installation of the marker state, and abort versus commit cannot both succeed.
 * A failed recheck keeps the ready attempt and retries the recheck on later ticks until the offer
 * timeout, because the prepared destination state is the expensive part and the usual cause (a
 * vanilla player standing in the chunk) passes. Late readiness, marker or installation messages after
 * a commit or abort are ignored.
 *
 * <p>An abort that the old owner has not confirmed stays pending: the reservation is still fenced, so
 * the abort is re-sent every {@link #ABORT_RETRY_TICKS} ticks until {@link HandoverPackets.AbortApplied}
 * arrives or the caller reports that source session gone ({@link #abandon}). The integration must call
 * {@link #abandon} when a session tears down, otherwise that source is retried forever. A retry is never
 * dropped, however long it goes unanswered: the ledger keeps the attempt canceling and its fences
 * reserved until the abort is applied, so dropping one would leave those chunks unofferable, a stopped
 * source never resumed and a shutdown unable to re-send it. What is bounded is the silence - after
 * {@link #ABORT_REPORT_AFTER_RETRIES} retries the operator is told once, at normal level, with the attempt,
 * the unit, both roles and the reason the last delivery refused for. Run 53297367253 re-sent one abort
 * 5,553 times over five minutes without saying so once.
 * {@link #pendingAborts} returns each outstanding abort with the roles it must reach, for a shutdown
 * path that no longer holds the attempt. The ledger's fence for a vanished source is the
 * disconnect-recovery lane's to reclaim; nothing here fabricates a confirmation.
 *
 * <p>A simulation role is the real server or one accepted sub-server session. The caller supplies one
 * {@link Peer} per role: a network peer for a session, and an in-process peer for the real server, so
 * a local role is handled without addressing a packet to itself. Nothing here authenticates a sender,
 * checks topology, sync or the occupied-chunk rule, captures or installs state, pauses or resumes
 * simulation, expires a stop, or grants tick authority.
 *
 * <p>Messages are delivered through one FIFO queue drained on the calling thread. A local peer that
 * answers synchronously re-enters through {@link #receive} and is served in that same order, so no
 * delivery is reordered and no handler runs inside another handler's transition.
 */
public final class HandoverCoordinator {
	/** Ticks between repeated aborts for an attempt the old owner has not confirmed yet. */
	public static final long ABORT_RETRY_TICKS = 20;

	/**
	 * How many retries an unconfirmed abort is sent before the operator is told once about it. The abort itself is
	 * never dropped - the ledger keeps the attempt canceling and its fences reserved until it is applied - so this
	 * bounds the silence, not the retrying. Sixty at {@link #ABORT_RETRY_TICKS} is a minute of asking before anyone is
	 * told the source is not answering.
	 */
	public static final int ABORT_REPORT_AFTER_RETRIES = 60;

	/** Delivers one handover payload to one simulation role, in process for a local role. */
	@FunctionalInterface
	public interface Peer {
		void deliver(CustomPacketPayload payload);
	}

	/**
	 * Synchronous eligibility recheck for the exact live attempt, including the occupied-chunk rule,
	 * performed after readiness and before the source is told to stop.
	 */
	@FunctionalInterface
	public interface StopEligibility {
		boolean stillEligible(OwnershipLedger.Offer offer);

		/**
		 * Why this rule refuses the stop, or {@code null} when it does not. The chain is silent from the moment
		 * readiness is accepted until the stop leaves, so a refusal that names only the recheck leaves the reader
		 * guessing which clause answered no. A rule with nothing more specific to say names the refusal itself.
		 */
		default String refusal(OwnershipLedger.Offer offer) {
			return stillEligible(offer) ? null : "the rule refused it";
		}

		/**
		 * Drop whatever this rule remembered for an attempt that has ended. A rule that keeps a round's evidence for
		 * the stop is told here, because an attempt's evidence must live exactly as long as the attempt: kept longer
		 * it is a leak, dropped sooner it makes a live stop unanswerable.
		 */
		default void forget(long attemptId) {
		}
	}

	private record Outbound(OwnershipLedger.Owner target, long attemptId, CustomPacketPayload payload, long now) {}
	private record Inbound(OwnershipLedger.Owner reporter, CustomPacketPayload payload, long now) {}

	/**
	 * One abort still waiting for the old owner's confirmation, with the roles it must reach. The attempt's
	 * ledger offer is retired by the time this is read, so a shutdown path cannot recover the roles itself.
	 */
	public record PendingAbort(OwnershipLedger.Owner source, OwnershipLedger.Owner destination,
		HandoverPackets.Abort payload) {}

	private static final class Unconfirmed {
		private final OwnershipLedger.Offer offer;
		private final HandoverPackets.Abort payload;
		private long nextRetry;
		private int retries;
		private boolean reported;
		private String lastRefusal = "no confirmation";

		private Unconfirmed(OwnershipLedger.Offer offer, HandoverPackets.Abort payload, long nextRetry) {
			this.offer = offer;
			this.payload = payload;
			this.nextRetry = nextRetry;
		}
	}

	private final OwnershipLedger ledger;
	private final StopEligibility eligibility;
	private final Function<OwnershipLedger.Owner, Peer> peers;
	private final Map<Long, OwnershipLedger.Offer> active = new LinkedHashMap<>();
	/**
	 * Units a destination has said it cannot install, with the reason it gave, so no later round offers one there
	 * again. Bounded because a session can refuse many units over a long life and this map outlives them; the oldest
	 * entry goes first, which only costs a retry of the unit that was refused longest ago.
	 */
	private final Map<RefusedUnit, String> refusedUnits = new LinkedHashMap<>();

	/** One destination's refusal of one unit, which is what the next offer would repeat. */
	private record RefusedUnit(OwnershipLedger.Owner destination, TransferUnit unit) { }

	/** How many refused units are remembered before the oldest is forgotten. */
	private static final int MAX_REFUSED_UNITS = 512;
	/** The attempts this coordinator began itself, which the caller's own stop-time rule answers for. */
	private final Set<Long> begun = new LinkedHashSet<>();
	/** Told about every commit before the commit payload leaves, so a listener's message reaches a role first. */
	private java.util.function.Consumer<OwnershipLedger.Commit> commits = commit -> { };
	/** Told about every attempt that ends without a new owner, so work started for it can be stopped. */
	private java.util.function.Consumer<OwnershipLedger.Offer> aborts = offer -> { };
	/** Told when a destination reports a snapshot it dropped, so the server can send that chunk again on demand. */
	private java.util.function.BiConsumer<OwnershipLedger.Owner, HandoverPackets.SnapshotRefused> snapshotRefusals =
			(owner, refused) -> { };
	/**
	 * Told when an attempt this coordinator held ended, whether it committed or aborted, so the producer that reserved
	 * it can drop the evidence it kept for that attempt's stop. Called once per attempt, before the attempt's last
	 * payload leaves.
	 */
	private java.util.function.LongConsumer ends = attemptId -> { };
	private StopEligibility handBackEligibility;
	private final Set<Long> awaitingStop = new LinkedHashSet<>();
	/**
	 * The refusal reasons already said for each waiting stop, so a reason that changes while the stop waits is said
	 * once and a reason that keeps answering no is never repeated on every tick.
	 */
	private final Map<Long, Set<String>> awaitingSaid = new LinkedHashMap<>();
	private final Map<Long, Unconfirmed> unconfirmed = new LinkedHashMap<>();
	private final ArrayDeque<Object> queue = new ArrayDeque<>();
	private boolean draining;
	private Long starting;
	private boolean startingCommitted;

	public HandoverCoordinator(OwnershipLedger ledger, StopEligibility eligibility,
			Function<OwnershipLedger.Owner, Peer> peers) {
		if (ledger == null || eligibility == null || peers == null) {
			throw new IllegalArgumentException("incomplete handover coordinator");
		}
		this.ledger = ledger;
		this.eligibility = eligibility;
		this.peers = peers;
	}

	/**
	 * Reserve the unit and send the offer to both roles. The attempt timeout starts here. A missing
	 * peer refuses the attempt before anything is reserved; a peer that fails while the offer is
	 * delivered aborts the fresh attempt and releases its reservation.
	 */
	public Optional<OwnershipLedger.Offer> begin(TransferUnit unit, OwnershipLedger.Owner source,
			OwnershipLedger.Owner destination, long now) {
		if (unit == null || source == null || destination == null
				|| peers.apply(source) == null || peers.apply(destination) == null) {
			return Optional.empty();
		}
		if (unit != null && destination != null) {
			var refused = refusedUnits.get(new RefusedUnit(destination, unit));
			if (refused != null) {
				// This destination already answered that it cannot install this unit, and said why. Offering it again
				// would burn the offer timeout on every round until a caller's deadline, which is exactly what a chunk
				// this child cannot read used to cost while the real server already held the state.
				CoWorldLog.debug("[handover] offer skipped unit={} destination={} reason={}", unit, destination,
					refused);
				return Optional.empty();
			}
		}
		var started = ledger.offer(unit, source, destination, now).flatMap(offer -> start(offer, now));
		started.ifPresent(offer -> begun.add(offer.id()));
		return started;
	}

	/**
	 * Observe every commit. The listener runs before the commit payload is sent to either role, so a message it sends
	 * to the destination arrives ahead of that payload on the same ordered channel; the optional shadow verification
	 * relies on that order. A listener that throws is a bug, not a reason to leave a commit half-announced, so the
	 * commit itself is never refused on its account.
	 */
	public void onCommit(java.util.function.Consumer<OwnershipLedger.Commit> listener) {
		commits = listener == null ? commit -> { } : listener;
	}

	/**
	/**
	 * Told about every attempt this coordinator ends without a new owner, before the abort payload leaves. The commit
	 * listener covers the other outcome; this one exists because a caller that started work for an attempt - the
	 * source's catch-up relay, for one - has to stop it when the attempt is abandoned, and until now nothing told it.
	 * A listener that throws is a bug and is logged rather than allowed to end the abort.
	 */
	public void onAbort(java.util.function.Consumer<OwnershipLedger.Offer> listener) {
		aborts = listener == null ? offer -> { } : listener;
	}

	private void aborted(OwnershipLedger.Offer offer) {
		try {
			aborts.accept(offer);
		} catch (RuntimeException listenerFailed) {
			CoWorldLog.debug("[handover] abort listener failed attempt={} reason={}", offer.id(),
				listenerFailed.getMessage());
		}
	}

	/**
	 * Told when a destination reports that it dropped one snapshot, with the role it came from. The receiver checks the
	 * report before it acts: this class holds no snapshot book and decides nothing about what gets sent again.
	 */
	public void onSnapshotRefused(
			java.util.function.BiConsumer<OwnershipLedger.Owner, HandoverPackets.SnapshotRefused> listener) {
		snapshotRefusals = listener == null ? (owner, refused) -> { } : listener;
	}

	/**
	 * Observe every ended attempt: committed, aborted on request, aborted on expiry, or aborted because a role or a
	 * delivery failed. A producer that kept a round's sample for this attempt's stop-time recheck drops it here, so the
	 * evidence lives exactly as long as the attempt does. A listener that throws does not keep an ended attempt alive.
	 */
	public void onEnd(java.util.function.LongConsumer listener) {
		ends = listener == null ? attemptId -> { } : listener;
	}

	private void ended(long attemptId) {
		try {
			ends.accept(attemptId);
		} catch (RuntimeException listenerFailed) {
			CoWorldLog.debug("[handover] end listener failed attempt={} reason={}", attemptId,
				listenerFailed.getMessage());
		}
	}

	/**
	 * The stop-time rule for attempts this coordinator began itself, such as a hand-back the real server started. An
	 * adopted claim offer keeps the rule the caller supplied at construction, because a round's remembered sample is
	 * what makes its stop answerable; an attempt begun here has no remembered sample, so without its own rule its stop
	 * could never be requested.
	 */
	public void handBackEligibility(StopEligibility eligibility) {
		this.handBackEligibility = eligibility;
	}

	/**
	 * Drop what either rule remembered for an attempt that just ended. Both rules are told rather than the one that
	 * would answer a stop now, because the attempt's end is what makes its evidence dead, and which rule held it is an
	 * implementation detail of the rule that was in force a tick earlier.
	 */
	private void forgetRule(OwnershipLedger.Offer offer) {
		eligibility.forget(offer.id());
		var handBack = handBackEligibility;
		if (handBack != null) handBack.forget(offer.id());
	}

	/** The rule that answers for this attempt's stop: its own hand-back rule, or the caller's claim rule. */
	private StopEligibility stopRule(OwnershipLedger.Offer offer) {
		var handBack = handBackEligibility;
		return handBack != null && begun.contains(offer.id()) ? handBack : eligibility;
	}

	/**
	 * Send the offer for an attempt another real-server producer already reserved on this ledger, for
	 * example an arbitration round that reserved several units in one batch. The offer is used as it
	 * is; this does not reserve, re-rank or re-check the unit.
	 */
	public Optional<OwnershipLedger.Offer> adopt(OwnershipLedger.Offer offer, long now) {
		return start(offer, now);
	}

	/**
	 * The chunks this destination holds an active offer for in one dimension: the unit it is preparing. The snapshot
	 * plan starts with these, so an offer turns into a prepare instead of waiting behind the view square.
	 */
	public List<ChunkPos> preparing(OwnershipLedger.Owner destination, net.minecraft.resources.Identifier dimension) {
		if (destination == null || dimension == null) return List.of();
		var chunks = new ArrayList<ChunkPos>();
		for (var offer : active.values()) {
			if (!offer.destination().equals(destination) || !dimension.equals(offer.unit().dimension())) continue;
			chunks.addAll(offer.unit().chunks());
		}
		return chunks;
	}

	/**
	 * The unit chunk sets this destination holds an active offer for in one dimension: the same offers
	 * {@link #preparing} flattens, kept apart. A snapshot names its own unit's member identities, so the units have to
	 * stay distinguishable until the plan knows which chunk it is sending.
	 */
	public List<java.util.Set<ChunkPos>> preparingUnits(OwnershipLedger.Owner destination,
			net.minecraft.resources.Identifier dimension) {
		if (destination == null || dimension == null) return List.of();
		var units = new ArrayList<java.util.Set<ChunkPos>>();
		for (var offer : active.values()) {
			if (!offer.destination().equals(destination) || !dimension.equals(offer.unit().dimension())) continue;
			units.add(java.util.Set.copyOf(offer.unit().chunks()));
		}
		return List.copyOf(units);
	}

	/**
	 * The attempt this destination is preparing in one dimension, which is the unit whose snapshot is on its way to it.
	 * A destination prepares one unit at a time, so the first match is the answer.
	 */
	public Optional<OwnershipLedger.Offer> preparingOffer(OwnershipLedger.Owner destination,
			net.minecraft.resources.Identifier dimension, net.minecraft.world.level.ChunkPos member) {
		if (destination == null || dimension == null || member == null) return Optional.empty();
		for (var offer : active.values()) {
			if (!offer.destination().equals(destination) || !dimension.equals(offer.unit().dimension())) continue;
			// The attempt this chunk belongs to, not merely the first one this destination prepares: a destination can
			// be preparing two units at once, and a relay seeded with the wrong unit's chunk follows a chunk the
			// destination never asks it to attest.
			if (!offer.unit().chunks().contains(member)) continue;
			return Optional.of(offer);
		}
		return Optional.empty();
	}

	/** How many units this destination is still preparing, which bounds what it can be offered at once. */
	public int inFlight(OwnershipLedger.Owner destination) {
		if (destination == null) return 0;
		int count = 0;
		for (var offer : active.values()) {
			if (offer.destination().equals(destination)) count++;
		}
		return count;
	}

	/** Abort one live attempt on request, for example when eligibility or the connection is lost. */
	public boolean abort(long attemptId, long now) {
		var offer = active.get(attemptId);
		if (offer == null) return false;
		abortAttempt(offer, now);
		drain();
		return true;
	}

	/**
	 * Process on server ticks: retry a recheck that did not allow the stop yet, dispatch every expired
	 * attempt's abort, and re-send an abort the old owner has not confirmed.
	 */
	public void expire(long now) {
		retryStops(now);
		for (var abort : ledger.expire(now)) {
			var offer = abort.offer();
			active.remove(offer.id());
			awaitingStop.remove(offer.id());
			awaitingSaid.remove(offer.id());
			begun.remove(offer.id());
			ended(offer.id());
			// An expired attempt will never be asked about again, so the rule's evidence for it goes with it.
			forgetRule(offer);
			aborted(offer);
			var payload = abortPayload(abort);
			if (abort.cancelStop()) unconfirmed.put(offer.id(), new Unconfirmed(offer, payload, now + ABORT_RETRY_TICKS));
			dispatchAbort(offer, payload, now);
		}
		retryAborts(now);
		drain();
	}

	/** The aborts still waiting for the old owner's confirmation, each with the roles it must reach. */
	public List<PendingAbort> pendingAborts() {
		return unconfirmed.values().stream()
			.map(pending -> new PendingAbort(pending.offer.source(), pending.offer.destination(), pending.payload))
			.toList();
	}

	/**
	 * A session the caller has established is gone. As a source it stops owing abort confirmations, and the ledger
	 * keeps that fence for the disconnect-recovery path. As a destination it can never install the state it prepared,
	 * so every attempt it holds as the destination is aborted instead of being kept: the attempt's reservation fences
	 * the unit, and a marker relayed to a session that no longer exists is a stop the chain waits for forever. The
	 * abort goes to the source, which is still there to confirm it, and the unit is offered again.
	 */
	public void abandon(OwnershipLedger.Owner gone, long now) {
		if (gone == null) return;
		var iterator = unconfirmed.values().iterator();
		while (iterator.hasNext()) {
			var pending = iterator.next();
			if (!pending.offer.source().equals(gone)) continue;
			iterator.remove();
			CoWorldLog.debug("[handover] abort abandoned attempt={} source={}", pending.offer.id(), gone);
		}
		for (var offer : List.copyOf(active.values())) {
			if (!offer.destination().equals(gone)) continue;
			CoWorldLog.info("[handover] attempt abandoned because its destination session is gone attempt={} destination={}",
				offer.id(), gone);
			abortAttempt(offer, now);
		}
		drain();
	}

	/** Entry point for one authenticated inbound message. */
	public void receive(OwnershipLedger.Owner reporter, CustomPacketPayload payload, long now) {
		if (reporter == null || payload == null) return;
		queue.add(new Inbound(reporter, payload, now));
		drain();
	}

	private Optional<OwnershipLedger.Offer> start(OwnershipLedger.Offer offer, long now) {
		if (offer == null || active.containsKey(offer.id())) return Optional.empty();
		if (peers.apply(offer.source()) == null || peers.apply(offer.destination()) == null) {
			abortAttempt(offer, now);
			drain();
			return Optional.empty();
		}
		active.put(offer.id(), offer);
		starting = offer.id();
		startingCommitted = false;
		try {
			CoWorldLog.debug("[handover] offer attempt={} dimension={} chunks={} source={} destination={} tick={}",
				offer.id(), offer.unit().dimension(), offer.unit().chunks().size(), offer.source(),
				offer.destination(), now);
			var payload = new HandoverPackets.Offer(offer.id(), offer.unit(), ownerRef(offer.source()),
				ownerRef(offer.destination()), offer.sourceGenerations());
			send(offer.source(), offer.id(), payload, now);
			send(offer.destination(), offer.id(), payload, now);
			drain();
			return active.containsKey(offer.id()) || startingCommitted ? Optional.of(offer) : Optional.empty();
		} finally {
			starting = null;
		}
	}

	private void drain() {
		if (draining) return;
		draining = true;
		try {
			Object next;
			while ((next = queue.poll()) != null) {
				if (next instanceof Outbound outbound) deliver(outbound);
				else handle((Inbound) next);
			}
		} finally {
			draining = false;
		}
	}

	private void deliver(Outbound outbound) {
		var peer = peers.apply(outbound.target());
		if (peer == null) {
			refused(outbound.attemptId(), "no peer for the target role target=" + outbound.target());
			abortAttempt(outbound.attemptId(), outbound.now());
			return;
		}
		try {
			peer.deliver(outbound.payload());
		} catch (RuntimeException exception) {
			refused(outbound.attemptId(), "delivery failed");
			abortAttempt(outbound.attemptId(), outbound.now());
		}
	}

	private void handle(Inbound message) {
		switch (message.payload()) {
			case HandoverPackets.Ready ready -> ready(ready, message.reporter(), message.now());
			case HandoverPackets.FinalMarker marker -> finalMarker(marker, message.reporter(), message.now());
			case HandoverPackets.Installed installed -> installed(installed, message.reporter(), message.now());
			case HandoverPackets.InstallRefused refused ->
				installRefused(refused, message.reporter(), message.now());
			case HandoverPackets.AbortApplied applied -> abortApplied(applied, message.reporter(), message.now());
			case HandoverPackets.SnapshotRefused refused -> snapshotRefusals.accept(message.reporter(), refused);
			default -> { }
		}
	}

	private void ready(HandoverPackets.Ready ready, OwnershipLedger.Owner reporter, long now) {
		var offer = active.get(ready.attemptId());
		if (offer == null) {
			// A readiness this coordinator has no attempt for is dropped, and until this line existed the drop was
			// invisible: the destination's chain waits for the stop that readiness should have earned, with nothing in
			// either log saying the readiness arrived at all.
			CoWorldLog.info("[handover] ready for an attempt this coordinator does not hold attempt={}",
				ready.attemptId());
			return;
		}
		if (!ledger.ready(offer, reporter, ledgerBoundary(ready.installed()), now)) {
			CoWorldLog.info("[handover] readiness refused attempt={} reporter={}", offer.id(), reporter);
			return;
		}
		var refusal = stopRule(offer).refusal(offer);
		if (!ledger.requestStop(offer, refusal == null, now)) {
			awaitingStop.add(offer.id());
			var reason = refusal == null ? "the ledger did not take the stop yet" : refusal;
			awaitingSaid.computeIfAbsent(offer.id(), id -> new LinkedHashSet<>()).add(reason);
			// Not a failure yet: docs/handover.md lets the eligibility recheck refuse the stop and retry it, so the
			// line says which of the two happened, and now which clause answered no.
			CoWorldLog.info("[handover] stop not requested yet attempt={} awaiting the eligibility recheck reason={}",
				offer.id(), reason);
			return;
		}
		CoWorldLog.info("[handover] stop sent attempt={} source={} tick={}", offer.id(), offer.source(), now);
		stop(offer, now);
	}

	private void retryStops(long now) {
		if (awaitingStop.isEmpty()) return;
		var iterator = awaitingStop.iterator();
		while (iterator.hasNext()) {
			var offer = active.get(iterator.next());
			if (offer == null) continue;
			var refusal = stopRule(offer).refusal(offer);
			if (refusal != null) {
				// The clause that answers no can change while the stop waits: the destination's child can stop, a
				// member can be occupied again, the topology can lose the dimension. One line per distinct reason
				// keeps a long wait readable without repeating the same sentence on every tick. An id only enters
				// awaitingStop in ready(), which records its reason set in the same breath, so the set is there.
				var said = awaitingSaid.get(offer.id());
				if (said != null && said.add(refusal)) {
					CoWorldLog.info("[handover] stop still not requested attempt={} reason={}", offer.id(), refusal);
				}
				continue;
			}
			if (!ledger.requestStop(offer, true, now)) continue;
			iterator.remove();
			awaitingSaid.remove(offer.id());
			stop(offer, now);
		}
	}

	private void stop(OwnershipLedger.Offer offer, long now) {
		CoWorldLog.debug("[handover] stop attempt={} tick={}", offer.id(), now);
		send(offer.source(), offer.id(), new HandoverPackets.Stop(offer.id(), offer.unit()), now);
	}

	private void finalMarker(HandoverPackets.FinalMarker marker, OwnershipLedger.Owner reporter, long now) {
		var offer = active.get(marker.attemptId());
		if (offer == null) return;
		if (!ledger.sourceStopped(offer, reporter, ledgerFinalState(marker.state()), now)) {
			refused(offer.id(), "final marker refused reporter=" + reporter + " destination=" + offer.destination());
			return;
		}
		CoWorldLog.debug("[handover] final marker attempt={} tick={} destination={}", offer.id(), now,
			offer.destination());
		send(offer.destination(), offer.id(), marker, now);
	}

	/**
	 * The destination's answer that this attempt's unit will not install there, with the cause it gave.
	 *
	 * <p>The attempt ends here rather than at its offer timeout, and the unit is not offered to that destination again
	 * for the session. A chunk whose own state this child cannot read refuses every attempt at the same state, so
	 * retrying it only spends the deadline the caller is waiting on; the real server keeps simulating the unit in the
	 * meantime, which is the safe side of the choice.
	 */
	private void installRefused(HandoverPackets.InstallRefused refused, OwnershipLedger.Owner reporter, long now) {
		var offer = active.get(refused.attemptId());
		if (offer == null) {
			CoWorldLog.debug("[handover] install refusal for an attempt this coordinator does not hold attempt={}",
				refused.attemptId());
			return;
		}
		if (!offer.destination().equals(reporter)) {
			// The reporter is taken from the authenticated connection, so a refusal from a role this attempt does not
			// name is another session's message or a stale one, and neither may end this attempt.
			CoWorldLog.info("[handover] install refusal from a role the attempt does not name attempt={} reporter={}",
				refused.attemptId(), reporter);
			return;
		}
		CoWorldLog.info("[handover] install refused attempt={} unit={} reason={}", refused.attemptId(), offer.unit(),
			refused.reason());
		refusedUnits.put(new RefusedUnit(offer.destination(), offer.unit()), refused.reason());
		while (refusedUnits.size() > MAX_REFUSED_UNITS) {
			refusedUnits.remove(refusedUnits.keySet().iterator().next());
		}
		abort(refused.attemptId(), now);
	}

	private void installed(HandoverPackets.Installed installed, OwnershipLedger.Owner reporter, long now) {
		var offer = active.get(installed.attemptId());
		if (offer == null) return;
		var commit = ledger.destinationInstalled(offer, reporter, ledgerFinalState(installed.state()), now);
		if (commit.isEmpty()) {
			refused(offer.id(), "installation refused");
			return;
		}
		active.remove(offer.id());
		awaitingStop.remove(offer.id());
		awaitingSaid.remove(offer.id());
		begun.remove(offer.id());
		forgetRule(offer);
		if (starting != null && starting == offer.id()) startingCommitted = true;
		var ownership = commit.get().ownership();
		CoWorldLog.debug("[handover] commit attempt={} owner={} generation={} tick={}",
			offer.id(), ownership.owner(), ownership.generation(), now);
		try {
			commits.accept(commit.get());
		} catch (RuntimeException listenerFailed) {
			CoWorldLog.debug("[handover] commit listener failed attempt={} reason={}", offer.id(),
				listenerFailed.getMessage());
		}
		var payload = new HandoverPackets.Commit(offer.id(), ownerRef(ownership.owner()), ownership.generation());
		send(offer.destination(), offer.id(), payload, now);
		send(offer.source(), offer.id(), payload, now);
		ended(offer.id());
	}

	private void abortApplied(HandoverPackets.AbortApplied applied, OwnershipLedger.Owner reporter, long now) {
		var pending = unconfirmed.get(applied.attemptId());
		if (pending == null) return;
		if (!ledger.abortApplied(pending.offer, reporter)) {
			refused(pending.offer.id(), "abort confirmation refused");
			return;
		}
		unconfirmed.remove(applied.attemptId());
		CoWorldLog.debug("[handover] abort applied attempt={} tick={}", pending.offer.id(), now);
	}

	private void retryAborts(long now) {
		if (unconfirmed.isEmpty()) return;
		for (var pending : unconfirmed.values()) {
			if (now < pending.nextRetry) continue;
			if (pending.retries >= ABORT_REPORT_AFTER_RETRIES && !pending.reported) {
				// Said once and never dropped: the abort keeps going, because the ledger still holds the attempt's
				// reservation and a source that was stopped stays stopped until the abort is applied. What the operator
				// needs is the attempt, the unit and the two roles it has to reach, plus what the last delivery said, so
				// the teardown that failed to answer can be found instead of the retry being counted in silence for the
				// life of the process.
				pending.reported = true;
				CoWorldLog.info("[handover] abort unconfirmed attempt={} unit={} chunks={} source={} destination={}"
					+ " retries={} reason={}", pending.offer.id(), pending.offer.unit().dimension(),
					pending.offer.unit().chunks().size(), pending.offer.source(), pending.offer.destination(),
					pending.retries, pending.lastRefusal);
			}
			pending.retries++;
			pending.nextRetry = now + ABORT_RETRY_TICKS;
			CoWorldLog.debug("[handover] abort retry attempt={} tick={}", pending.offer.id(), now);
			dispatchAbort(pending.offer, pending.payload, now);
		}
	}

	private void abortAttempt(long attemptId, long now) {
		var offer = active.get(attemptId);
		if (offer != null) abortAttempt(offer, now);
	}

	private void abortAttempt(OwnershipLedger.Offer offer, long now) {
		active.remove(offer.id());
		awaitingStop.remove(offer.id());
		awaitingSaid.remove(offer.id());
		begun.remove(offer.id());
		// The attempt is over from here, whether or not the ledger still has a reservation to retire.
		ended(offer.id());
		aborted(offer);
		// An applied abort ends the attempt for good, so the rule keeps no evidence for it.
		forgetRule(offer);
		var abort = ledger.abort(offer);
		if (abort.isEmpty()) return;
		var payload = abortPayload(abort.get());
		if (abort.get().cancelStop()) {
			unconfirmed.put(offer.id(), new Unconfirmed(offer, payload, now + ABORT_RETRY_TICKS));
		}
		dispatchAbort(offer, payload, now);
	}

	private static HandoverPackets.Abort abortPayload(OwnershipLedger.Abort abort) {
		return new HandoverPackets.Abort(abort.offer().id(), abort.cancelStop(),
			abort.stopped().map(HandoverCoordinator::wireFinalState).orElse(null));
	}

	private void dispatchAbort(OwnershipLedger.Offer offer, HandoverPackets.Abort payload, long now) {
		CoWorldLog.debug("[handover] abort attempt={} cancel_stop={} tick={}",
			offer.id(), payload.cancelStop(), now);
		send(offer.source(), offer.id(), payload, now);
		send(offer.destination(), offer.id(), payload, now);
	}

	private void send(OwnershipLedger.Owner target, long attemptId, CustomPacketPayload payload, long now) {
		queue.add(new Outbound(target, attemptId, payload, now));
	}

	private void refused(long attemptId, String reason) {
		CoWorldLog.debug("[handover] refused attempt={} reason={}", attemptId, reason);
		// An abort still waiting for a confirmation records why its last delivery failed - no peer, a throw, or a
		// confirmation the ledger refused - so the line that reports it names the cause and not only the count.
		var pending = unconfirmed.get(attemptId);
		if (pending != null) pending.lastRefusal = reason;
	}

	private static HandoverPackets.OwnerRef ownerRef(OwnershipLedger.Owner owner) {
		return owner instanceof OwnershipLedger.SubServer subServer
			? new HandoverPackets.OwnerRef(subServer.sessionId()) : HandoverPackets.OwnerRef.REAL_SERVER;
	}

	private static OwnershipLedger.Boundary ledgerBoundary(HandoverPackets.Boundary boundary) {
		var chunks = new HashMap<ChunkPos, OwnershipLedger.Frontier>(boundary.chunks().size());
		boundary.chunks().forEach((chunk, frontier) ->
			chunks.put(chunk, new OwnershipLedger.Frontier(frontier.completedTick(), frontier.version())));
		return new OwnershipLedger.Boundary(chunks);
	}

	private static OwnershipLedger.FinalState ledgerFinalState(HandoverPackets.FinalState state) {
		return new OwnershipLedger.FinalState(state.lastCompletedTicksAtStop(),
			ledgerBoundary(state.boundary()), state.stateId());
	}

	private static HandoverPackets.Boundary wireBoundary(OwnershipLedger.Boundary boundary) {
		var chunks = new HashMap<ChunkPos, HandoverPackets.Frontier>(boundary.chunks().size());
		boundary.chunks().forEach((chunk, frontier) ->
			chunks.put(chunk, new HandoverPackets.Frontier(frontier.completedTick(), frontier.version())));
		return new HandoverPackets.Boundary(chunks);
	}

	private static HandoverPackets.FinalState wireFinalState(OwnershipLedger.FinalState state) {
		return new HandoverPackets.FinalState(state.lastCompletedTicksAtStop(),
			wireBoundary(state.boundary()), state.stateId());
	}
}
