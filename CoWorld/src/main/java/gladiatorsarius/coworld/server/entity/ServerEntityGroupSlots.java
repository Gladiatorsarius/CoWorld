package gladiatorsarius.coworld.server.entity;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.EntityRestoreCore;
import gladiatorsarius.coworld.common.hash.EntityStateBytes;
import gladiatorsarius.coworld.common.protocol.GroupPackets.Member;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Collection;
import java.util.HashSet;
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
	public List<CompoundTag> admit(List<Member> members) {
		Objects.requireNonNull(members, "members");
		var decoded = new ArrayList<CompoundTag>(members.size());
		// Every member is read and checked before anything is created or removed, because one member that must not be
		// here has to leave the level exactly as it was: a player is never a group member (docs/entity-handover.md), and
		// a payload that names one is refused here rather than created and then undone.
		for (Member member : members) {
			var data = EntityStateBytes.decode(member.data(), limits);
			var type = Identifier.tryParse(data.getStringOr("id", ""));
			if (type == null) throw new IllegalStateException("member has no entity type: " + member.uuid());
			if (EntityRestoreCore.isPlayerType(type)) {
				throw new IllegalStateException("a player is not a group member: " + member.uuid());
			}
			decoded.add(data);
		}
		return decoded;
	}

	@Override
	public void install(List<Member> members, List<CompoundTag> decoded) {
		Objects.requireNonNull(members, "members");
		Objects.requireNonNull(decoded, "decoded");
		var created = new ArrayList<Entity>();
		var vehicles = new java.util.LinkedHashMap<UUID, UUID>();
		try {
			for (int index = 0; index < members.size(); index++) {
				var member = members.get(index);
				var data = decoded.get(index);
				var type = Identifier.tryParse(data.getStringOr("id", ""));
				var entity = EntityRestoreCore.stage(level, member.uuid(), type,
					EntityRestoreCore.withoutPassengers(data))
					.orElseThrow(() -> new IllegalStateException("member could not be created: " + member.uuid()));
				created.add(entity);
				for (UUID passenger : EntityRestoreCore.passengersOf(data)) vehicles.put(passenger, member.uuid());
			}
			// Every member of the group exists before any overlay is applied, so a saved reference resolves against the
			// whole attempt. Applying each overlay as its member was created made a member that targets one created
			// after it - or two mobs that target each other - decline, and the whole group went with it.
			for (int index = 0; index < members.size(); index++) {
				EntityRestoreCore.applyOverlay(decoded.get(index), created.get(index),
					id -> stagedOrPresent(created, id), id -> notCarried(created, id));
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
			// Then the leashes, on the same rule: the entity that carries one is created with the holder's identity and
			// nothing attaches it, so both ends have to be in the level before the link is made.
			for (int index = 0; index < members.size(); index++) {
				var holderId = EntityRestoreCore.leashHolderOf(decoded.get(index)).orElse(null);
				if (holderId == null) continue;
				var leashed = level.getEntity(members.get(index).uuid());
				var holder = level.getEntity(holderId);
				// The holder need not be a member: a player who leashed a member is not in the payload, and it is
				// attached to all the same when this level already has it, so the member does not come back loose.
				// A holder this level does not have is the one case left loose, the same outcome as the roster
				// dropping a link whose other end the level does not hold.
				if (!(leashed instanceof Leashable leashable) || holder == null) continue;
				leashable.setLeashedTo(holder, true);
				// The identity the restore could not resolve is the level's own recovery: it re-looks the holder up
				// every tick, and a hundred ticks on it drops the lead and the link. Once the link is attached here it
				// has nothing left to resolve, so it goes - but only where the attach is final, both ends able to
				// interact with the level. Where it is not, the delay is the level's way to finish the job itself.
				if (leashed.canInteractWithLevel() && holder.canInteractWithLevel()) {
					var leashData = leashable.getLeashData();
					if (leashData != null) leashData.delayedLeashInfo = null;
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
		// A player is not a member: answering true would let a repeated attempt for a group whose identity a player holds
		// answer installed, when nothing of that group is here.
		return entity != null && !entity.isRemoved() && !(entity instanceof Player);
	}

	@Override
	public boolean holdsPlayer(UUID member) {
		Objects.requireNonNull(member, "member");
		if (level.getEntity(member) instanceof Player) return true;
		// A player this level does not hold is still a player: one standing in another dimension is not in this level's
		// entity map at all, and the server's own list is what knows it. A player who is offline is in neither, which is
		// the case this cannot reach.
		return level.getServer().getPlayerList().getPlayer(member) != null;
	}

	@Override
	public Optional<byte[]> resident(UUID member) {
		Objects.requireNonNull(member, "member");
		var entity = level.getEntity(member);
		if (entity == null || entity.isRemoved()) return Optional.empty();
		return Optional.of(EntityStateBytes.capture(entity));
	}

	/**
	 * Remove these members from one level and answer which ones actually left.
	 *
	 * <p>A member the level does not hold at this moment is not removed and is not reported: a caller that moves
	 * authority on an install answer has to know which members it no longer holds, or one that was out of the level
	 * when the answer arrived becomes a duplicate that ticks where it stands forever.
	 *
	 * <p>A group carrying a player passenger keeps its source copy. The install does not carry that passenger yet, so
	 * removing the vehicle here would leave the player behind with nothing to ride; the group stays whole where it is
	 * until the passenger work lands.
	 */
	public static Set<UUID> discard(ServerLevel level, Collection<UUID> members) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(members, "members");
		var found = new ArrayList<Entity>(members.size());
		for (var member : members) {
			var entity = level.getEntity(member);
			if (entity == null) continue;
			for (var passenger : entity.getPassengers()) {
				if (passenger instanceof Player) {
					CoWorldLog.debug("[entity] source copy kept member={} reason=player passenger", member);
					return Set.of();
				}
			}
			found.add(entity);
		}
		var removed = new HashSet<UUID>(found.size());
		for (var entity : found) {
			for (var passenger : List.copyOf(entity.getPassengers())) passenger.stopRiding();
			entity.discard();
			removed.add(entity.getUUID());
		}
		return Set.copyOf(removed);
	}

	@Override
	public void remove(UUID member) {
		Objects.requireNonNull(member, "member");
		var entity = level.getEntity(member);
		if (entity == null) return;
		// A player is never a group's to remove: it has its own authority path, and nothing here could restore it.
		if (entity instanceof Player) return;
		// The member only. A passenger it carries is not this group's to delete: a player riding it stays in the
		// level, and a member passenger is removed by its own call. restoreAll() attaches back what is still here.
		for (var passenger : List.copyOf(entity.getPassengers())) {
			passenger.stopRiding();
		}
		entity.discard();
	}

	/**
	 * All or nothing: every member is created and added before any link is attached, and a restore that fails part way
	 * takes back out whatever it had already put in, so the destination is left exactly as it was.
	 *
	 * <p>Every member is staged before any overlay is applied, the order the install and the chunk restore use: a saved
	 * reference resolves against the whole rollback, so a member that targets one created after it - or two mobs that
	 * target each other - are ordinary cases here too. A staged member the rollback never adds is in no level, so
	 * nothing sees it and the undo below has nothing to take back out.
	 */
	@Override
	public void restoreAll(Map<UUID, byte[]> states) {
		Objects.requireNonNull(states, "states");
		var vehicles = new java.util.LinkedHashMap<UUID, UUID>();
		for (var entry : states.entrySet()) {
			var data = EntityStateBytes.decode(entry.getValue(), limits);
			for (UUID passenger : EntityRestoreCore.passengersOf(data)) vehicles.put(passenger, entry.getKey());
			EntityRestoreCore.vehicleOf(data).ifPresent(vehicle -> vehicles.put(entry.getKey(), vehicle));
		}
		// The staging pass decodes each member's state once and keeps it for that member's overlay: the create and the
		// overlay are two passes over the same data, so a second decode would buy nothing.
		var staged = new ArrayList<Entity>();
		var stagedStates = new java.util.LinkedHashMap<UUID, CompoundTag>();
		var stagedById = new java.util.LinkedHashMap<UUID, Entity>();
		for (var entry : states.entrySet()) {
			var data = EntityStateBytes.decode(entry.getValue(), limits);
			var type = Identifier.tryParse(data.getStringOr("id", ""));
			if (type == null) throw new IllegalStateException("member has no entity type: " + entry.getKey());
			var entity = EntityRestoreCore.stage(level, entry.getKey(), type,
				EntityRestoreCore.withoutPassengers(data))
				.orElseThrow(() -> new IllegalStateException("member could not be restored: " + entry.getKey()));
			staged.add(entity);
			stagedById.put(entry.getKey(), entity);
			stagedStates.put(entry.getKey(), data);
		}
		restoreEvery(states, vehicles, new RestoreSteps() {
			@Override
			public boolean restore(UUID member, byte[] state) {
				var data = stagedStates.get(member);
				var entity = stagedById.get(member);
				if (data == null || entity == null) throw new IllegalStateException("member was not staged: " + member);
				EntityRestoreCore.applyOverlay(data, entity, id -> stagedOrPresent(staged, id),
					id -> notCarried(staged, id));
				return level.addFreshEntity(entity);
			}

			@Override
			public boolean link(UUID passenger, UUID vehicle) {
				var rider = level.getEntity(passenger);
				var seat = level.getEntity(vehicle);
				// A link whose other end is not here is dropped, the same rule the roster uses for a group.
				if (rider == null || seat == null || rider.isRemoved() || seat.isRemoved()) return true;
				return rider.startRiding(seat);
			}

			@Override
			public void discard(UUID member) {
				var entity = level.getEntity(member);
				if (entity != null) entity.discard();
			}
		});
	}

	/**
	 * One identity a member's saved state names: a member staged in this attempt, or an entity the level holds that is
	 * staying. Every member is staged before any overlay is applied, so the whole group is in the first list by the time
	 * an overlay asks. A target neither holds declines, which is what docs/adapter.md asks for - a missing referenced
	 * target declines the install rather than binding to nothing.
	 */
	/**
	 * Whether a reference a member's saved data names is one this group could not carry: not a member of it, and not an
	 * entity the level holds. docs/adapter.md's rule, and the same one the chunk restore applies: a missing target
	 * declines when the snapshot could have carried it, and a member is restored without a reference the snapshot never
	 * carried - a mob that chased something outside the group re-acquires a target on its own.
	 */
	private boolean notCarried(java.util.List<Entity> staged, UUID id) {
		for (var member : staged) {
			if (member.getUUID().equals(id)) return false;
		}
		if (level.getEntity(id) != null) return false;
		CoWorldLog.info("[install] target not carried group target={} member_held=false level=absent", id);
		return true;
	}

	private Entity stagedOrPresent(java.util.List<Entity> staged, UUID id) {
		for (var entity : staged) {
			if (entity.getUUID().equals(id)) return entity;
		}
		var inLevel = level.getEntity(id);
		return inLevel == null || inLevel.isRemoved() ? null : inLevel;
	}

	/** What a restore does to one member, so the order it works in and the undo it owes are provable without a level. */
	interface RestoreSteps {
		/** Create and add the member; false when the level refused it. */
		boolean restore(UUID member, byte[] state);

		/** Attach the passenger to its vehicle; false when it refused. */
		boolean link(UUID passenger, UUID vehicle);

		/** Take back out a member this restore put in. */
		void discard(UUID member);
	}

	/**
	 * Every member first, then every link, and nothing left behind if a step fails: an entity attached to one the level
	 * does not hold yet does not stay attached, and a restore that fails half way must not leave half a group behind.
	 */
	static void restoreEvery(Map<UUID, byte[]> states, Map<UUID, UUID> links, RestoreSteps steps) {
		var restored = new ArrayList<UUID>();
		try {
			for (var entry : states.entrySet()) {
				if (!steps.restore(entry.getKey(), entry.getValue())) {
					throw new IllegalStateException("level refused a restored entity: " + entry.getKey());
				}
				restored.add(entry.getKey());
			}
			for (var entry : links.entrySet()) {
				if (!states.containsKey(entry.getKey()) && !states.containsKey(entry.getValue())) continue;
				if (!steps.link(entry.getKey(), entry.getValue())) {
					throw new IllegalStateException("passenger refused its vehicle after a restore: " + entry.getKey());
				}
			}
		} catch (RuntimeException failure) {
			for (int index = restored.size() - 1; index >= 0; index--) steps.discard(restored.get(index));
			throw failure;
		}
	}

}
