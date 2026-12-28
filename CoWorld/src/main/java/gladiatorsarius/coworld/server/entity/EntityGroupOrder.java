package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Group;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The order a group's members have to be written in: every vehicle before the entities riding it, every leash holder
 * before the entity it leads.
 *
 * <p>[Entity handover](../../../../../docs/entity-handover.md) sends a group once with all its links and has the
 * destination install the whole group before any member ticks, so the producer has to state the order: a passenger
 * cannot be seated on a vehicle that does not exist yet. Members with no relation between them come out in the
 * canonical unsigned 128-bit order, so two runs over the same topology produce the same list.
 *
 * <p>A passenger keeps the place its vehicle's passenger list gives it; members with no such place come out in the
 * canonical order. Links to entities that are not members - a player riding a horse, a player leading a leash - are ignored here:
 * they are references the member's own state carries, not members that have to exist first.
 */
public final class EntityGroupOrder {
	private static final Comparator<UUID> UUID_ORDER =
		(left, right) -> {
			int high = Long.compareUnsigned(left.getMostSignificantBits(), right.getMostSignificantBits());
			return high != 0 ? high : Long.compareUnsigned(left.getLeastSignificantBits(), right.getLeastSignificantBits());
		};

	private EntityGroupOrder() {
	}

	/**
	 * The group's members in install order.
	 *
	 * @throws IllegalArgumentException when the links inside one group form a cycle, which no order can satisfy
	 */
	public static List<UUID> of(Group group, List<Riding> riding, List<Leash> leashes) {
		Objects.requireNonNull(group, "group");
		Objects.requireNonNull(riding, "riding");
		Objects.requireNonNull(leashes, "leashes");
		var members = new HashSet<>(group.members());
		var waiting = new HashMap<UUID, Set<UUID>>();
		var dependents = new HashMap<UUID, Set<UUID>>();
		for (UUID member : members) {
			waiting.put(member, new HashSet<>());
			dependents.put(member, new HashSet<>());
		}
		for (Riding ride : riding) {
			if (!members.contains(ride.vehicle())) continue;
			for (UUID passenger : ride.passengers()) {
				if (!members.contains(passenger)) continue;
				edge(waiting, dependents, ride.vehicle(), passenger);
			}
		}
		for (Leash leash : leashes) {
			if (!members.contains(leash.holder()) || !members.contains(leash.entity())) continue;
			edge(waiting, dependents, leash.holder(), leash.entity());
		}
		// A member the source listed as a passenger keeps that place among the members waiting on the same vehicle;
		// everything else falls back to the canonical order.
		var rank = new HashMap<UUID, Integer>();
		int listed = 0;
		for (Riding ride : riding) {
			for (UUID passenger : ride.passengers()) {
				if (members.contains(passenger)) rank.putIfAbsent(passenger, listed++);
			}
		}
		var ordered = new ArrayList<UUID>(members.size());
		var ready = new ArrayList<>(members);
		ready.sort((left, right) -> {
			int byRank = Integer.compare(rank.getOrDefault(left, Integer.MAX_VALUE),
				rank.getOrDefault(right, Integer.MAX_VALUE));
			return byRank != 0 ? byRank : UUID_ORDER.compare(left, right);
		});
		while (!ready.isEmpty()) {
			UUID next = null;
			for (UUID candidate : ready) {
				if (waiting.get(candidate).isEmpty()) {
					next = candidate;
					break;
				}
			}
			if (next == null) throw new IllegalArgumentException("riding or leash links form a cycle in one group");
			ready.remove(next);
			ordered.add(next);
			for (UUID dependent : dependents.get(next)) waiting.get(dependent).remove(next);
		}
		return ordered;
	}

	private static void edge(Map<UUID, Set<UUID>> waiting, Map<UUID, Set<UUID>> dependents, UUID first, UUID second) {
		if (first.equals(second)) throw new IllegalArgumentException("an entity cannot ride or lead itself");
		waiting.get(second).add(first);
		dependents.get(first).add(second);
	}
}
