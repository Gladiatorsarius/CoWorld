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
		for (Entity entity : level.getAllEntities()) {
			if (entity instanceof ServerPlayer || entity.isRemoved()) continue;
			nonPlayers.put(entity.getUUID(), new Position(entity.getX(), entity.getZ()));
			var passengers = entity.getPassengers();
			if (!passengers.isEmpty()) {
				var ids = new ArrayList<UUID>(passengers.size());
				for (Entity passenger : passengers) ids.add(passenger.getUUID());
				riding.add(new Riding(entity.getUUID(), ids));
			}
			if (entity instanceof Leashable leashable) {
				var holder = leashable.getLeashHolder();
				// A fence knot is not an entity, so it is not a link the group rules can follow.
				if (holder != null) leashes.add(new Leash(entity.getUUID(), holder.getUUID()));
			}
		}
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
