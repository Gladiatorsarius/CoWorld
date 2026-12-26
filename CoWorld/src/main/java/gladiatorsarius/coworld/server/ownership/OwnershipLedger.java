package gladiatorsarius.coworld.server.ownership;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * Real-server authority for single-source handovers and detached consolidation reservations. Use
 * on one serialized server thread, including reads. The caller owns eligibility, exact topology,
 * authenticated sessions, snapshot/delta
 * verification and delivery of stop, abort and commit. This ledger does not run or install state.
 * In particular, the caller must project trusted acknowledged-input floors from authoritative
 * input/installation state under the same serialization boundary, not infer them from frontiers.
 */
public final class OwnershipLedger {
	public sealed interface Owner permits RealServer, SubServer {}
	public enum RealServer implements Owner { INSTANCE }

	/** The accepted session ID, not the player ID, so reconnecting cannot inherit authority. */
	public record SubServer(UUID sessionId) implements Owner {
		public SubServer {
			Objects.requireNonNull(sessionId, "sessionId");
		}
	}

	public record Ownership(Owner owner, long generation) {}

	private sealed interface Fence permits Offer, ConsolidationHold {}

	/** Attempt identity is never reused within this ledger. Generations identify the source chunks. */
	public record Offer(long id, TransferUnit unit, Owner source, Owner destination,
			Map<ChunkPos, Long> sourceGenerations, long offeredAt) implements Fence {
		public Offer {
			sourceGenerations = Map.copyOf(sourceGenerations);
		}
	}

	public enum ReservationStatus { ACTIVE, EXPIRED_PENDING_RETIREMENT, CANCELING }

	public sealed interface ReservationView permits Reservation, ConsolidationOccupancy {}

	/** The exact ordinary ledger offer, not a claim, readiness attestation or permission to tick. */
	public record Reservation(Offer offer, ReservationStatus status) implements ReservationView {}

	/** Read-only occupancy, never a token that can release a hold. */
	public enum ConsolidationOccupancy implements ReservationView { HELD }

	/** Identity token for one exact local hold. It cannot enter the ordinary handover phases. */
	public static final class ConsolidationHold implements Fence {
		private final TransferUnit unit;
		private final Map<ChunkPos, HeldMember> members;
		private ConsolidationReadiness readiness;

		private ConsolidationHold(TransferUnit unit, Map<ChunkPos, HeldMember> members) {
			this.unit = unit;
			this.members = Map.copyOf(members);
		}

		TransferUnit unit() {
			return unit;
		}
	}

	/** Actual committed facts captured by the all-members reservation check. A new chunk has no floor. */
	record HeldMember(Ownership ownership, Frontier floor) {}

	/** Created only by this ledger after checking the original hold against its reservation index. */
	static final class ReadinessBinding {
		private final ConsolidationHold hold;

		private ReadinessBinding(ConsolidationHold hold) {
			this.hold = hold;
		}

		ConsolidationHold hold() { return hold; }
		Map<ChunkPos, HeldMember> members() { return hold.members; }
	}

	/**
	 * Immutable historical view of one exact live hold's complete preparation evidence. It carries
	 * the exact hold identity and its whole unit, the local generations and each source's separate
	 * history boundaries. It is not live attestation, an eligibility to stop, a stop boundary or a
	 * claim that the frontier is still current, and it carries no transport identity, epoch or attempt.
	 */
	record ConsolidationStopProposal(ConsolidationHold hold, ConsolidationReadiness.PreparedRoster roster) {
		ConsolidationStopProposal {
			Objects.requireNonNull(hold, "hold");
			Objects.requireNonNull(roster, "roster");
		}
	}

	public record MemberView(Ownership ownership, Optional<ReservationView> reservation) {}

	/** Immutable point-in-time facts for exactly this dimension and its requested members. */
	public record UnitView(TransferUnit unit, Map<ChunkPos, MemberView> members) {
		public UnitView {
			members = Map.copyOf(members);
		}
	}

