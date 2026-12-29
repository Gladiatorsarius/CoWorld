package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import gladiatorsarius.coworld.common.protocol.GroupPackets;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
 * <p>The hold this records is bookkeeping in this change: nothing in the production tick path consults
 * {@link #mayTick} yet, because the entity tick gate that would is not part of this PR. Until it lands, a member of a
 * group on its way keeps ticking where it is, and the doc's "no duplicate authoritative tick" is not yet enforced.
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
	/** How long a group waits after a refused or incomplete send, so one boundary cannot retry it every tick. */
	static final long RETRY_TICKS = 20;

	private final EntityGroupInstalls installs;
	private final EntityGroupTransfers transfers;
	private final Delivery delivery;
	/**
	 * The owner each member was last settled with, per dimension. Kept per member rather than per lead: a member that
	 * joins another group keeps its own owner, which is what makes that member's crossing visible.
	 */
	private final Map<Identifier, Map<UUID, Owner>> authority = new HashMap<>();
	/** The boundary before which a group is not sent again, after a refused send or a hold that timed out. */
	private final Map<Identifier, Map<UUID, Long>> retries = new HashMap<>();
	/** The attempt id of the payloads this server has sent, which the destination echoes back. */
	private long attempts;

	public EntityTransferCoordinator(EntityGroupInstalls installs, Delivery delivery) {
		this.installs = Objects.requireNonNull(installs, "installs");
		this.transfers = new EntityGroupTransfers(installs);
		this.delivery = Objects.requireNonNull(delivery, "delivery");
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
		var retry = retries.computeIfAbsent(dimension, unused -> new HashMap<>());
		var byChunk = new HashMap<ChunkPos, Ownership>();
		var destinations = new HashMap<UUID, Ownership>();
		for (Group group : topology.groups().values()) {
			Ownership destination = committed.ownership(group.chunk());
			byChunk.put(group.chunk(), destination);
			destinations.put(group.lead(), destination);
			// A member nobody has seen yet is where its group is: spawning or joining is not a crossing.
			for (UUID member : group.members()) owners.putIfAbsent(member, destination.owner());
		}
		// A hold ends when the group it carries is no longer the group the level has: a group whose entities are gone
		// is not waiting for an install any more, and a group whose membership changed cannot be installed as the
		// payload that is already on its way, so its new member would be left with the owner it came from. Both go
		// back to the planning step instead of being carried as an install that no longer describes the level.
		for (var held : transfers.pending()) {
			if (!held.group().dimension().equals(dimension)) continue;
			var current = topology.groups().get(held.group().lead());
			if (current != null && current.members().equals(held.members())) continue;
			transfers.release(held.group(), held.generation(), held.tick());
			if (current == null) continue;
			retry.put(held.group().lead(), completedTick + RETRY_TICKS);
			CoWorldLog.debug("[entity] group released dimension={} lead={} reason=members changed", dimension,
				held.group().lead());
		}
		// A hold the destination never answered ends here: the group goes back to the owner it still has, and the
		// next attempt waits a short backoff instead of repeating every tick.
		for (var held : transfers.pending()) {
			if (!held.group().dimension().equals(dimension)) continue;
			if (completedTick - held.tick() < TRANSFER_TIMEOUT_TICKS) continue;
			transfers.release(held.group(), held.generation(), held.tick());
			retry.put(held.group().lead(), completedTick + RETRY_TICKS);
			CoWorldLog.debug("[entity] group released dimension={} lead={} reason=no install", dimension,
				held.group().lead());
		}
		var old = new ArrayList<EntityOwnershipTracker.CompletedGroup>(topology.groups().size());
		for (Group group : topology.groups().values()) {
			old.add(new EntityOwnershipTracker.CompletedGroup(group.lead(), group.members(), owners));
		}
		EntityOwnershipTracker.Plan plan = EntityOwnershipTracker.plan(dimension, completedTick, byChunk, old, topology);
		int begun = 0;
		for (var entry : plan.transfers().entrySet()) {
			var candidate = entry.getValue();
			// One payload per crossing: a group already on its way is not sent again, and a group that was refused
			// waits out its backoff before the next attempt.
			if (transfers.pending(new EntityGroupInstalls.GroupKey(dimension, entry.getKey())).isPresent()) continue;
			Long blocked = retry.get(entry.getKey());
			if (blocked != null && completedTick < blocked) continue;
			var produced = EntityGroupStateProducer.produce(candidate.group(), topology.riding(), topology.leashes(),
				states);
			if (produced.isEmpty()) {
				// The source no longer holds a member, so the group cannot travel whole: plan it again next tick.
				retry.put(entry.getKey(), completedTick + RETRY_TICKS);
				CoWorldLog.debug("[entity] group not sent dimension={} lead={} reason=incomplete", dimension,
					entry.getKey());
				continue;
			}
			long attempt = ++attempts;
			var payload = new GroupPackets.EntityGroupState(attempt, dimension, entry.getKey(),
				candidate.group().chunk(), candidate.destination().generation(), completedTick,
				produced.get().members());
			// The child frames this group into one link frame, so a group that cannot fit one can never be installed:
			// refuse it here, before anything is held, rather than let the destination time out on it.
			if (payload.encodedSize() > GroupPackets.GROUP_PAYLOAD_LIMIT) {
				retry.put(entry.getKey(), completedTick + RETRY_TICKS);
				CoWorldLog.debug("[entity] group not sent dimension={} lead={} reason=too large", dimension,
					entry.getKey());
				continue;
			}
			// The hold is taken before the send, so a member another group is already holding is refused here rather
			// than after the payload went out; a send that then fails releases the same attempt again.
			try {
				transfers.begin(dimension, completedTick, attempt, candidate);
			} catch (RuntimeException refused) {
				retry.put(entry.getKey(), completedTick + RETRY_TICKS);
				CoWorldLog.debug("[entity] group not sent dimension={} lead={} reason=member held", dimension,
					entry.getKey());
				continue;
			}
			if (!delivery.send(candidate.destination().owner(), payload)) {
				transfers.release(new EntityGroupInstalls.GroupKey(dimension, entry.getKey()),
					candidate.destination().generation(), completedTick);
				retry.put(entry.getKey(), completedTick + RETRY_TICKS);
				CoWorldLog.debug("[entity] group not sent dimension={} lead={} reason=no connection", dimension,
					entry.getKey());
				continue;
			}
			retry.remove(entry.getKey());
			begun++;
			CoWorldLog.debug("[entity] group sent dimension={} lead={} members={} tick={} attempt={}",
				dimension, entry.getKey(), candidate.group().members().size(), completedTick, attempt);
		}
		// Everything that is not on its way belongs to the owner of its lead chunk; a group on its way keeps the
		// authority it is leaving until the destination reports the install.
		var live = new HashSet<UUID>();
		for (Group group : topology.groups().values()) {
			live.addAll(group.members());
			if (plan.transfers().containsKey(group.lead())) continue;
			Owner destination = destinations.get(group.lead()).owner();
			for (UUID member : group.members()) owners.put(member, destination);
		}
		owners.keySet().retainAll(live);
		retry.keySet().retainAll(topology.groups().keySet());
		return begun;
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
		var owners = authority.computeIfAbsent(dimension, unused -> new HashMap<>());
		for (UUID member : held.members()) owners.put(member, destination);
		var retry = retries.get(dimension);
		if (retry != null) retry.remove(lead);
		return true;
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
		retries.computeIfAbsent(dimension, unused -> new HashMap<>()).put(lead, now + RETRY_TICKS);
		return true;
	}

	/**
	 * Whether this entity may tick: false while a group holding it is on its way to another owner.
	 *
	 * <p>Bookkeeping for now: the tick gate that would consult this on the entity path is not part of this change, so
	 * nothing in production calls it yet.
	 */
	public boolean mayTick(UUID member) {
		return transfers.mayTick(member);
	}

	/** Forget everything, for a shutdown that ends the server rather than a transfer that ended. */
	public void clear() {
		authority.clear();
		retries.clear();
		installs.clear();
	}
}
