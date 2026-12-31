package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The real server's side of [entity handover](../../../../../docs/entity-handover.md) at one completed tick.
 *
 * <p>Each completed tick it reads one dimension's non-player entities, resolves their riding/leash groups, and asks
 * {@link EntityOwnershipTracker#plan} which groups now belong to a different owner. For each of those it reads the
 * group's complete state once, hands that payload to the destination that must install it, and records the transfer
 * so the members are held until the destination reports the group installed.
 *
 * <p>A group's authority is the owner of its lead's chunk, as the doc defines it, so a trailing member in another
 * owner's chunk never moves the group. Authority is remembered per member, not per lead: a member that joins another
 * group keeps the owner it was last settled with, so its crossing is seen and the group it joined is reconciled
 * instead of leaving it behind. A member nobody has seen yet adopts its group's owner: a server that starts, an
 * entity that spawns, or a fresh join is where its group says it is, not a transfer. A lead that is on its way keeps
 * its old authority until {@link #installed} reports the install, which is what makes an interrupted transfer
 * retryable instead of silently half-done.
 *
 * <p>The hold this records is enforced on the entity path: the server's tick asks {@link EntityTickHold}, which asks
 * {@link #mayTick}, so a member of a group on its way does not tick where it stands. The timeout is decided by
 * {@link #expire} on the server's own tick rather than in the per-level reconcile, so a level that is gone or a
 * reconcile that throws cannot keep a member frozen past the transfer window.
 *
 * <p>Server thread only, at a completed-tick boundary. The roster read is proportional to the entities in the level,
 * which is why the caller runs this only for a level some session owns chunks in.
 */
public final class EntityTransferCoordinator {
	/** One dimension's entities as they stand at the completed boundary. */
	public interface Roster {
		Map<UUID, Position> nonPlayers();

		Set<UUID> players();

		List<Riding> riding();

		List<Leash> leashes();
	}

	/** The committed ownership of one chunk, which is the ledger's answer and not a claim in flight. */
	public interface Committed {
		Ownership ownership(ChunkPos position);
	}

	/**
	 * Told which members one install released, so the source can drop the copies it was holding: the destination is the
	 * authority from that answer on, and a source that keeps its own copy keeps two.
	 */
	@FunctionalInterface
	public interface Release {
		/**
		 * The destination installed this group, so these members are no longer the source's to keep.
		 *
		 * @return the members that actually left the source, which is what the authority may move for: a member the
		 *     level did not hold, or one kept because its group carries a player passenger, is still the source's
		 */
		Set<UUID> released(Identifier dimension, Set<UUID> members);
	}

	/** Where one group's payload goes: the destination owner's connection. */
	public interface Delivery {
		/** Hand one group to the owner that must install it. False when that owner has no live connection. */
		boolean send(Owner destination, GroupPackets.EntityGroupState payload);
	}

	/**
	 * How long a group may stay held without the destination reporting the install. A payload that never lands must
	 * not freeze its members forever, so the hold ends and the group is planned again after a short backoff.
	 */
	static final long TRANSFER_TIMEOUT_TICKS = 200;
	/**
	 * How long a member's settled owner is kept after the level stopped showing that member. A group can be missing
	 * from one boundary's roster without having left the level - a chunk that was unloaded, a read that came back
	 * short - and the owner it was last settled with is what makes its return a crossing instead of an adoption.
	 * A member absent for longer than this has left, and its old owner says nothing about where it is now.
	 */
	static final long AUTHORITY_WINDOW_TICKS = 2 * TRANSFER_TIMEOUT_TICKS;
	/** How long a group waits after a refused or incomplete send, so one boundary cannot retry it every tick. */
	static final long RETRY_TICKS = 20;
	/**
	 * How many times one group may be refused before the server stops trying. A group that cannot travel at all - too
	 * large for one frame, unreadable, held by another group - would otherwise cost a full state capture once a second
	 * for as long as it stands, so the attempts are counted and the group is left where it is after the last one.
	 */
	static final int MAX_SEND_ATTEMPTS = 5;
	/** How many attempts a group the source cannot read whole gets, which is longer because that can be momentary. */
	static final int MAX_UNREADABLE_ATTEMPTS = 15;
	/** The longest a temporary refusal waits between attempts, so a group that can travel is still tried. */
	static final long MAX_BACKOFF_TICKS = 320;

	/**
	 * How many attempts each kind of refusal is worth. A refusal that will not change by waiting - the group cannot fit
	 * one frame, the destination keeps answering that it did not install - ends after a few. A group the source cannot
	 * read whole gets a longer budget, because a member's chunk may simply be unloaded for a moment.
	 */
	static int attemptsFor(String reason) {
		return switch (reason) {
			case "too large", "refused", "no install" -> MAX_SEND_ATTEMPTS;
			case "incomplete" -> MAX_UNREADABLE_ATTEMPTS;
			default -> Integer.MAX_VALUE;
		};
	}

	/**
	 * How long a group waits before its next attempt: the fixed window when the refusal will not change, and a wait that
	 * doubles up to a ceiling when it may - a connection that comes back, a member another group is still holding.
	 */
	static long waitFor(String reason, int count) {
		if (attemptsFor(reason) != Integer.MAX_VALUE) return RETRY_TICKS;
		return Math.min(RETRY_TICKS << Math.min(count - 1, 5), MAX_BACKOFF_TICKS);
	}

	/** One group's refused attempts at this destination: when it may try again, how many, why, and for which group. */
	private record Refused(long notBefore, int count, String reason, Owner destination, Set<UUID> members,
			long lastSeen) {

		/** The same refusal, seen again at this boundary: a group the level misses for a moment keeps its budget. */
		Refused seen(long boundary) {
			return new Refused(notBefore, count, reason, destination, members, boundary);
		}
		/**
		 * Whether this record refuses exactly this group at this destination. A record with no destination is a plain
		 * backoff - a group whose membership changed - and describes no group, so it always waits out.
		 */
		boolean describes(Owner destination, Set<UUID> members) {
			return this.destination != null && this.destination.equals(destination) && this.members.equals(members);
		}
	}

	private final EntityGroupInstalls installs;
	private final EntityGroupTransfers transfers;
	private final Delivery delivery;
	/** What to do with the members an install released, which is to drop the source's copies of them. */
	private final Release release;
	/**
	 * The owner each member was last settled with, per dimension. Kept per member rather than per lead: a member that
	 * joins another group keeps its own owner, which is what makes that member's crossing visible.
	 */
	private final Map<Identifier, Map<UUID, Owner>> authority = new HashMap<>();
	/** When each member was last in its level's roster, per dimension, so a member that left is forgotten. */
	private final Map<Identifier, Map<UUID, Long>> lastSeen = new HashMap<>();
	/** How many times a group has been refused, and when it may try again, per dimension and lead. */
	private final Map<Identifier, Map<UUID, Refused>> refused = new HashMap<>();
	/** The attempt id of the payloads this server has sent, which the destination echoes back. */
	private long attempts;

	/**
	 * A coordinator whose caller has no level to drop members from, such as a test that only reads the bookkeeping:
	 * every member is reported as gone, so the answer settles them all.
	 */
	public EntityTransferCoordinator(EntityGroupInstalls installs, Delivery delivery) {
		this(installs, delivery, (dimension, members) -> members);
	}

	public EntityTransferCoordinator(EntityGroupInstalls installs, Delivery delivery, Release release) {
		this.installs = Objects.requireNonNull(installs, "installs");
		this.transfers = new EntityGroupTransfers(installs);
		this.delivery = Objects.requireNonNull(delivery, "delivery");
		this.release = Objects.requireNonNull(release, "release");
	}

	/**
	 * Reconcile one dimension at one completed tick.
	 *
	 * @return how many groups were handed to a destination at this boundary
	 */
	public int tick(Identifier dimension, long completedTick, Roster roster, Committed committed,
			EntityGroupStateProducer.States states) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(roster, "roster");
		Objects.requireNonNull(committed, "committed");
		Objects.requireNonNull(states, "states");
		Topology topology = EntityGroupMath.resolve(roster.nonPlayers(), roster.players(), roster.riding(),
			roster.leashes());
		var owners = authority.computeIfAbsent(dimension, unused -> new HashMap<>());
		var seen = lastSeen.computeIfAbsent(dimension, unused -> new HashMap<>());
		var refusals = refused.computeIfAbsent(dimension, unused -> new HashMap<>());
		var byChunk = new HashMap<ChunkPos, Ownership>();
		var destinations = new HashMap<UUID, Ownership>();
		for (Group group : topology.groups().values()) {
			Ownership destination = committed.ownership(group.chunk());
			byChunk.put(group.chunk(), destination);
			destinations.put(group.lead(), destination);
			var seenRefusal = refusals.get(group.lead());
			if (seenRefusal != null) refusals.put(group.lead(), seenRefusal.seen(completedTick));
			// A member nobody has seen yet is where its group is: spawning or joining is not a crossing.
			for (UUID member : group.members()) {
				owners.putIfAbsent(member, destination.owner());
				seen.put(member, completedTick);
			}
		}
		// A hold ends when the group it carries is no longer the group the level has, or when the destination never
		// answered it. One walk over the holds decides both: a group whose entities are gone is not waiting for an
		// install any more, a group whose membership changed cannot be installed as the payload that is on its way, and
		// a group past the transfer window is not going to be answered at all.
		for (var held : transfers.pending()) {
			if (!held.group().dimension().equals(dimension)) continue;
			UUID lead = held.group().lead();
			var current = topology.groups().get(lead);
			boolean gone = current == null;
			boolean regrouped = !gone && !current.members().equals(held.members());
			Ownership settled = destinations.get(lead);
			boolean moved = !gone && settled != null && settled.generation() != held.generation();
			if (!gone && !regrouped && !moved) continue;
			transfers.release(held.group(), held.generation(), held.tick());
			if (gone) continue;
			if (moved) {
				// The lead chunk's committed ownership moved while the payload was in flight, so the destination it was
				// sent to no longer owns it: the answer can only be a generation refusal. The group is planned again
				// from the topology at this same boundary instead of costing a capture and the transfer window.
				CoWorldLog.debug("[entity] group released dimension={} lead={} reason=destination moved", dimension,
					lead);
				continue;
			}
			if (regrouped) {
				// A changed group is not a failed attempt: it waits one window and is planned again from the topology.
				refusals.put(lead,
					new Refused(completedTick + RETRY_TICKS, 0, "members changed", null, Set.of(), completedTick));
				CoWorldLog.debug("[entity] group released dimension={} lead={} reason=members changed", dimension,
					lead);
				continue;
			}
		}
		var old = new ArrayList<EntityOwnershipTracker.CompletedGroup>(topology.groups().size());
		for (Group group : topology.groups().values()) {
			old.add(new EntityOwnershipTracker.CompletedGroup(group.lead(), group.members(), owners));
		}
		EntityOwnershipTracker.Plan plan = EntityOwnershipTracker.plan(dimension, completedTick, byChunk, old, topology);
		int begun = 0;
		for (var entry : plan.transfers().entrySet()) {
			UUID lead = entry.getKey();
			var candidate = entry.getValue();
			// One payload per crossing: a group already on its way is not sent again.
			if (transfers.pending(new EntityGroupInstalls.GroupKey(dimension, lead)).isPresent()) continue;
			var refusal = refusals.get(lead);
			if (refusal != null && refusal.destination() != null
					&& !refusal.describes(candidate.destination().owner(), candidate.group().members())) {
				// The group or where it goes changed, so what was refused before says nothing about this crossing.
				refusals.remove(lead);
				refusal = null;
			}
			if (refusal != null && (refusal.count() >= attemptsFor(refusal.reason())
					|| completedTick < refusal.notBefore())) continue;
			// The real server is the destination: the group is already in its own level, so there is nothing to install
			// and nobody to hold. Its authority moves here, and no payload is built for it.
			if (!(candidate.destination().owner() instanceof OwnershipLedger.SubServer)) {
				for (UUID member : candidate.group().members()) owners.put(member, candidate.destination().owner());
				refusals.remove(lead);
				CoWorldLog.debug("[entity] group kept dimension={} lead={} reason=real server", dimension, lead);
				continue;
			}
			// A group carrying a player passenger cannot travel yet: the install writes a member's own state and the
			// links between members, so the player would be left behind with nothing to ride. Sending it would also
			// mean the source could not drop its copy afterwards, which is two owners of one entity. So it is not sent
			// at all until the passenger work lands, and the group stays where it is.
			if (carriesPlayerPassenger(candidate.group(), topology.riding(), roster.players())) {
				CoWorldLog.debug("[entity] group not sent dimension={} lead={} reason=player passenger", dimension,
					lead);
				continue;
			}
			// A group larger than the protocol describes can never travel, and building its payload would throw out of
			// this boundary and end the reconcile for the whole level: refuse it here, before a capture is taken.
			if (candidate.group().members().size() > GroupPackets.MAX_MEMBERS) {
				refused(dimension, completedTick, lead, candidate, "too large");
				continue;
			}
			Optional<EntityGroupStateProducer.Produced> produced;
			try {
				produced = EntityGroupStateProducer.produce(candidate.group(), topology.riding(), topology.leashes(),
					states);
			} catch (EntityGroupStateProducer.MemberTooLarge tooLarge) {
				refused(dimension, completedTick, lead, candidate, "too large");
				continue;
			} catch (RuntimeException unreadable) {
				// One group the level cannot read must not stop the others in this dimension from being reconciled.
				refused(dimension, completedTick, lead, candidate, "incomplete");
				continue;
			}
			if (produced.isEmpty()) {
				// The source no longer holds a member, so the group cannot travel whole: plan it again next boundary.
				refused(dimension, completedTick, lead, candidate, "incomplete");
				continue;
			}
			long attempt = ++attempts;
			GroupPackets.EntityGroupState payload;
			try {
				payload = new GroupPackets.EntityGroupState(attempt, dimension, lead,
					candidate.group().chunk(), candidate.destination().generation(), completedTick,
					produced.get().members());
			} catch (RuntimeException undescribable) {
				// The count check above should have caught this; anything else the protocol refuses here is just as
				// permanent, so it is refused the same way rather than ending this level's reconcile.
				refused(dimension, completedTick, lead, candidate, "too large");
				continue;
			}
			// This boundary now names these identities. A unit captured at the same boundary cannot know about a
			// payload built after it, so recording them here is what lets that unit say so.
			GroupedBoundary.record(dimension, completedTick,
				payload.members().stream().map(GroupPackets.Member::uuid).toList());
			// The child frames this group into one link frame, so a group that cannot fit one can never be installed:
			// refuse it here, before anything is held, rather than let the destination time out on it.
			if (payload.encodedSize() > GroupPackets.GROUP_PAYLOAD_LIMIT) {
				refused(dimension, completedTick, lead, candidate, "too large");
				continue;
			}
			// The hold is taken before the send, so a member another group is already holding is refused here rather
			// than after the payload went out; a send that then fails releases the same attempt again.
			try {
				transfers.begin(dimension, completedTick, attempt, candidate);
			} catch (RuntimeException held) {
				refused(dimension, completedTick, lead, candidate, "member held");
				continue;
			}
			boolean delivered;
			try {
				delivered = delivery.send(candidate.destination().owner(), payload);
			} catch (RuntimeException closing) {
				// A connection closing under the send is a refused send, not a reason to abandon this dimension's tick.
				delivered = false;
			}
			if (!delivered) {
				transfers.release(new EntityGroupInstalls.GroupKey(dimension, lead),
					candidate.destination().generation(), completedTick);
				refused(dimension, completedTick, lead, candidate, "no connection");
				continue;
			}
			// The record is not cleared here: a group sent again after a refusal keeps its count, and only an install
			// (or a group that changed) resets it, which is what makes the cap reach a destination that keeps refusing.
			begun++;
			CoWorldLog.debug("[entity] group sent dimension={} lead={} members={} tick={} attempt={}",
				dimension, lead, candidate.group().members().size(), completedTick, attempt);
		}
		// Everything that is not on its way belongs to the owner of its lead chunk; a group on its way keeps the
		// authority it is leaving until the destination reports the install.
		for (Group group : topology.groups().values()) {
			if (plan.transfers().containsKey(group.lead())) continue;
			Owner destination = destinations.get(group.lead()).owner();
			for (UUID member : group.members()) owners.put(member, destination);
		}
		// A member is forgotten by the window, not by presence: a group that misses one boundary's roster keeps the
		// authority its return is judged against, and a member gone for longer than the window stops being kept.
		for (var member = owners.keySet().iterator(); member.hasNext();) {
			UUID id = member.next();
			long seenAt = seen.getOrDefault(id, completedTick);
			if (completedTick - seenAt <= AUTHORITY_WINDOW_TICKS) continue;
			member.remove();
			seen.remove(id);
		}
		seen.keySet().retainAll(owners.keySet());
		// A refusal is forgotten by the same window as authority: a group the level misses for one boundary must not
		// come back with a fresh budget and five more captures.
		for (var lead = refusals.keySet().iterator(); lead.hasNext();) {
			UUID id = lead.next();
			if (completedTick - refusals.get(id).lastSeen() <= AUTHORITY_WINDOW_TICKS) continue;
			lead.remove();
		}
		return begun;
	}


	/**
	 * Record that one group's send was refused at this boundary, and log it: at debug while the group may still
	 * travel, and once at normal when this was its last attempt.
	 */
	private void refused(Identifier dimension, long completedTick, UUID lead,
			EntityOwnershipTracker.TransferCandidate candidate, String reason) {
		var next = countFailure(dimension, completedTick, lead, candidate.destination().owner(),
			candidate.group().members(), reason);
		if (next.count() < attemptsFor(reason)) {
			CoWorldLog.debug("[entity] group not sent dimension={} lead={} reason={}", dimension, lead, reason);
		}
	}


	/**
	 * Count one failed attempt for a group a destination refused or never answered, and log it: at debug while the
	 * group may still travel, and once at normal when this was its last attempt. The count belongs to the group and
	 * the destination it failed at, so a group that changed starts again from zero.
	 */
	private Refused countFailure(Identifier dimension, long boundary, UUID lead, Owner destination, Set<UUID> members,
			String reason) {
		var failures = refused.computeIfAbsent(dimension, unused -> new HashMap<>());
		var previous = failures.get(lead);
		int count = previous == null || !previous.describes(destination, members) ? 1 : previous.count() + 1;
		var next = new Refused(boundary + waitFor(reason, count), count, reason, destination, members, boundary);
		failures.put(lead, next);
		if (count >= attemptsFor(reason)) {
			CoWorldLog.info("[entity] group abandoned dimension={} lead={} reason={}", dimension, lead, reason);
		}
		return next;
	}

	/**
	 * End every hold that has waited too long, without a level: a hold outlives the reconcile whenever a level is gone
	 * or its reconcile threw, and a hold nobody answers freezes its members for as long as the server runs. So the
	 * timeout is decided here, once a tick, on the holds alone.
	 *
	 * <p>A hold nobody answered counts as a failed attempt, so a destination that never installs is abandoned like one
	 * that refuses, instead of costing a capture every timeout for as long as the group stands.
	 */
	public void expire(long tick) {
		for (var held : transfers.pending()) {
			if (tick - held.tick() < TRANSFER_TIMEOUT_TICKS) continue;
			transfers.release(held.group(), held.generation(), held.tick());
			countFailure(held.group().dimension(), tick, held.group().lead(), held.destination(), held.members(),
				"no install");
			CoWorldLog.debug("[entity] group released dimension={} lead={} reason=no install",
				held.group().dimension(), held.group().lead());
		}
	}

	/**
	 * Record that the destination installed one group at the attempt that was sent, which moves its authority and
	 * releases its members.
	 *
	 * @return false when this answer does not name the attempt that is holding the group - another attempt id, another
	 *     boundary, or another destination - so a superseded or misdirected install changes nothing
	 */
	public boolean installed(long attemptId, Identifier dimension, UUID lead, long generation, long tick,
			Owner destination) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(lead, "lead");
		Objects.requireNonNull(destination, "destination");
		var key = new EntityGroupInstalls.GroupKey(dimension, lead);
		var held = transfers.pending(key).orElse(null);
		if (held == null || !held.answers(attemptId, generation, tick, destination)) return false;
		transfers.release(key, generation, tick);
		// The destination holds the group now, so the source's copies of its members are not authoritative and go.
		var removed = release.released(dimension, held.members());
		var owners = authority.computeIfAbsent(dimension, unused -> new HashMap<>());
		var seen = lastSeen.computeIfAbsent(dimension, unused -> new HashMap<>());
		for (UUID member : held.members()) {
			// Only a member that actually left moves: one still in the level is still the source's, and settling it on
			// the destination would make the next boundary plan it again as a crossing it has already made.
			if (!removed.contains(member)) continue;
			owners.put(member, destination);
			seen.put(member, tick);
		}
		if (!removed.containsAll(held.members())) {
			// A member was not in the level when the answer arrived, so it stays the source's and keeps its authority:
			// the next boundary reads the group again and plans whatever of it is still there. Nothing is backed off
			// here - a member that comes back with its chunk is a group that crosses again, which is correct.
			CoWorldLog.debug("[entity] group partly kept dimension={} lead={} removed={} members={}", dimension, lead,
				removed.size(), held.members().size());
		}
		var failures = refused.get(dimension);
		if (failures != null) failures.remove(lead);
		return true;
	}

	/** Whether any member of this group carries a player as a passenger. */
	private static boolean carriesPlayerPassenger(Group group, List<Riding> riding, Set<UUID> players) {
		for (var link : riding) {
			if (!group.members().contains(link.vehicle())) continue;
			for (UUID passenger : link.passengers()) {
				if (players.contains(passenger)) return true;
			}
		}
		return false;
	}

	/**
	 * Record that the destination refused or failed one group at the attempt that was sent: the members are released,
	 * the group keeps the authority it still has, and the next attempt waits the backoff.
	 *
	 * @return false when this answer does not name the attempt that is holding the group, on the same rule as
	 *     {@link #installed}
	 */
	public boolean failed(long attemptId, Identifier dimension, UUID lead, long generation, long tick, long now,
			Owner destination) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(lead, "lead");
		Objects.requireNonNull(destination, "destination");
		var key = new EntityGroupInstalls.GroupKey(dimension, lead);
		var held = transfers.pending(key).orElse(null);
		if (held == null || !held.answers(attemptId, generation, tick, destination)) return false;
		transfers.release(key, generation, tick);
		countFailure(dimension, now, lead, held.destination(), held.members(), "refused");
		return true;
	}

	/**
	 * Whether this entity may tick: false while a group holding it is on its way to another owner.
	 *
	 * <p>The entity tick consults this through {@link EntityTickHold}: a member of a group in flight does not tick
	 * where it stands.
	 */
	public boolean mayTick(UUID member) {
		return installs.mayTick(member);
	}

	/**
	 * End every hold in a level the reconcile did not run for at this boundary: a level that stopped being offloaded has
	 * nothing left to install the group into, and a hold left there would outlive the ownership it was made under.
	 */
	public void releaseDimensionsNotIn(Set<Identifier> offloaded) {
		for (var held : transfers.pending()) {
			if (offloaded.contains(held.group().dimension())) continue;
			transfers.release(held.group(), held.generation(), held.tick());
			CoWorldLog.debug("[entity] group released dimension={} lead={} reason=no longer offloaded",
				held.group().dimension(), held.group().lead());
		}
		// A level that stopped being offloaded keeps nothing here: its authority, its sightings and its refusal
		// budgets are about a reconcile that no longer runs for it, and they would otherwise live as long as the server.
		for (var dimension = authority.keySet().iterator(); dimension.hasNext();) {
			var id = dimension.next();
			if (offloaded.contains(id)) continue;
			dimension.remove();
			lastSeen.remove(id);
			refused.remove(id);
		}
	}

	/** Forget everything, for a shutdown that ends the server rather than a transfer that ended. */
	public void clear() {
		authority.clear();
		lastSeen.clear();
		refused.clear();
		transfers.clear();
		installs.clear();
	}
}