	public record Frontier(long completedTick, long version) {
		public Frontier {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk frontier");
		}

		boolean atOrAfter(Frontier prior) {
			return completedTick == prior.completedTick ? version == prior.version
				: completedTick > prior.completedTick && version >= prior.version;
		}
	}

	/** Every member's frontier, including unchanged chunks. A unit may contain distinct histories. */
	public record Boundary(Map<ChunkPos, Frontier> chunks) {
		public Boundary {
			chunks = Map.copyOf(chunks);
		}
	}

	/**
	 * For each history the source reports its last completed tick when it received stop and the
	 * actual stopped frontier. Report that tick for every member of that history. The state ID
	 * correlates the exact marker and verified installed state; it is not an integrity check. The
	 * caller must bind it to verified state, never infer it from expected metadata.
	 */
	public record FinalState(Map<ChunkPos, Long> lastCompletedTicksAtStop, Boundary boundary, UUID stateId) {
		public FinalState {
			lastCompletedTicksAtStop = Map.copyOf(lastCompletedTicksAtStop);
			Objects.requireNonNull(boundary, "boundary");
			Objects.requireNonNull(stateId, "stateId");
		}
	}

	public record Commit(Offer offer, Ownership ownership, FinalState installed) {
		public long nextLogicalTick(ChunkPos member) {
			return installed.boundary().chunks().get(member).completedTick() + 1;
		}
	}

	/**
	 * Retire the attempt at both endpoints. If cancelStop is set, cancel any pending stop or resume
	 * the old owner from its actual stopped state. The source may have stopped before its marker
	 * reached the ledger, so an absent marker does not remove the obligation to cancel that stop.
	 * Fence by exact attempt: cancel-before-stop suppresses late stop; repeated cancel is idempotent
	 * and an old cancel cannot resume a newer stop. Discard destination work by exact attempt too.
	 */
	public record Abort(Offer offer, boolean cancelStop, Optional<FinalState> stopped) {}

	private enum Phase { PREPARING, READY, STOP_REQUESTED, STOPPED }
	private record Chunk(Identifier dimension, ChunkPos position) {
		private Chunk {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}
	private record Committed(Ownership ownership, Frontier frontier) {}

	private static final Ownership INITIAL = new Ownership(RealServer.INSTANCE, 0);
	// Retains every transferred chunk for this ledger's lifetime, including hand-back to the server.
	// Production reclamation must rehydrate the committed generation and frontier before reuse;
	// forgetting an entry here would revive generation zero and admit stale state.
	private final Map<Chunk, Committed> committed = new HashMap<>();
	// One per-member index for both kinds of fence. An ordinary offer stays indexed until retired,
	// including while canceling; time passing alone does not release either kind of fence.
	private final Map<Chunk, Fence> reserved = new HashMap<>();
	private final Map<Long, Attempt> attempts = new LinkedHashMap<>();
	private final Map<Long, Offer> canceling = new HashMap<>();
	private final long timeoutTicks;
	private long lastId;

	public OwnershipLedger(long timeoutTicks) {
		if (timeoutTicks <= 0) throw new IllegalArgumentException("non-positive offer timeout");
		this.timeoutTicks = timeoutTicks;
	}

	/** The committed owner remains unchanged while stopped; only the source role may stop/resume ticks. */
	public Ownership ownership(Identifier dimension, ChunkPos position) {
		var current = committed.get(new Chunk(dimension, position));
		return current == null ? INITIAL : current.ownership();
	}

