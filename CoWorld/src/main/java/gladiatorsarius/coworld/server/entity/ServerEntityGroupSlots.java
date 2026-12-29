package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The destination level's side of a group install: complete entity state in, complete entity state out.
 *
 * <p>Creating a group is one call because an entity's saved data holds its passengers, not a pointer to its vehicle.
 * So every member's saved data has its passenger list taken out before the entity is made, the members are created
 * with their own identities, and they are added with every vehicle before its passengers - the order the snapshot
 * entity restore already uses. The undo discards exactly the entities this call created.
 *
 * <p>Server thread only, at a paused tail.
 */
public final class ServerEntityGroupSlots implements EntityGroupInstall.Slots {
	private final ServerLevel level;
	private final CanonicalReader.Limits limits;

	public ServerEntityGroupSlots(ServerLevel level, CanonicalReader.Limits limits) {
		this.level = Objects.requireNonNull(level, "level");
		this.limits = Objects.requireNonNull(limits, "limits");
	}

	@Override
	public EntityGroupInstall.Undo install(List<Member> members) {
		Objects.requireNonNull(members, "members");
		var created = new ArrayList<Entity>();
		var vehicles = new java.util.LinkedHashMap<UUID, UUID>();
		try {
			for (Member member : members) {
				var data = EntityStateBytes.decode(member.data(), limits);
				var type = Identifier.tryParse(data.getStringOr("id", ""));
				if (type == null) throw new IllegalStateException("member has no entity type: " + member.uuid());
				var entity = EntityRestoreCore.create(level, member.uuid(), type,
					EntityRestoreCore.withoutPassengers(data))
					.orElseThrow(() -> new IllegalStateException("member could not be created: " + member.uuid()));
				created.add(entity);
				for (UUID passenger : EntityRestoreCore.passengersOf(data)) vehicles.put(passenger, member.uuid());
			}
			// Every member enters the level first: an entity can only ride a vehicle the level already holds, and a
			// passenger attached before it is added does not stay attached.
			var plain = new LinkedHashMap<UUID, EntityRestoreCore.Loaded>();
			for (Entity entity : created) {
				plain.put(entity.getUUID(), new EntityRestoreCore.Loaded(entity, null, List.of()));
			}
			EntityRestoreCore.addVehiclesFirst(level, plain);
			// Then the links, in the payload's order, which already puts every vehicle before its passengers.
			for (Member member : members) {
				var vehicleId = vehicles.get(member.uuid());
				if (vehicleId == null) continue;
				var passenger = level.getEntity(member.uuid());
				var vehicle = level.getEntity(vehicleId);
				if (passenger == null || vehicle == null) {
					throw new IllegalStateException("member or vehicle missing after the add: " + member.uuid());
				}
				if (!passenger.startRiding(vehicle)) {
					throw new IllegalStateException("passenger refused its vehicle: " + member.uuid());
				}
			}
		} catch (RuntimeException failure) {
			discard(created);
			throw failure;
		}
		return () -> discard(created);
	}

	/** Takes the created entities out again, passengers first, because a vehicle with a passenger does not leave. */
	private static void discard(List<Entity> created) {
		for (int index = created.size() - 1; index >= 0; index--) {
			var entity = created.get(index);
			if (!entity.isRemoved()) entity.discard();
		}
	}

	@Override
	public boolean holds(UUID member) {
		Objects.requireNonNull(member, "member");
		var entity = level.getEntity(member);
		return entity != null && !entity.isRemoved();
	}

	@Override
	public Optional<byte[]> resident(UUID member) {
		Objects.requireNonNull(member, "member");
		var entity = level.getEntity(member);
		if (entity == null || entity.isRemoved()) return Optional.empty();
		return Optional.of(EntityStateBytes.capture(entity));
	}

	@Override
	public void remove(UUID member) {
		Objects.requireNonNull(member, "member");
		var entity = level.getEntity(member);
		if (entity == null) return;
		EntityRestoreCore.removeDeepestFirst(subtree(entity));
	}

	@Override
	public void restore(UUID member, byte[] state) {
		Objects.requireNonNull(member, "member");
		Objects.requireNonNull(state, "state");
		var data = EntityStateBytes.decode(state, limits);
		var type = Identifier.tryParse(data.getStringOr("id", ""));
		if (type == null) throw new IllegalStateException("member has no entity type: " + member);
		var entity = EntityRestoreCore.create(level, member, type, EntityRestoreCore.withoutPassengers(data))
			.orElseThrow(() -> new IllegalStateException("member could not be restored: " + member));
		// A resident comes back on its own; a passenger that is already here is attached again, not created twice.
		for (UUID passenger : EntityRestoreCore.passengersOf(data)) {
			var existing = level.getEntity(passenger);
			if (existing != null && !existing.isRemoved()) existing.startRiding(entity);
		}
		if (!level.addFreshEntity(entity)) throw new IllegalStateException("level refused a restored entity: " + member);
	}

	/** One entity and everything riding it, so a removal can start at the passengers. */
	private static List<Entity> subtree(Entity entity) {
		var collected = new ArrayList<Entity>();
		var seen = new HashSet<UUID>();
		collect(entity, collected, seen);
		return collected;
	}

	private static void collect(Entity entity, List<Entity> collected, Set<UUID> seen) {
		if (!seen.add(entity.getUUID())) return;
		collected.add(entity);
		for (Entity passenger : entity.getPassengers()) collect(passenger, collected, seen);
	}
}
