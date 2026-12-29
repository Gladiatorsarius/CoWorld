package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Map;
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
	public void install(List<Member> members) {
		Objects.requireNonNull(members, "members");
		var created = new ArrayList<Entity>();
		var vehicles = new java.util.LinkedHashMap<UUID, UUID>();
		var decoded = new java.util.LinkedHashMap<UUID, CompoundTag>();
		// Every member is read and checked before anything is created, because one member that must not be here has to
		// leave the level exactly as it was: a player is never a group member (docs/entity-handover.md), and a payload
		// that names one is refused here rather than created and then undone.
		for (Member member : members) {
			var data = EntityStateBytes.decode(member.data(), limits);
			var type = Identifier.tryParse(data.getStringOr("id", ""));
			if (type == null) throw new IllegalStateException("member has no entity type: " + member.uuid());
			var entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(type).orElse(null);
			if (entityType != null && Player.class.isAssignableFrom(entityType.getBaseClass())) {
				throw new IllegalStateException("a player is not a group member: " + member.uuid());
			}
			decoded.put(member.uuid(), data);
		}
		try {
			for (Member member : members) {
				var data = decoded.get(member.uuid());
				var type = Identifier.tryParse(data.getStringOr("id", ""));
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
			// Then the links. The wire carries the members in UUID order, not in install order, so this is a lookup per
			// member: every member is in the level by now, which is what makes a link survive the add.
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
		// The member only. A passenger it carries is not this group's to delete: a player riding it stays in the
		// level, and a member passenger is removed by its own call. restore() attaches back what is still here.
		for (var passenger : List.copyOf(entity.getPassengers())) {
			passenger.stopRiding();
		}
		entity.discard();
	}

	@Override
	public void restoreAll(Map<UUID, byte[]> states) {
		Objects.requireNonNull(states, "states");
		var restored = new ArrayList<Entity>();
		var vehicles = new java.util.LinkedHashMap<UUID, UUID>();
		for (var entry : states.entrySet()) {
			var data = EntityStateBytes.decode(entry.getValue(), limits);
			var type = Identifier.tryParse(data.getStringOr("id", ""));
			if (type == null) throw new IllegalStateException("member has no entity type: " + entry.getKey());
			var entity = EntityRestoreCore.create(level, entry.getKey(), type, EntityRestoreCore.withoutPassengers(data))
				.orElseThrow(() -> new IllegalStateException("member could not be restored: " + entry.getKey()));
			restored.add(entity);
			for (UUID passenger : EntityRestoreCore.passengersOf(data)) vehicles.put(passenger, entry.getKey());
			EntityRestoreCore.vehicleOf(data).ifPresent(vehicle -> vehicles.put(entry.getKey(), vehicle));
		}
		// Every member is back in the level before any link is attached: an entity attached to one the level does not
		// hold yet does not stay attached, so a passenger restored before its vehicle would come back riderless.
		for (Entity entity : restored) {
			if (!level.addFreshEntity(entity)) {
				throw new IllegalStateException("level refused a restored entity: " + entity.getUUID());
			}
		}
		for (var entry : vehicles.entrySet()) {
			var passenger = level.getEntity(entry.getKey());
			var vehicle = level.getEntity(entry.getValue());
			// A link whose other end is not here is dropped, the same rule the roster uses for a group.
			if (passenger == null || vehicle == null || passenger.isRemoved() || vehicle.isRemoved()) continue;
			if (!passenger.startRiding(vehicle)) {
				throw new IllegalStateException("passenger refused its vehicle after a restore: " + entry.getKey());
			}
		}
	}

}