	/** Read on the server thread at the current server tick, without retiring expired offers. */
	public UnitView view(TransferUnit unit, long now) {
		var members = new HashMap<ChunkPos, MemberView>();
		for (var position : unit.chunks()) {
			var chunk = new Chunk(unit.dimension(), position);
			var current = committed.get(chunk);
			var fence = reserved.get(chunk);
			var reservation = Optional.<ReservationView>empty();
			if (fence instanceof Offer offer) {
				var attempt = attempts.get(offer.id());
				var status = attempt == null ? ReservationStatus.CANCELING
					: expired(attempt, now) ? ReservationStatus.EXPIRED_PENDING_RETIREMENT : ReservationStatus.ACTIVE;
				reservation = Optional.of(new Reservation(offer, status));
			} else if (fence instanceof ConsolidationHold) {
				reservation = Optional.of(ConsolidationOccupancy.HELD);
			}
			members.put(position, new MemberView(current == null ? INITIAL : current.ownership(), reservation));
		}
		return new UnitView(unit, members);
	}

	/**
	 * Only an exact live offer for the entire requested unit can be ignored as a blocker during
	 * the caller's synchronous eligibility recheck. Pass the offer bound to that caller's attempt
	 * on this ledger, not an unauthenticated claim. The returned facts still show its reservation;
	 * this does not certify topology, sync readiness or any other prerequisite for stop.
	 */
	public Optional<UnitView> revalidationView(TransferUnit unit, Offer own, long now) {
		var attempt = find(own);
		if (attempt == null || now < own.offeredAt() || expired(attempt, now) || !attempt.offer.unit().equals(unit)) {
			return Optional.empty();
		}
		return Optional.of(view(unit, now));
	}

	/**
	 * Check the ID budget before the first offer in an owner-thread batch. This does not reserve
	 * capacity or check unit eligibility. No other offers may interleave with the checked batch.
	 */
	public boolean hasOfferIdCapacity(int offerCount) {
		return offerCount >= 0 && lastId <= Long.MAX_VALUE - offerCount;
	}

	/**
	 * Reserve every member and start the timeout when sending the first offer (not on retransmit).
	 * Pass nonnegative, nondecreasing real-server ticks throughout this ledger's lifetime. No offer
	 * is created for overlapping reservations, mixed sources, or a unit already at its destination.
	 */
	public Optional<Offer> offer(TransferUnit unit, Owner source, Owner destination, long now) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(destination, "destination");
		if (now < 0) throw new IllegalArgumentException("negative server tick");
		if (source.equals(destination)) return Optional.empty();
		var sourceGenerations = new HashMap<ChunkPos, Long>();
		long maxGeneration = 0;
		for (var position : unit.chunks()) {
			var chunk = new Chunk(unit.dimension(), position);
			if (reserved.containsKey(chunk)) return Optional.empty();
			var previous = committed.get(chunk);
			var current = previous == null ? INITIAL : previous.ownership();
			if (!source.equals(current.owner()) || current.generation() == Long.MAX_VALUE) return Optional.empty();
			sourceGenerations.put(position, current.generation());
			maxGeneration = Math.max(maxGeneration, current.generation());
		}
		lastId = Math.incrementExact(lastId);
		var offer = new Offer(lastId, unit, source, destination, sourceGenerations, now);
		var attempt = new Attempt(offer, maxGeneration + 1);
		attempts.put(offer.id(), attempt);
		for (var position : unit.chunks()) reserved.put(new Chunk(unit.dimension(), position), offer);
		return Optional.of(offer);
	}

	// Only call from the synchronous, successfully reclassified consolidation path, never from a Plan API.
	Optional<ConsolidationHold> reserveConsolidation(TransferUnit unit, Map<ChunkPos, Ownership> expected) {
		if (!unit.chunks().equals(expected.keySet())) return Optional.empty();
		var members = new HashMap<ChunkPos, HeldMember>();
		for (var entry : expected.entrySet()) {
			var chunk = new Chunk(unit.dimension(), entry.getKey());
			var previous = committed.get(chunk);
			var current = previous == null ? INITIAL : previous.ownership();
			if (reserved.containsKey(chunk) || !current.equals(entry.getValue())) return Optional.empty();
			members.put(entry.getKey(), new HeldMember(current, previous == null ? null : previous.frontier()));
		}
		var hold = new ConsolidationHold(unit, members);
		for (var position : unit.chunks()) reserved.put(new Chunk(unit.dimension(), position), hold);
		return Optional.of(hold);
	}

