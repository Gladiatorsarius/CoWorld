package gladiatorsarius.coworld.server.entity;

import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The groups that are mid-transfer on the real server, so that no member of one ticks before the whole group is
 * installed.
 *
 * <p>[Entity handover](../entity-handover.md) makes a riding/leash group one transfer unit even when its members
 * span differently owned chunks: the source stops every member after its final tick N, sends the group once with
 * all its links, and the destination installs the whole group before any member starts tick N+1. This keeps the
 * server's own answer to "may this entity tick yet" while a transfer is in flight, and it refuses a release that
 * does not name the attempt it belongs to, so an old owner cannot release the members of a newer transfer.
 *
 * <p>An entity UUID identifies one entity in one place, so a member is remembered once, not once per dimension.
 * Server thread only.
 */
public final class EntityGroupInstalls {
	/** A group is identified by its dimension and its lead, which is the identity the cycle and transfer paths use. */
	public record GroupKey(Identifier dimension, UUID lead) {
		public GroupKey {
			Objects.requireNonNull(dimension, "dimension");
			Objects.requireNonNull(lead, "lead");
		}
	}

	/** One group whose install the server is waiting for, at the exact attempt that asked for it. */
	public record Pending(GroupKey group, long generation, long tick, Set<UUID> members) {
		public Pending {
			members = Set.copyOf(members);
		}

		public boolean matches(long generation, long tick) {
			return this.generation == generation && this.tick == tick;
		}
	}

	private final Map<GroupKey, Pending> pending = new HashMap<>();
	/**
	 * The group holding each member, replaced whole on every write and read without a lock: the entity tick asks this
	 * for every entity on the server, and a transfer that is in flight must not put a monitor in that path. Writes are
	 * server-thread only and stay under this object's own lock.
	 */
	private volatile Map<UUID, GroupKey> byMember = Map.of();

	/**
	 * Record that this group is being installed at this attempt, and hold every member of it until it is released.
	 * A newer attempt for the same group replaces the older one, releasing members it no longer carries. A member
	 * that another group already holds is refused: two groups cannot both claim one entity.
	 *
	 * @return the attempt this call replaced, when the group was already mid-transfer
	 */
	public synchronized Optional<Pending> expect(GroupKey group, long generation, long tick, Set<UUID> members) {
		Objects.requireNonNull(group, "group");
		Objects.requireNonNull(members, "members");
		if (generation < 0 || tick < 0) throw new IllegalArgumentException("negative attempt boundary");
		if (members.isEmpty()) throw new IllegalArgumentException("a group has at least one member");
		if (!members.contains(group.lead())) throw new IllegalArgumentException("the lead is a member of its group");
		for (UUID member : members) {
			var held = byMember.get(member);
			if (held != null && !held.equals(group)) {
				throw new IllegalArgumentException("entity already held by another group: " + member);
			}
		}
		var next = new Pending(group, generation, tick, members);
		var replaced = Optional.ofNullable(pending.put(group, next));
		var held = new HashMap<>(byMember);
		replaced.ifPresent(old -> old.members().forEach(held::remove));
		for (UUID member : next.members()) held.put(member, group);
		byMember = Map.copyOf(held);
		return replaced;
	}

	/**
	 * Whether this entity may tick: false while a group holding it waits for its install. This is the one read the
	 * entity tick makes, so it takes no lock: the member map is an immutable snapshot replaced on write.
	 */
	public boolean mayTick(UUID member) {
		Objects.requireNonNull(member, "member");
		return !byMember.containsKey(member);
	}

	/** The group this entity is held by, when one is. */
	public synchronized Optional<GroupKey> heldBy(UUID member) {
		Objects.requireNonNull(member, "member");
		return Optional.ofNullable(byMember.get(member));
	}

	/**
	 * End one transfer, installed or not, and release its members. Only the attempt that holds the group can end it:
	 * a release naming another generation or tick is refused, so a superseded attempt cannot release the group a
	 * newer attempt is still installing.
	 */
	public synchronized boolean release(GroupKey group, long generation, long tick) {
		Objects.requireNonNull(group, "group");
		var current = pending.get(group);
		if (current == null || !current.matches(generation, tick)) return false;
		pending.remove(group);
		var held = new HashMap<>(byMember);
		for (UUID member : current.members()) held.remove(member);
		byMember = Map.copyOf(held);
		return true;
	}

	/** The transfer the server is waiting for, for a caller that has to report or retry it. */
	public synchronized Optional<Pending> pending(GroupKey group) {
		Objects.requireNonNull(group, "group");
		return Optional.ofNullable(pending.get(group));
	}

	/** How many groups are mid-transfer, for a log or a test. */
	public synchronized int count() {
		return pending.size();
	}

	/** Forget every transfer, for a shutdown that ends the server rather than a transfer that ended. */
	public synchronized void clear() {
		pending.clear();
		byMember = Map.of();
	}
}
