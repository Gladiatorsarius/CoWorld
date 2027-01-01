package gladiatorsarius.coworld.server.ownership;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CancelEvidence;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Cancellation;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CommitPlan;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Endpoint;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Group;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Id;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.NativeCommit;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Progress;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Reclaim;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Scope;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Source;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Stopped;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Terminal;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * Real-server authority for single-source handovers and detached whole-hold consolidation. Use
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
		private final long grantedAt;
		private ConsolidationReadiness readiness;
		private ConsolidationAttempts attempts;

		private ConsolidationHold(TransferUnit unit, Map<ChunkPos, HeldMember> members, long grantedAt) {
			this.unit = unit;
			this.members = Map.copyOf(members);
			this.grantedAt = grantedAt;
		}

		TransferUnit unit() {
			return unit;
		}

		/** The members this hold covers, with the committed facts the reservation checked. Read-only. */
		Map<ChunkPos, HeldMember> members() {
			return members;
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
	/**
	 * How many times committed ownership has moved. A caller that has to look at the ownership every tick compares this
	 * instead of reading the map: the number only changes when a commit does, and the map itself keeps every chunk it
	 * has ever handed over.
	 */
	private long commits;
	// The unit each chunk was last committed under, so a caller can ask which unit a chunk belongs to without
	// scanning every unit. Written only on commit: an abort leaves the previous entry, because the chunk is still in
	// the unit it was committed under last. A reclaim clears it: the chunk is the real server's again and no unit
	// covers it, so a seam that reads this map does not hand home a unit that is already home.
	private final Map<Chunk, TransferUnit> units = new HashMap<>();
	// One per-member index for both kinds of fence. An ordinary offer stays indexed until retired,
	// including while canceling; time passing alone does not release either kind of fence.
	private final Map<Chunk, Fence> reserved = new HashMap<>();
	private java.util.function.Consumer<Commit> onCommit = commit -> { };
	private final Map<Long, Attempt> attempts = new LinkedHashMap<>();
	private final Map<Long, Offer> canceling = new HashMap<>();
	private final long timeoutTicks;
	private UUID consolidationIncarnation;
	private long lastId;

	public OwnershipLedger(long timeoutTicks) {
		if (timeoutTicks <= 0) throw new IllegalArgumentException("non-positive offer timeout");
		this.timeoutTicks = timeoutTicks;
	}

	/**
	 * The ledger's handover offer timeout: how long an offer may stay unanswered. A caller that has to wait on the
	 * ledger's own answer takes its bound from here rather than naming a tick count of its own.
	 */
	public long offerTimeoutTicks() {
		return timeoutTicks;
	}

	/** The committed owner remains unchanged while stopped; only the source role may stop/resume ticks. */
	public Ownership ownership(Identifier dimension, ChunkPos position) {
		var current = committed.get(new Chunk(dimension, position));
		return current == null ? INITIAL : current.ownership();
	}

	/**
	 * The frontier the real server last installed for this chunk: the completed tick and version its committed state
	 * carries. A chunk nobody transferred is at {@link #INITIAL}'s frontier, which is the zero tick and version zero.
	 */
	public Frontier frontier(Identifier dimension, ChunkPos position) {
		var current = committed.get(new Chunk(dimension, position));
		return current == null ? new Frontier(0, 0) : current.frontier();
	}

	/**
	 * How many times committed ownership has moved, which is the only thing that can make a chunk's owner change. A
	 * caller that reconciles every tick compares this rather than walking the map, which keeps every chunk it has ever
	 * handed over.
	 */
	public long commits() {
		return commits;
	}

	/**
	 * The dimensions any session owns at least one committed chunk in: one pass over the committed map, no chunk lists
	 * and no sort, so a caller that only needs the levels to reconcile pays for the ownership it reads and nothing
	 * else. Read-only. Its cost grows with the committed map, so a caller that runs every tick reads it only when
	 * {@link #commits()} moved.
	 */
	public Set<Identifier> offloadedDimensions() {
		var dimensions = new HashSet<Identifier>();
		for (var entry : committed.entrySet()) {
			if (!(entry.getValue().ownership().owner() instanceof SubServer)) continue;
			dimensions.add(entry.getKey().dimension());
		}
		return dimensions;
	}

	/**
	 * Every committed chunk this session owns, by dimension, ordered by chunk X then Z. Read-only: it reserves
	 * nothing and moves nothing. A member a fence still holds is listed, because it is still committed to the
	 * session; retiring that fence is {@link #abandonSource(SubServer)}'s job.
	 */
	public Map<Identifier, List<ChunkPos>> ownedChunks(SubServer session) {
		Objects.requireNonNull(session, "session");
		var byDimension = new LinkedHashMap<Identifier, ArrayList<ChunkPos>>();
		for (var entry : committed.entrySet()) {
			if (!session.equals(entry.getValue().ownership().owner())) continue;
			byDimension.computeIfAbsent(entry.getKey().dimension(), dimension -> new ArrayList<>())
				.add(entry.getKey().position());
		}
		var ordered = new LinkedHashMap<Identifier, List<ChunkPos>>();
		for (var entry : byDimension.entrySet()) {
			var chunks = entry.getValue();
			chunks.sort(Comparator.comparingInt(ChunkPos::x).thenComparingInt(ChunkPos::z));
			ordered.put(entry.getKey(), List.copyOf(chunks));
		}
		return Collections.unmodifiableMap(ordered);
	}

	/**
	 * The attempts this session still sources, in the order they were offered, excluding the ones already expired.
	 * A caller uses it to answer what a live hand-back attempt of that session covers; it decides nothing about
	 * eligibility and moves no ownership.
	 */
	public List<Offer> liveAttempts(SubServer source, long now) {
		Objects.requireNonNull(source, "session");
		if (attempts.isEmpty()) return List.of();
		var live = new ArrayList<Offer>();
		for (var attempt : attempts.values()) {
			if (!source.equals(attempt.offer.source()) || expired(attempt, now)) continue;
			live.add(attempt.offer);
		}
		return List.copyOf(live);
	}

	/**
	 * The unit this chunk was last committed under, or empty when no unit has ever covered it.
	 *
	 * <p>One map lookup, so a caller may ask per chunk per tick without scanning units. Only a commit writes this: a
	 * chunk whose offer was aborted is still in whatever unit it was committed under before, which is what its owner
	 * still says. A chunk a reclaim took back is in no unit, because the real server owns it again.
	 */
	public java.util.Optional<TransferUnit> unitAt(Identifier dimension, ChunkPos position) {
		return java.util.Optional.ofNullable(units.get(new Chunk(dimension, position)));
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
		return grantConsolidationHold(unit, expected, -1);
	}

	/** The coordinator passes the grant tick of a newly classified whole unit, not a later attempt tick. */
	Optional<ConsolidationHold> reserveConsolidation(TransferUnit unit, Map<ChunkPos, Ownership> expected, long now) {
		if (now < 0) throw new IllegalArgumentException("negative server tick");
		return grantConsolidationHold(unit, expected, now);
	}

	private Optional<ConsolidationHold> grantConsolidationHold(TransferUnit unit, Map<ChunkPos, Ownership> expected,
			long grantedAt) {
		if (!unit.chunks().equals(expected.keySet())) return Optional.empty();
		var members = new HashMap<ChunkPos, HeldMember>();
		for (var entry : expected.entrySet()) {
			var chunk = new Chunk(unit.dimension(), entry.getKey());
			var previous = committed.get(chunk);
			var current = previous == null ? INITIAL : previous.ownership();
			if (reserved.containsKey(chunk) || !current.equals(entry.getValue())) return Optional.empty();
			members.put(entry.getKey(), new HeldMember(current, previous == null ? null : previous.frontier()));
		}
		var hold = new ConsolidationHold(unit, members, grantedAt);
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
		if (!holdsEveryMember(hold) || hold.grantedAt >= 0) return false;
		retireHold(hold);
		return true;
	}

	private void retireHold(ConsolidationHold hold) {
		for (var position : hold.unit.chunks()) reserved.remove(new Chunk(hold.unit.dimension(), position));
		hold.attempts = null;
		if (hold.readiness != null) {
			hold.readiness.retire();
			hold.readiness = null;
		}
	}

	/**
	 * Bind one group to a live timed hold, using complete already-proven histories on the owner thread.
	 * The caller independently verifies live source roles, exact history scopes (including local), pause
	 * status and preparation lineage. An unproven scope is not an empty one. No endpoint work is issued.
	 */
	Optional<Group> beginConsolidation(ConsolidationHold hold, Map<Owner, Scope> current, long now) {
		if (current == null || !holdsEveryMember(hold) || hold.attempts != null || !beforeConsolidationDeadline(hold, now)) {
			return Optional.empty();
		}
		var sources = new HashMap<Owner, Map<ChunkPos, HeldMember>>();
		long maxGeneration = 0;
		for (var entry : hold.members.entrySet()) {
			var member = entry.getValue();
			sources.computeIfAbsent(member.ownership().owner(), ignored -> new HashMap<>()).put(entry.getKey(), member);
			maxGeneration = Math.max(maxGeneration, member.ownership().generation());
		}
		if (maxGeneration == Long.MAX_VALUE || !hasOfferIdCapacity(sources.size() + 1)
				|| !sources.keySet().equals(current.keySet())) return Optional.empty();
		var prepared = hold.readiness == null ? null : hold.readiness.prepared().orElse(null);
		for (var entry : sources.entrySet()) {
			var owner = entry.getKey();
			var ready = prepared == null ? null : prepared.remote().get(owner);
			if ((owner instanceof SubServer && ready == null) || current.get(owner) == null
					|| !ConsolidationAttempts.covers(hold.unit.dimension().toString(), entry.getValue(),
							current.get(owner), ready)) return Optional.empty();
		}

		if (consolidationIncarnation == null) consolidationIncarnation = UUID.randomUUID();
		var groupId = new Id(consolidationIncarnation, ++lastId);
		var attempts = new HashMap<Owner, Source>();
		for (var entry : sources.entrySet()) {
			var generations = new HashMap<ChunkPos, Long>();
			entry.getValue().forEach((pos, member) -> generations.put(pos, member.ownership().generation()));
			var unit = new TransferUnit(hold.unit.dimension(), generations.keySet());
			var offer = new Offer(++lastId, unit, entry.getKey(), RealServer.INSTANCE, generations, hold.grantedAt);
			attempts.put(entry.getKey(), new Source(new Id(consolidationIncarnation, offer.id()), offer,
					current.get(entry.getKey()).histories()));
		}
		var group = new Group(groupId, hold, hold.grantedAt, Map.copyOf(attempts),
				new Ownership(RealServer.INSTANCE, maxGeneration + 1));
		hold.attempts = new ConsolidationAttempts(group);
		return Optional.of(group);
	}

	/**
	 * Record possible exposure before the coordinator sends or calls registration. Use its independently
	 * verified epoch and retain this exact endpoint. This does not open an epoch or register at the source.
	 */
	Optional<Endpoint> exposeConsolidationAttempt(Group group, Owner source, long verifiedEpoch, long now) {
		var attempts = activeConsolidation(group, now);
		if (attempts == null) return Optional.empty();
		var progress = attempts.progress.get(source);
		if (progress == null || progress.endpoint != null) return Optional.empty();
		var bound = group.sources().get(source);
		return StopAttemptBinding.bind(bound.offer(), verifiedEpoch).map(binding -> {
			progress.endpoint = new Endpoint(group, bound, binding);
			return progress.endpoint;
		});
	}

	/** Record a verified registration report for this exact endpoint and authenticated source role. */
	boolean recordConsolidationRegistration(Endpoint endpoint, Owner reporter, long now) {
		var attempts = endpoint == null ? null : activeConsolidation(endpoint.group(), now);
		var progress = exactConsolidationEndpoint(attempts, endpoint);
		if (progress == null || !endpoint.source().offer().source().equals(reporter)) return false;
		progress.registered = true;
		return true;
	}

	/**
	 * Take the whole group's stop requests once, after every source has reported its exact registration.
	 * Eligibility includes a synchronous recheck of topology and live, not-already-paused source histories.
	 * Success allows dispatch only; it does not attest a source stop.
	 */
	Optional<List<Endpoint>> requestConsolidationStops(Group group, boolean eligible, long now) {
		var attempts = activeConsolidation(group, now);
		if (!eligible || attempts == null || attempts.stopsRequested
				|| attempts.progress.values().stream().anyMatch(progress -> !progress.registered)) return Optional.empty();
		attempts.stopsRequested = true;
		return Optional.of(attempts.progress.values().stream().map(progress -> progress.endpoint).toList());
	}

	/**
	 * Record only a verified native stop bound to this registered endpoint and authenticated source.
	 * After expiry or during abort, an observed stop can still establish the exact resume boundary;
	 * no late evidence can authorize installation or commitment.
	 */
	boolean recordConsolidationStopped(Endpoint endpoint, Owner reporter, FinalState stopped, long now) {
		var attempts = endpoint == null ? null : findConsolidation(endpoint.group());
		var progress = exactConsolidationEndpoint(attempts, endpoint);
		if (progress == null || !attempts.stopsRequested || progress.terminal != null || stopped == null
				|| !endpoint.source().offer().source().equals(reporter) || now < attempts.group.grantedAt()) return false;
		if (progress.stopped != null) return progress.stopped.state().equals(stopped);
		var verified = ConsolidationAttempts.checkedStop(endpoint.source(), stopped);
		if (verified.isEmpty()) return false;
		progress.stopped = verified.get();
		return true;
	}

	/** The local destination attests actual installation of this exact stopped state and its input bookkeeping. */
	boolean recordConsolidationInstalled(Endpoint endpoint, FinalState installed, long now) {
		var attempts = endpoint == null ? null : activeConsolidation(endpoint.group(), now);
		var progress = exactConsolidationEndpoint(attempts, endpoint);
		if (progress == null || progress.stopped == null || !progress.stopped.state().equals(installed)) return false;
		progress.installed = true;
		return true;
	}

	/**
	 * Preflight the entire ledger publication just before the native commit, in the same uninterrupted
	 * serialized owner-thread turn. A plan is not a native commit or permission to resume simulation.
	 */
	Optional<CommitPlan> prepareConsolidationCommit(Group group, long now) {
		var attempts = activeConsolidation(group, now);
		if (attempts == null || attempts.progress.values().stream()
				.anyMatch(progress -> progress.stopped == null || !progress.installed)) return Optional.empty();
		if (attempts.plan != null && attempts.plan.serverTick() == now) return Optional.of(attempts.plan);
		var installed = new HashMap<Owner, Stopped>();
		attempts.progress.forEach((owner, progress) -> installed.put(owner, progress.stopped));
		attempts.plan = new CommitPlan(group, now, Map.copyOf(installed));
		return Optional.of(attempts.plan);
	}

	/** Publish only after the trusted native path attests the whole, exact prepared commit in this turn. */
	boolean commitConsolidation(Group group, NativeCommit verified, long now) {
		var attempts = activeConsolidation(group, now);
		if (attempts == null || attempts.plan == null || verified == null || attempts.plan != verified.plan()
				|| attempts.plan.serverTick() != now) return false;
		attempts.plan.installed().values().forEach(stopped -> publish(group.hold(), group.destination(),
				stopped.state().boundary()));
		retireHold(group.hold());
		return true;
	}

	/** Expiry and a requested abort use the same per-endpoint cancellation path. No time alone releases an exposure. */
	Optional<List<Cancellation>> expireConsolidation(ConsolidationHold hold, long now) {
		if (!holdsEveryMember(hold) || hold.grantedAt < 0 || now < hold.grantedAt
				|| beforeConsolidationDeadline(hold, now)) return Optional.empty();
		return abortConsolidation(hold);
	}

	/**
	 * Take the cancellation work once. Retain the returned actions for retry; each exposed endpoint
	 * must apply the ordinary exact-attempt cancel (including a registration whose reply never arrived).
	 * Dispatch using the original endpoint binding, not by looking up a live ordinary ledger offer.
	 */
	Optional<List<Cancellation>> abortConsolidation(ConsolidationHold hold) {
		if (!holdsEveryMember(hold) || hold.grantedAt < 0) return Optional.empty();
		var attempts = hold.attempts;
		if (attempts == null) {
			retireHold(hold);
			return Optional.of(List.of());
		}
		if (attempts.aborting) return Optional.empty();
		attempts.aborting = true;
		attempts.plan = null;
		var cancellations = attempts.progress.values().stream()
				.filter(progress -> progress.endpoint != null)
				.map(progress -> new Cancellation(progress.endpoint, new Abort(progress.endpoint.source().offer(), true,
						Optional.ofNullable(progress.stopped).map(Stopped::state))))
				.toList();
		finishConsolidationAbort(attempts);
		return Optional.of(cancellations);
	}

	/** Only an endpoint-verified terminal observation counts, never a bare/unknown acknowledgement. */
	boolean recordConsolidationCanceled(Endpoint endpoint, Owner reporter, CancelEvidence evidence) {
		var attempts = endpoint == null ? null : findConsolidation(endpoint.group());
		var progress = exactConsolidationEndpoint(attempts, endpoint);
		if (progress == null || !attempts.aborting || progress.terminal != null || evidence == null
				|| !endpoint.source().offer().source().equals(reporter)) return false;
		boolean terminal = switch (evidence) {
			case CancelEvidence.Suppressed ignored -> progress.stopped == null;
			case CancelEvidence.Disarmed ignored -> attempts.stopsRequested && progress.stopped == null;
			case CancelEvidence.Resumed resumed -> progress.stopped != null
					&& progress.stopped.state().equals(resumed.from());
		};
		if (!terminal) return false;
		progress.terminal = Terminal.CANCELED;
		finishConsolidationAbort(attempts);
		return true;
	}

	/**
	 * Mirror completed, separately authorized native disconnect reclaim for exactly this remote attempt.
	 * The recovery path must prove the current authoritative frontier, old generation revocation and
	 * fencing of pending native work. This is not cancellation evidence or a partial whole-hold commit.
	 */
	boolean recordCompletedConsolidationReclaim(Reclaim verified) {
		if (verified == null || verified.endpoint() == null) return false;
		var endpoint = verified.endpoint();
		var attempts = findConsolidation(endpoint.group());
		var progress = exactConsolidationEndpoint(attempts, endpoint);
		if (progress == null || !attempts.aborting || progress.terminal != null
				|| !(endpoint.source().offer().source() instanceof SubServer)
				|| !ConsolidationAttempts.newerReclaim(endpoint.source(), verified.ownership(), verified.installed(),
						progress.installed ? progress.stopped : null)) {
			return false;
		}
		publish(endpoint.group().hold(), verified.ownership(), verified.installed());
		progress.terminal = Terminal.RECLAIMED;
		finishConsolidationAbort(attempts);
		return true;
	}

	private void finishConsolidationAbort(ConsolidationAttempts attempts) {
		if (attempts.progress.values().stream()
				.noneMatch(progress -> progress.endpoint != null && progress.terminal == null)) {
			retireHold(attempts.group.hold());
		}
	}

	private void publish(ConsolidationHold hold, Ownership ownership, Boundary boundary) {
		// A consolidation commit names the merged unit for every member it covers, not only the chunks it installed.
		for (var position : hold.unit.chunks()) {
			units.put(new Chunk(hold.unit.dimension(), position), hold.unit);
		}
		boundary.chunks().forEach((pos, frontier) -> committed.put(new Chunk(hold.unit.dimension(), pos),
				new Committed(ownership, frontier)));
		commits++;
	}

	private ConsolidationAttempts findConsolidation(Group group) {
		if (group == null || group.hold() == null) return null;
		var attempts = group.hold().attempts;
		// A canonical group is reachable from its hold only until retirement, on this exact ledger.
		return attempts != null && attempts.group == group && group.id().incarnation() == consolidationIncarnation
				? attempts : null;
	}

	private ConsolidationAttempts activeConsolidation(Group group, long now) {
		var attempts = findConsolidation(group);
		return attempts != null && !attempts.aborting && beforeConsolidationDeadline(group.hold(), now) ? attempts : null;
	}

	private boolean beforeConsolidationDeadline(ConsolidationHold hold, long now) {
		return hold.grantedAt >= 0 && now >= hold.grantedAt && now - hold.grantedAt < timeoutTicks;
	}

	private static Progress exactConsolidationEndpoint(ConsolidationAttempts attempts, Endpoint endpoint) {
		if (attempts == null || endpoint.source() == null || endpoint.source().offer() == null) return null;
		var progress = attempts.progress.get(endpoint.source().offer().source());
		return progress != null && progress.endpoint == endpoint ? progress : null;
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

	/**
	 * Record the authenticated source's final marker after it processes this attempt's stop.
	 *
	 * <p>A refusal here is the reason a handover's chain waits out its budget with the stop tick never named: the
	 * coordinator reports it as one sentence, {@code final marker refused}, which names neither the clause nor the
	 * numbers it compared (runs 53102149092 and #614's 53105408878: {@code stop sent}, {@code source stopped}, and then
	 * {@code final marker refused}, with the marker never relayed). Every clause that answers no names itself and what it
	 * compared, so a refused marker is read rather than guessed at. The decision is unchanged.
	 */
	public boolean sourceStopped(Offer offer, Owner reporter, FinalState stopped, long now) {
		var attempt = inPhase(offer, Phase.STOP_REQUESTED, now);
		if (attempt == null) return refuseSourceStop(offer, "phase", "tick=" + now);
		if (!offer.source().equals(reporter)) {
			return refuseSourceStop(offer, "reporter", "reporter=" + reporter + " source=" + offer.source());
		}
		if (stopped == null) return refuseSourceStop(offer, "state", "no final state");
		var members = offer.unit().chunks();
		var frontiers = stopped.boundary().chunks();
		var atStop = stopped.lastCompletedTicksAtStop();
		if (!members.equals(frontiers.keySet())) {
			return refuseSourceStop(offer, "members", "unit=" + members + " frontiers=" + frontiers.keySet());
		}
		if (!members.equals(atStop.keySet())) {
			return refuseSourceStop(offer, "stop-ticks", "unit=" + members + " atStop=" + atStop.keySet());
		}
		for (var entry : attempt.ready.chunks().entrySet()) {
			long stopBase = atStop.get(entry.getKey());
			var finalFrontier = frontiers.get(entry.getKey());
			var ready = entry.getValue();
			if (stopBase < ready.completedTick()) {
				return refuseSourceStop(offer, "stop-before-ready", entry.getKey() + " stop=" + stopBase
					+ " ready=" + ready.completedTick());
			}
			if (finalFrontier.completedTick() == Long.MAX_VALUE) {
				return refuseSourceStop(offer, "frontier-unset", entry.getKey() + " frontier=" + finalFrontier);
			}
			if (finalFrontier.completedTick() - 1 != stopBase) {
				return refuseSourceStop(offer, "frontier-tick", entry.getKey() + " frontier="
					+ finalFrontier.completedTick() + " stop=" + stopBase);
			}
			if (!finalFrontier.atOrAfter(ready)) {
				return refuseSourceStop(offer, "frontier-behind-ready", entry.getKey() + " frontier=" + finalFrontier
					+ " ready=" + ready);
			}
		}
		attempt.stopped = stopped;
		attempt.phase = Phase.STOPPED;
		return true;
	}

	/**
	 * One line per refused final marker, naming the clause and the numbers it compared. The coordinator's own sentence
	 * says only that the marker was refused, and the state that decided it belongs here, where the comparison happens.
	 */
	private boolean refuseSourceStop(Offer offer, String clause, String detail) {
		CoWorldLog.debug("[handover] source stop refused attempt={} clause={} detail={}", offer.id(), clause, detail);
		return false;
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
			var chunk = new Chunk(offer.unit().dimension(), entry.getKey());
			committed.put(chunk, new Committed(ownership, entry.getValue()));
			units.put(chunk, offer.unit());
		}
		commits++;
		attempts.remove(offer.id());
		release(offer);
		var commit = new Commit(offer, ownership, installed);
		onCommit.accept(commit);
		return Optional.of(commit);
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

	/** One member a reclaim did or did not take back, with the generation it carries now. */
	public record ReclaimedMember(Identifier dimension, ChunkPos position, long generation) {
		public ReclaimedMember {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(position, "position");
		}
	}

	/** What one unit-scoped reclaim took back from its owner, and what it left alone. */
	public record ReclaimedUnit(Owner owner, List<ReclaimedMember> reclaimed, List<ReclaimedMember> kept) {
		public ReclaimedUnit {
			Objects.requireNonNull(owner, "owner");
			reclaimed = List.copyOf(reclaimed);
			kept = List.copyOf(kept);
		}
	}

	/**
	 * What one reclaim took back from a vanished session, and what it left alone.
	 *
	 * <p>A {@code kept} member was not reclaimed: a live attempt still fences it, or its generation is already the
	 * newest this ledger can represent. The caller retires the fence and asks again; a kept member never changes
	 * owner here.
	 */
	public record Reclaimed(SubServer gone, List<ReclaimedMember> reclaimed, List<ReclaimedMember> kept) {
		public Reclaimed {
			Objects.requireNonNull(gone, "session");
			reclaimed = List.copyOf(reclaimed);
			kept = List.copyOf(kept);
		}
	}

	/**
	 * Returns every committed chunk of a vanished session to the real server, at a generation newer than the
	 * session's own and keeping each chunk's frontier, so the real server resumes from the state it already
	 * installed. This is the ownership half of failure recovery: it does not decide that a session is gone, and it
	 * fabricates no abort acknowledgement.
	 *
	 * <p>Fail closed: a session that owns nothing reclaims nothing, and a member a live attempt still fences, or
	 * one already at the newest generation this ledger can represent, is left with its owner and reported back.
	 */
	public Reclaimed reclaim(SubServer gone) {
		Objects.requireNonNull(gone, "session");
		var reclaimed = new ArrayList<ReclaimedMember>();
		var kept = new ArrayList<ReclaimedMember>();
		for (var entry : committed.entrySet()) {
			var chunk = entry.getKey();
			var current = entry.getValue();
			if (!gone.equals(current.ownership().owner())) continue;
			long generation = current.ownership().generation();
			if (reserved.containsKey(chunk) || generation == Long.MAX_VALUE) {
				kept.add(new ReclaimedMember(chunk.dimension(), chunk.position(), generation));
				continue;
			}
			long next = generation + 1;
			entry.setValue(new Committed(new Ownership(RealServer.INSTANCE, next), current.frontier()));
			// The chunk is the real server's again, so the unit it was committed under no longer covers it: keeping
			// the entry would name a unit for a chunk that came home, and a seam reading this map would hand that unit
			// over a second time. A kept member keeps its entry, because its session still owns it.
			units.remove(chunk);
			reclaimed.add(new ReclaimedMember(chunk.dimension(), chunk.position(), next));
		}
		// A reclaim moves committed ownership, so the counter a caller gates on has to move with it: the disconnect
		// path is the one that hands a session's whole level back without any other commit behind it.
		if (!reclaimed.isEmpty()) commits++;
		return new Reclaimed(gone, reclaimed, kept);
	}

	/**
	 * Returns one unit to the real server, at a generation newer than the one it was committed at and keeping each
	 * member's frontier. This is a shadow recovery's ownership half: the compared state is installed by the caller,
	 * and the owner's later results are refused because the generation moved, so nothing it publishes afterwards can
	 * reach the restored copy.
	 *
	 * <p>Fail closed like {@link #reclaim(SubServer)}: a member a live attempt fences is left with its owner and
	 * reported back, a member already at the newest generation this ledger can represent is left the same way, and a
	 * unit the real server already owns moves nothing.
	 */
	public ReclaimedUnit reclaimUnit(Owner owner, TransferUnit unit) {
		Objects.requireNonNull(owner, "owner");
		Objects.requireNonNull(unit, "unit");
		var reclaimed = new ArrayList<ReclaimedMember>();
		var kept = new ArrayList<ReclaimedMember>();
		for (var position : unit.chunks()) {
			var chunk = new Chunk(unit.dimension(), position);
			var current = committed.get(chunk);
			if (current == null) continue;
			if (!owner.equals(current.ownership().owner())) continue;
			long generation = current.ownership().generation();
			if (reserved.containsKey(chunk) || generation == Long.MAX_VALUE) {
				kept.add(new ReclaimedMember(chunk.dimension(), chunk.position(), generation));
				continue;
			}
			long next = generation + 1;
			committed.put(chunk, new Committed(new Ownership(RealServer.INSTANCE, next), current.frontier()));
			units.remove(chunk);
			reclaimed.add(new ReclaimedMember(chunk.dimension(), chunk.position(), next));
		}
		if (!reclaimed.isEmpty()) commits++;
		return new ReclaimedUnit(owner, reclaimed, kept);
	}

	/**
	 * Retire every attempt a vanished session sourced, and release the fences those attempts hold.
	 *
	 * <p>A source that is gone can neither resume a stopped member nor confirm an abort, so a fence it holds would
	 * pin that member for good: {@link #reclaim(SubServer)} keeps a fenced member, and the confirmation that would
	 * retire the fence has no one left to send it. Retiring the attempt here is the disconnect path's half of
	 * recovery; the chunks themselves come back through {@link #reclaim(SubServer)}, at a generation newer than the
	 * session's own and on the frontier the real server already installed. An attempt that names the session as its
	 * destination is left alone: its source is alive and still has to be told to resume, which the offer timeout
	 * does.
	 *
	 * @return the offers this retired, for the caller's log
	 */
	public List<Offer> abandonSource(SubServer gone) {
		Objects.requireNonNull(gone, "session");
		if (attempts.isEmpty() && canceling.isEmpty()) return List.of();
		var retired = new ArrayList<Offer>();
		var attemptIterator = attempts.values().iterator();
		while (attemptIterator.hasNext()) {
			var attempt = attemptIterator.next();
			if (!gone.equals(attempt.offer.source())) continue;
			attemptIterator.remove();
			canceling.remove(attempt.offer.id());
			release(attempt.offer);
			retired.add(attempt.offer);
		}
		var cancelingIterator = canceling.values().iterator();
		while (cancelingIterator.hasNext()) {
			var offer = cancelingIterator.next();
			if (!gone.equals(offer.source())) continue;
			cancelingIterator.remove();
			release(offer);
			retired.add(offer);
		}
		return List.copyOf(retired);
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

	/**
	 * One listener told about every committed transfer, on the same serialized thread and before the commit returns.
	 * It exists so the completed-cycle bookkeeping learns the boundary a new owner starts from in the same step that
	 * grants the ownership, instead of inferring it later from a state that has moved on.
	 */
	public void onCommit(java.util.function.Consumer<Commit> listener) {
		onCommit = java.util.Objects.requireNonNull(listener, "listener");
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