	/** Bind detached preparation evidence for this exact hold, on the serialized ledger thread. */
	Optional<ConsolidationReadiness> bindConsolidationReadiness(ConsolidationHold hold) {
		if (!holdsEveryMember(hold)) return Optional.empty();
		if (hold.readiness == null) hold.readiness = new ConsolidationReadiness(new ReadinessBinding(hold));
		return Optional.of(hold.readiness);
	}

	/**
	 * Read one exact live hold's complete preparation evidence as one immutable historical view.
	 * Never binds a tracker: a hold without one has no evidence to propose. The result is
	 * point-in-time evidence, not permission to stop and not a claim that the frontier is still
	 * current. It carries no transport identity, epoch, attempt or stop tick.
	 */
	Optional<ConsolidationStopProposal> proposeConsolidationStop(ConsolidationHold hold) {
		if (!holdsEveryMember(hold) || hold.readiness == null) return Optional.empty();
		return hold.readiness.prepared().map(roster -> new ConsolidationStopProposal(hold, roster));
	}

	boolean retireConsolidation(ConsolidationHold hold) {
		if (!holdsEveryMember(hold)) return false;
		for (var position : hold.unit.chunks()) reserved.remove(new Chunk(hold.unit.dimension(), position));
		if (hold.readiness != null) {
			hold.readiness.retire();
			hold.readiness = null;
		}
		return true;
	}

	private boolean holdsEveryMember(ConsolidationHold hold) {
		if (hold == null) return false;
		for (var position : hold.unit.chunks()) {
			if (reserved.get(new Chunk(hold.unit.dimension(), position)) != hold) return false;
		}
		return true;
	}

	/** Record explicitly installed snapshot/deltas reported by the authenticated destination. */
	public boolean ready(Offer offer, Owner reporter, Boundary installed, long now) {
		var attempt = inPhase(offer, Phase.PREPARING, now);
		if (attempt == null || !offer.destination().equals(reporter) || installed == null
				|| !offer.unit().chunks().equals(installed.chunks().keySet())) return false;
		for (var entry : installed.chunks().entrySet()) {
			var previous = committed.get(new Chunk(offer.unit().dimension(), entry.getKey()));
			if (previous != null && !entry.getValue().atOrAfter(previous.frontier())) return false;
		}
		attempt.ready = installed;
		attempt.phase = Phase.READY;
		return true;
	}

	/** On success send stop once, after rechecking unit eligibility including the occupied-chunk rule. */
	public boolean requestStop(Offer offer, boolean eligible, long now) {
		var attempt = inPhase(offer, Phase.READY, now);
		if (!eligible || attempt == null) return false;
		attempt.phase = Phase.STOP_REQUESTED;
		return true;
	}

	/** Record the authenticated source's final marker after it processes this attempt's stop. */
	public boolean sourceStopped(Offer offer, Owner reporter, FinalState stopped, long now) {
		var attempt = inPhase(offer, Phase.STOP_REQUESTED, now);
		if (attempt == null || !offer.source().equals(reporter) || stopped == null) return false;
		var members = offer.unit().chunks();
		var frontiers = stopped.boundary().chunks();
		var atStop = stopped.lastCompletedTicksAtStop();
		if (!members.equals(frontiers.keySet()) || !members.equals(atStop.keySet())) return false;
		for (var entry : attempt.ready.chunks().entrySet()) {
			long stopBase = atStop.get(entry.getKey());
			var finalFrontier = frontiers.get(entry.getKey());
			if (stopBase < entry.getValue().completedTick() || finalFrontier.completedTick() == Long.MAX_VALUE
					|| finalFrontier.completedTick() - 1 != stopBase || !finalFrontier.atOrAfter(entry.getValue())) return false;
		}
		attempt.stopped = stopped;
		attempt.phase = Phase.STOPPED;
		return true;
	}

