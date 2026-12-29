package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.server.entity.EntityGroupInstalls.GroupKey;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The entity groups the real server is moving from one owner to another, and where each one is going.
 *
 * <p>[Entity handover](../entity-handover.md) has the real server coordinate a group transfer: when the lead
 * crosses to a different owner, every member stops after the source's final tick N, the group travels once with
 * all its links, and the destination installs the whole group before any member starts tick N+1. This keeps the
 * half of that the server owns: which group is on its way where, at which attempt, and which members therefore may
 * not tick. The holds themselves live in {@link EntityGroupInstalls}; this records the decision
 * {@link EntityOwnershipTracker#plan} made, so the transfer that is still in flight can be reported, retried, or
 * released by the attempt that owns it.
 *
 * <p>A newer attempt for the same group replaces the older one, including the destination and the previous owners,
 * because a lead can cross again before the first install lands. Server thread only.
 */
public final class EntityGroupTransfers {
	/** One group on its way to a new owner, at the attempt that decided it. */
	public record Transfer(GroupKey group, long attemptId, long generation, long tick, Set<UUID> members,
			Owner destination) {
		public Transfer {
			members = Set.copyOf(members);
			Objects.requireNonNull(destination, "destination");
		}

		/** Whether a message names this attempt rather than an older one for the same group. */
		public boolean matches(long generation, long tick) {
			return this.generation == generation && this.tick == tick;
		}

		/**
		 * Whether one destination's answer names this transfer: the attempt it answers, the boundary that attempt was
		 * sent at, and the destination it was sent to. An accepted session that guesses a generation and a tick still
		 * cannot end a hold that was not addressed to it.
		 */
		public boolean answers(long attemptId, long generation, long tick, Owner destination) {
			return this.attemptId == attemptId && matches(generation, tick) && this.destination.equals(destination);
		}
	}

	private final EntityGroupInstalls installs;
	private final Map<GroupKey, Transfer> transfers = new HashMap<>();

	public EntityGroupTransfers(EntityGroupInstalls installs) {
		this.installs = Objects.requireNonNull(installs, "installs");
	}

	/**
	 * Take one group transfer the tracker planned, hold its members, and record where it is going.
	 *
	 * @param attemptId the id of the payload that carries this attempt, which the destination echoes back
	 * @return the transfer this one replaced, when the group was already on its way somewhere
	 */
	public Optional<Transfer> begin(Identifier dimension, long tick, long attemptId,
			EntityOwnershipTracker.TransferCandidate candidate) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(candidate, "candidate");
		var group = candidate.group();
		var key = new GroupKey(dimension, group.lead());
		var destination = candidate.destination();
		installs.expect(key, destination.generation(), tick, group.members());
		var transfer = new Transfer(key, attemptId, destination.generation(), tick, group.members(),
			destination.owner());
		return Optional.ofNullable(transfers.put(key, transfer));
	}

	/** Whether this entity may tick: false while a group holding it is on its way to another owner. */
	public boolean mayTick(UUID member) {
		return installs.mayTick(member);
	}

	/** The transfer of one group, for a caller that has to report or retry it. */
	public Optional<Transfer> pending(GroupKey group) {
		Objects.requireNonNull(group, "group");
		return Optional.ofNullable(transfers.get(group));
	}

	/** Every transfer in flight. */
	public List<Transfer> pending() {
		return List.copyOf(transfers.values());
	}

	/**
	 * End one transfer, installed or not, and release its members. Only the attempt that holds the group can end
	 * it, so a superseded attempt cannot release the members a newer transfer is still installing.
	 */
	public boolean release(GroupKey group, long generation, long tick) {
		Objects.requireNonNull(group, "group");
		var held = transfers.get(group);
		if (held == null || !held.matches(generation, tick)) return false;
		transfers.remove(group);
		return installs.release(group, generation, tick);
	}

	/** Forget every transfer, for a shutdown that ends the server rather than a transfer that ended. */
	public void clear() {
		transfers.clear();
	}

	/** How many groups are on their way, for a log or a test. */
	public int count() {
		return transfers.size();
	}
}
