package gladiatorsarius.coworld.common.entityhandover;

import net.minecraft.world.level.ChunkPos;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BinaryOperator;
import java.util.function.Function;

/** Resolves entity groups for one dimension at a completed-tick boundary. Does not move or tick entities. */
public final class EntityGroupMath {
	private EntityGroupMath() {}

	public record Position(double x, double z) {
		public ChunkPos chunk() {
			return new ChunkPos(chunkCoordinate(x), chunkCoordinate(z));
		}
	}

	/** One vehicle's ordered passenger list, the source of truth for both directions of a mount link. */
	public record Riding(UUID vehicle, List<UUID> passengers) {
		public Riding {
			Objects.requireNonNull(vehicle, "vehicle");
			passengers = List.copyOf(passengers);
		}
	}

	/** Directed leash reference from the leashed entity to its holder. */
	public record Leash(UUID entity, UUID holder) {
		public Leash {
			Objects.requireNonNull(entity, "entity");
			Objects.requireNonNull(holder, "holder");
		}
	}

	public record Group(UUID lead, ChunkPos chunk, Set<UUID> members) {
		public Group {
			members = Set.copyOf(members);
		}
	}

	/** Members already at destination remain part of group; only incoming members need state transfer. */
	public record Ownership<O>(Group group, O destination, Map<UUID, O> incomingFrom) {
		public Ownership {
			incomingFrom = Map.copyOf(incomingFrom);
		}
	}

	/** Groups keyed by lead UUID. Relationships retain their original directions and passenger order. */
	public record Topology(Map<UUID, Group> groups, List<Riding> riding, List<Leash> leashes) {
		public Topology {
			groups = Map.copyOf(groups);
			riding = List.copyOf(riding);
			leashes = List.copyOf(leashes);
		}

		/**
		 * Uses the post-tick chunk ownership view in this dimension and the actual current owner for every
		 * non-player. Callers must establish a consistent tick boundary and handle the transfer atomically.
		 */
		public <O> Map<UUID, Ownership<O>> ownership(Function<ChunkPos, O> chunkOwner, Map<UUID, O> currentOwners) {
			var ownership = new HashMap<UUID, Ownership<O>>();
			for (Group group : groups.values()) {
				O destination = chunkOwner.apply(group.chunk());
				if (destination == null) throw new IllegalArgumentException("missing owner for lead chunk " + group.chunk());
				var incoming = new HashMap<UUID, O>();
				for (UUID member : group.members()) {
					O current = currentOwners.get(member);
					if (current == null) throw new IllegalArgumentException("missing current entity owner for " + member);
					if (!destination.equals(current)) incoming.put(member, current);
				}
				ownership.put(group.lead(), new Ownership<>(group, destination, incoming));
			}
			return Map.copyOf(ownership);
		}
	}

	/**
	 * Non-player positions must cover every non-player relationship endpoint. Player UUIDs are classified
	 * explicitly rather than treating missing non-player entities as external references. Unexpected dangling
	 * endpoints and conflicting vehicle/leash declarations fail closed.
	 */
	public static Topology resolve(Map<UUID, Position> nonPlayers, Set<UUID> players,
			List<Riding> riding, List<Leash> leashes) {
		var links = new HashMap<UUID, Node>();
		var vehicles = new HashSet<UUID>();
		var riders = new HashSet<UUID>();
		var leashed = new HashSet<UUID>();
		for (Riding link : riding) {
			if (!vehicles.add(link.vehicle())) throw new IllegalArgumentException("vehicle declared more than once");
			Node vehicle = node(links, nonPlayers, players, link.vehicle());
			for (UUID riderId : link.passengers()) {
				if (!riders.add(riderId)) throw new IllegalArgumentException("passenger claimed more than once");
				Node rider = node(links, nonPlayers, players, riderId);
				if (vehicle == null || rider == null) continue;
				vehicle.carriesNonPlayer = true;
				rider.hasNonPlayerVehicle = true;
				vehicle.neighbours.add(riderId);
				rider.neighbours.add(link.vehicle());
			}
		}
		for (Leash link : leashes) {
			if (!leashed.add(link.entity())) throw new IllegalArgumentException("leash declared more than once");
			Node entity = node(links, nonPlayers, players, link.entity());
			Node holder = node(links, nonPlayers, players, link.holder());
			if (entity == null || holder == null) continue;
			holder.holdsLeash = true;
			entity.neighbours.add(link.holder());
			holder.neighbours.add(link.entity());
		}

		var groups = new HashMap<UUID, Group>();
		nonPlayers.forEach((id, position) -> {
			Objects.requireNonNull(id, "entity ID");
			Objects.requireNonNull(position, "entity position");
			if (players.contains(id)) throw new IllegalArgumentException("entity also classified as a player");
			if (!links.containsKey(id)) groups.put(id, new Group(id, position.chunk(), Set.of(id)));
		});
		var pending = new ArrayDeque<UUID>();
		while (!links.isEmpty()) {
			var members = new HashSet<UUID>();
			UUID lowest = null;
			UUID candidate = null;
			pending.push(links.keySet().iterator().next());
			while (!pending.isEmpty()) {
				UUID current = pending.pop();
				Node node = links.remove(current);
				if (node == null) continue;
				members.add(current);
				lowest = least(lowest, current);
				if (node.holdsLeash || (node.carriesNonPlayer && !node.hasNonPlayerVehicle)) {
					candidate = least(candidate, current);
				}
				pending.addAll(node.neighbours);
			}
			UUID lead = candidate != null ? candidate : lowest;
			groups.put(lead, new Group(lead, nonPlayers.get(lead).chunk(), members));
		}
		return new Topology(groups, riding, leashes);
	}

	private static Node node(Map<UUID, Node> links, Map<UUID, Position> nonPlayers, Set<UUID> players, UUID id) {
		if (nonPlayers.containsKey(id)) return links.computeIfAbsent(id, unused -> new Node());
		if (players.contains(id)) return null;
		throw new IllegalArgumentException("unknown relationship endpoint " + id);
	}

	private static int chunkCoordinate(double coordinate) {
		// Floor to a block first so a negative subnormal coordinate cannot underflow to -0 before flooring.
		double chunk = Math.floor(Math.floor(coordinate) / 16.0);
		if (!Double.isFinite(chunk) || chunk < Integer.MIN_VALUE || chunk > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("position outside chunk coordinate range");
		}
		return (int) chunk;
	}

	/** Ids in unsigned order, so an id whose top bit is set still orders above one whose top bit is clear. */
	private static final Comparator<UUID> UNSIGNED_ORDER = (left, right) -> {
		int most = Long.compareUnsigned(left.getMostSignificantBits(), right.getMostSignificantBits());
		return most != 0 ? most : Long.compareUnsigned(left.getLeastSignificantBits(), right.getLeastSignificantBits());
	};

	/** The smaller of two ids; two ids that compare equal are the same id, so either answer is the answer. */
	private static final BinaryOperator<UUID> LEAST = BinaryOperator.minBy(UNSIGNED_ORDER);

	private static UUID least(UUID left, UUID right) {
		return left == null ? right : LEAST.apply(left, right);
	}

	/** One relationship endpoint. A component's lead is its lowest leash holder or unmounted carrier. */
	private static final class Node {
		private final List<UUID> neighbours = new ArrayList<>(2);
		private boolean carriesNonPlayer;
		private boolean hasNonPlayerVehicle;
		private boolean holdsLeash;
	}
}