	/**
	 * Commit only on the destination's explicit, exact install confirmation. All members change
	 * together on the server thread and receive a common generation newer than every source member.
	 */
	public Optional<Commit> destinationInstalled(Offer offer, Owner reporter, FinalState installed, long now) {
		var attempt = inPhase(offer, Phase.STOPPED, now);
		if (attempt == null || !offer.destination().equals(reporter) || !attempt.stopped.equals(installed)) {
			return Optional.empty();
		}
		var ownership = new Ownership(offer.destination(), attempt.nextGeneration);
		for (var entry : installed.boundary().chunks().entrySet()) {
			committed.put(new Chunk(offer.unit().dimension(), entry.getKey()), new Committed(ownership, entry.getValue()));
		}
		attempts.remove(offer.id());
		release(offer);
		return Optional.of(new Commit(offer, ownership, installed));
	}

	public Optional<Abort> abort(Offer offer) {
		var attempt = find(offer);
		if (attempt == null) return Optional.empty();
		attempts.remove(offer.id());
		return Optional.of(retire(attempt));
	}

	/**
	 * The authenticated old owner confirms it applied this exact cancel, fenced all stale stop
	 * deliveries and, if already stopped, resumed from its actual final state. Until then no
	 * overlapping retry can start. A vanished source needs separate disconnect recovery; never
	 * fabricate this acknowledgement to release a reservation.
	 */
	public boolean abortApplied(Offer offer, Owner reporter) {
		if (offer == null || !offer.source().equals(reporter) || !offer.equals(canceling.get(offer.id()))) return false;
		canceling.remove(offer.id());
		release(offer);
		return true;
	}

	/** Process on server ticks and dispatch every returned abort. Unsent expiry cannot authorize commit. */
	public List<Abort> expire(long now) {
		if (attempts.isEmpty()) return List.of();
		var iterator = attempts.values().iterator();
		ArrayList<Abort> expired = null;
		while (iterator.hasNext()) {
			var attempt = iterator.next();
			if (!expired(attempt, now)) break;
			if (expired == null) expired = new ArrayList<>();
			iterator.remove();
			expired.add(retire(attempt));
		}
		return expired == null ? List.of() : List.copyOf(expired);
	}

	private Attempt find(Offer offer) {
		if (offer == null) return null;
		var attempt = attempts.get(offer.id());
		return attempt != null && attempt.offer.equals(offer) ? attempt : null;
	}

	private Attempt inPhase(Offer offer, Phase phase, long now) {
		var attempt = find(offer);
		return attempt != null && attempt.phase == phase && now >= offer.offeredAt() && !expired(attempt, now)
			? attempt : null;
	}

	private boolean expired(Attempt attempt, long now) {
		return now >= attempt.offer.offeredAt() && now - attempt.offer.offeredAt() >= timeoutTicks;
	}

	private Abort retire(Attempt attempt) {
		boolean cancelStop = attempt.phase == Phase.STOP_REQUESTED || attempt.phase == Phase.STOPPED;
		if (cancelStop) canceling.put(attempt.offer.id(), attempt.offer);
		else release(attempt.offer);
		return new Abort(attempt.offer, cancelStop, Optional.ofNullable(attempt.stopped));
	}

	private void release(Offer offer) {
		for (var position : offer.unit().chunks()) reserved.remove(new Chunk(offer.unit().dimension(), position));
	}

	private static final class Attempt {
		private final Offer offer;
		private final long nextGeneration;
		private Phase phase = Phase.PREPARING;
		private Boundary ready;
		private FinalState stopped;

		private Attempt(Offer offer, long nextGeneration) {
			this.offer = offer;
			this.nextGeneration = nextGeneration;
		}
	}
}
