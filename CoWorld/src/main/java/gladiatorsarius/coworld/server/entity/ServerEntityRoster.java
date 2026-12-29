package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Position;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;

import java.util.ArrayList;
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

	private ServerEntityRoster(ServerLevel level) {
		for (ServerPlayer player : level.players()) players.add(player.getUUID());
		// One read of the level for both walks: the entities are the same list twice, and a level is read every tick.
		var entities = level.getAllEntities();
		for (Entity entity : entities) {
			if (entity instanceof ServerPlayer || entity.isRemoved()) continue;
			nonPlayers.put(entity.getUUID(), new Position(entity.getX(), entity.getZ()));
		}
		// A link whose other end this level does not hold is not a link the group rules can follow: they refuse a
		// whole topology over it, which would leave this level unreconciled. So both ends are checked against what was
		// read, and a link with an end that is not here is left out. A fence knot is an entity and is kept: a group
		// leashed to one travels with it, exactly as it does for any other holder.
		for (Entity entity : entities) {
			if (entity instanceof ServerPlayer || entity.isRemoved()) continue;
			var passengers = entity.getPassengers();
			if (!passengers.isEmpty()) {
				var ids = new ArrayList<UUID>(passengers.size());
				for (Entity passenger : passengers) {
					if (holds(passenger.getUUID())) ids.add(passenger.getUUID());
				}
				if (!ids.isEmpty()) riding.add(new Riding(entity.getUUID(), ids));
			}
			if (entity instanceof Leashable leashable) {
				var holder = leashable.getLeashHolder();
				if (holder != null && holds(holder.getUUID())) {
					leashes.add(new Leash(entity.getUUID(), holder.getUUID()));
				}
			}
		}
	}

	/** Whether this level holds the entity a link names, so the link can be followed. */
	private boolean holds(UUID entity) {
		return nonPlayers.containsKey(entity) || players.contains(entity);
	}

	/** Take one dimension's entities as they stand now. */
	public static ServerEntityRoster of(ServerLevel level) {
		return new ServerEntityRoster(Objects.requireNonNull(level, "level"));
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
