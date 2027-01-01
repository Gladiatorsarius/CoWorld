package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * One dimension's entities as {@link EntityGroupMath#resolve} needs them, read at a completed-tick boundary.
 *
 * <p>Players are classified apart from non-players rather than left out: a horse a player rides, or a wolf a player
 * leads, is a link the group rules have to see, and the doc makes a player an external reference in it rather than a
 * member. Every other entity is a non-player with its position, so the group's lead chunk is the chunk its own
 * position falls in.
 *
 * <p>Reading the level is the caller's completed boundary; this class only takes the snapshot. Server thread only.
 */
public final class ServerEntityRoster implements EntityTransferCoordinator.Roster {
	private final Map<UUID, Position> nonPlayers = new HashMap<>();
	private final Set<UUID> players = new HashSet<>();
	private final List<Riding> riding = new ArrayList<>();
	private final List<Leash> leashes = new ArrayList<>();

	private ServerEntityRoster(Collection<UUID> playerIds, List<View> entities) {
		players.addAll(playerIds);
		// One read of the level for both walks: the entities are the same list twice, and a level is read every tick.
		for (View entity : entities) {
			if (entity.player() || entity.removed()) continue;
			nonPlayers.put(entity.uuid(), new Position(entity.x(), entity.z()));
		}
		// A link whose other end this level does not hold is not a link the group rules can follow: they refuse a
		// whole topology over it, which would leave this level unreconciled. So both ends are checked against what was
		// read, and a link with an end that is not here is left out. A fence knot is an entity and is kept: a group
		// leashed to one travels with it, exactly as it does for any other holder.
		for (View entity : entities) {
			if (entity.player() || entity.removed()) continue;
			var passengers = entity.passengers();
			if (!passengers.isEmpty()) {
				var ids = new ArrayList<UUID>(passengers.size());
				for (UUID passenger : passengers) {
					if (holds(passenger)) ids.add(passenger);
				}
				if (!ids.isEmpty()) riding.add(new Riding(entity.uuid(), ids));
			}
			var holder = entity.leashHolder();
			if (holder != null && holds(holder)) {
				leashes.add(new Leash(entity.uuid(), holder));
			}
		}
	}

	/** Whether this level holds the entity a link names, so the link can be followed. */
	private boolean holds(UUID entity) {
		return nonPlayers.containsKey(entity) || players.contains(entity);
	}

	/** Take one dimension's entities as they stand now. */
	public static ServerEntityRoster of(ServerLevel level) {
		Objects.requireNonNull(level, "level");
		var playerIds = new ArrayList<UUID>();
		for (ServerPlayer player : level.players()) playerIds.add(player.getUUID());
		var entities = new ArrayList<View>();
		for (Entity entity : level.getAllEntities()) entities.add(new LevelView(entity));
		return of(playerIds, entities);
	}

	/** The same classification over entities a test can build, with the level read left to the caller. */
	static ServerEntityRoster of(Collection<UUID> playerIds, List<View> entities) {
		return new ServerEntityRoster(List.copyOf(playerIds), List.copyOf(entities));
	}

	/** One entity as the roster reads it: what the level holds, without the level. */
	interface View {
		UUID uuid();

		boolean player();

		boolean removed();

		double x();

		double z();

		List<UUID> passengers();

		UUID leashHolder();
	}

	/** The view of a live entity, read when the classification asks for it and not before. */
	private record LevelView(Entity entity) implements View {
		@Override
		public UUID uuid() {
			return entity.getUUID();
		}

		@Override
		public boolean player() {
			return entity instanceof ServerPlayer;
		}

		@Override
		public boolean removed() {
			return entity.isRemoved();
		}

		@Override
		public double x() {
			return entity.getX();
		}

		@Override
		public double z() {
			return entity.getZ();
		}

		@Override
		public List<UUID> passengers() {
			var passengers = entity.getPassengers();
			var ids = new ArrayList<UUID>(passengers.size());
			for (Entity passenger : passengers) ids.add(passenger.getUUID());
			return ids;
		}

		@Override
		public UUID leashHolder() {
			var holder = entity instanceof Leashable leashable ? leashable.getLeashHolder() : null;
			return holder == null ? null : holder.getUUID();
		}
	}

	@Override
	public Map<UUID, Position> nonPlayers() {
		return nonPlayers;
	}

	@Override
	public Set<UUID> players() {
		return players;
	}

	@Override
	public List<Riding> riding() {
		return riding;
	}

	@Override
	public List<Leash> leashes() {
		return leashes;
	}
}
