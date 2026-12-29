package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Leash;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Riding;
import gladiatorsarius.coworld.common.entityhandover.EntityGroupMath.Topology;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reads one dimension's entity groups out of a live level at a completed-tick boundary.
 *
 * <p>{@code docs/entity-handover.md} makes a riding/leash group one transfer unit even when its members span
 * differently owned chunks, so membership follows the level's own links in both directions: the vehicle a member
 * rides, the passengers it carries, the holder of its leash and the entities leashed to it. A player endpoint stays an
 * external reference - a player riding a horse is not transferred as a passenger - which is what
 * {@link EntityGroupMath#resolve} expects.
 *
 * <p>A group is only answered when every endpoint was found. A link to an entity this read cannot place, such as one
 * in an unloaded chunk, leaves a group that cannot be sent whole, and a group sent short would install a destination
 * that is neither the old authority nor the new one.
 *
 * <p>Server thread only. This reads loaded entities and changes nothing.
 */
public final class ServerEntityTopology {
	private ServerEntityTopology() {
	}

	/**
	 * The entities that stand in one chunk: a full-height box over the chunk's own bounds and then exact membership by
	 * each entity's own block position, so an entity just over the edge is not included. Players are left out, because
	 * a player is never a member of a group.
	 */
	public static List<Entity> entitiesIn(ServerLevel level, ChunkPos chunk) {
		var box = new AABB(chunk.getMinBlockX(), level.getMinY(), chunk.getMinBlockZ(),
			chunk.getMaxBlockX() + 1.0, level.getMaxY() + 1.0, chunk.getMaxBlockZ() + 1.0);
		var members = new ArrayList<Entity>();
		for (var entity : level.getEntities((Entity) null, box, entity -> true)) {
			if (entity instanceof ServerPlayer) continue;
			var at = entity.blockPosition();
			if ((at.getX() >> 4) == chunk.x() && (at.getZ() >> 4) == chunk.z()) members.add(entity);
		}
		return members;
	}

	/**
	 * The groups these entities belong to, or null when a link names an entity this read cannot place.
	 *
	 * <p>The whole connected component is followed from every seed, so a member standing in a chunk this read never
	 * looked at still travels with its group.
	 */
	public static Topology of(ServerLevel level, List<Entity> seeds) {
		var members = new LinkedHashMap<UUID, Entity>();
		var queue = new ArrayDeque<>(seeds);
		while (!queue.isEmpty()) {
			var entity = queue.poll();
			if (entity == null || entity.isRemoved() || entity instanceof ServerPlayer
				|| members.putIfAbsent(entity.getUUID(), entity) != null) continue;
			var vehicle = entity.getVehicle();
			if (vehicle != null) queue.add(vehicle);
			for (var passenger : entity.getPassengers()) queue.add(passenger);
			var holder = leashHolder(entity);
			if (holder != null) queue.add(holder);
			for (var leashed : Leashable.leashableLeashedTo(entity)) queue.add((Entity) leashed);
		}
		var positions = new LinkedHashMap<UUID, EntityGroupMath.Position>();
		var riding = new ArrayList<Riding>();
		var leashes = new ArrayList<Leash>();
		for (var entity : members.values()) {
			positions.put(entity.getUUID(), new EntityGroupMath.Position(entity.getX(), entity.getZ()));
			if (!entity.getPassengers().isEmpty()) {
				riding.add(new Riding(entity.getUUID(),
					entity.getPassengers().stream().map(Entity::getUUID).toList()));
			}
			var holder = leashHolder(entity);
			if (holder != null) leashes.add(new Leash(entity.getUUID(), holder.getUUID()));
		}
		var players = new HashSet<UUID>();
		for (var player : level.getServer().getPlayerList().getPlayers()) players.add(player.getUUID());
		try {
			return EntityGroupMath.resolve(positions, players, riding, leashes);
		} catch (IllegalArgumentException incomplete) {
			// A link to an entity this read cannot place leaves a group that cannot be sent whole. It waits for a
			// boundary where the whole component is loaded instead of being transferred in part.
			return null;
		}
	}

	/** The entity this one is leashed to, or null when it carries no leash. */
	private static Entity leashHolder(Entity entity) {
		return entity instanceof Leashable leashable && leashable.isLeashed() ? leashable.getLeashHolder() : null;
	}
}
