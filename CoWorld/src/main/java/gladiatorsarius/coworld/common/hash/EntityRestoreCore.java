package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The parts of an entity restore that are the same whether the entities come from a chunk snapshot or a group
 * payload: create one entity from its saved data, take a set of entities out of the level, and add a set of them back
 * with every vehicle before its passengers.
 *
 * <p>Order is the contract in both directions. Removal takes passengers before their vehicles, because an entity that
 * still carries a passenger does not leave the level cleanly. Creation adds a vehicle before its passengers, because
 * a passenger cannot ride something that does not exist yet. An entity's saved data holds its passengers, not a
 * pointer to its vehicle, which is why a restore has to create the members itself and attach them rather than letting
 * each member's own data create its passengers twice.
 *
 * <p>Server thread only, at a paused tail.
 */
public final class EntityRestoreCore {
	/** One entity, loaded and ready to be added, with the identities it is attached to. */
	public record Loaded(Entity entity, UUID vehicle, List<UUID> passengers) { }

	private EntityRestoreCore() {
	}

	/**
	 * Create one entity from its saved data, with the saved identity. Empty when this game cannot make it, or when the
	 * result is not the entity the data names.
	 */
	public static Optional<Entity> create(ServerLevel level, UUID member, Identifier typeId, CompoundTag data) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(member, "member");
		Objects.requireNonNull(typeId, "typeId");
		Objects.requireNonNull(data, "data");
		var type = BuiltInRegistries.ENTITY_TYPE.getOptional(typeId).orElse(null);
		if (type == null) return Optional.empty();
		var problems = new ProblemReporter.Collector();
		var created = EntityType.create(type, TagValueInput.create(problems, level.registryAccess(), data.copy()),
			level, EntitySpawnReason.LOAD);
		if (!problems.isEmpty() || created.isEmpty()) return Optional.empty();
		var entity = created.get();
		if (!entity.getUUID().equals(member) || entity.level() != level || entity.isRemoved()) return Optional.empty();
		EntityCapture.restoreOverlay(data, entity, uuid -> null);
		return Optional.of(entity);
	}

	/**
	 * Put a saved entity's state onto an entity that is already in this level, the same way {@link #create} puts it
	 * onto a new one.
	 */
	public static void apply(ServerLevel level, Entity entity, CompoundTag data) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(entity, "entity");
		Objects.requireNonNull(data, "data");
		var problems = new ProblemReporter.Collector();
		entity.load(TagValueInput.create(problems, level.registryAccess(), data.copy()));
		EntityCapture.restoreOverlay(data, entity, uuid -> null);
	}

	/**
	 * Whether a saved entity type is a player. A player is never a member of a transfer unit - it has its own authority
	 * path - so both the snapshot graph and the group install refuse one, and this is the rule they share.
	 */
	public static boolean isPlayerType(Identifier typeId) {
		return typeId != null && typeId.equals(Identifier.withDefaultNamespace("player"));
	}

	/**
	 * The saved data without the links it carries, so creating the entity does not create or attach its passengers.
	 * The capture writes them as {@code passengers} and {@code vehicle} next to the vanilla fields and removes the
	 * vanilla {@code Passengers} list, so both spellings are taken out.
	 */
	public static CompoundTag withoutPassengers(CompoundTag data) {
		Objects.requireNonNull(data, "data");
		var copy = data.copy();
		copy.remove("Passengers");
		copy.remove("passengers");
		copy.remove("vehicle");
		return copy;
	}

	/** The identities of the passengers one entity's saved data lists. */
	public static List<UUID> passengersOf(CompoundTag data) {
		Objects.requireNonNull(data, "data");
		if (data.get("passengers") instanceof ListTag captured) {
			var ids = new ArrayList<UUID>(captured.size());
			for (int index = 0; index < captured.size(); index++) {
				var id = capturedUuid(captured.get(index));
				if (id != null) ids.add(id);
			}
			return ids;
		}
		if (!(data.get("Passengers") instanceof ListTag passengers)) return List.of();
		var ids = new ArrayList<UUID>(passengers.size());
		for (int index = 0; index < passengers.size(); index++) {
			if (!(passengers.get(index) instanceof CompoundTag passenger)) continue;
			var id = nativeUuid(passenger.get("UUID"));
			if (id != null) ids.add(id);
		}
		return ids;
	}

	/** The vehicle this entity rides, when its saved data names one. */
	public static Optional<UUID> vehicleOf(CompoundTag data) {
		Objects.requireNonNull(data, "data");
		return Optional.ofNullable(capturedUuid(data.get("vehicle")));
	}

	/**
	 * The entity this member is leashed to, when its saved data names one.
	 *
	 * <p>A leash is not a link the level re-attaches on its own: the entity that carries one is loaded with the holder's
	 * identity and nothing looks that holder up, so the destination has to attach it once both ends are in the level.
	 */
	public static Optional<UUID> leashHolderOf(CompoundTag data) {
		Objects.requireNonNull(data, "data");
		// Leashable saves the link under "leash" as Codec.xor(UUIDUtil.CODEC.fieldOf("leash").codec(), BlockPos.CODEC).
		// The entity side is a UUID - four ints - and the knot side is a block position, three ints, which names no
		// holder this side can attach. Where the xor nests the identity is not part of the link's meaning, so it is
		// read wherever it sits: the value itself, or the one field of a compound the xor wrapped it in.
		var leash = data.get("leash");
		if (leash == null) return Optional.empty();
		var direct = nativeUuid(leash);
		if (direct != null) return Optional.of(direct);
		if (!(leash instanceof CompoundTag wrapper)) return Optional.empty();
		for (String key : wrapper.keySet()) {
			var nested = nativeUuid(wrapper.get(key));
			if (nested != null) return Optional.of(nested);
		}
		return Optional.empty();
	}

	/** A captured identity: sixteen bytes, most significant first. */
	private static UUID capturedUuid(net.minecraft.nbt.Tag value) {
		if (!(value instanceof net.minecraft.nbt.ByteArrayTag encoded) || encoded.getAsByteArray().length != 16) {
			return null;
		}
		var bytes = java.nio.ByteBuffer.wrap(encoded.getAsByteArray());
		return new UUID(bytes.getLong(), bytes.getLong());
	}

	/** A vanilla entity UUID, saved as four ints. */
	private static UUID nativeUuid(net.minecraft.nbt.Tag value) {
		if (!(value instanceof net.minecraft.nbt.IntArrayTag encoded) || encoded.getAsIntArray().length != 4) {
			return null;
		}
		int[] ints = encoded.getAsIntArray();
		return new UUID(((long) ints[0] << 32) | Integer.toUnsignedLong(ints[1]),
			((long) ints[2] << 32) | Integer.toUnsignedLong(ints[3]));
	}

	/**
	 * Takes the destination's entities out of the level, passengers before their vehicles: an entity that still carries
	 * a passenger is not removed, so this repeats until nothing removable is left.
	 */
	public static void removeDeepestFirst(List<? extends Entity> current) {
		var remaining = new ArrayList<>(current);
		var removed = new HashSet<UUID>();
		while (!remaining.isEmpty()) {
			boolean progress = false;
			for (var iterator = remaining.iterator(); iterator.hasNext(); ) {
				var entity = iterator.next();
				var carried = entity.getPassengers().stream().map(Entity::getUUID)
					.filter(uuid -> !removed.contains(uuid)).toList();
				if (carried.isEmpty()) {
					entity.discard();
					removed.add(entity.getUUID());
					iterator.remove();
					progress = true;
				}
			}
			if (!progress) throw new IllegalStateException("destination entities form a passenger cycle");
		}
	}

	/** Adds every member whose vehicle is not part of this set, then its passengers, until nothing is left. */
	public static void addVehiclesFirst(ServerLevel level, Map<UUID, Loaded> loaded) {
		var pending = new LinkedHashMap<>(loaded);
		var added = new HashMap<UUID, Entity>();
		while (!pending.isEmpty()) {
			boolean progress = false;
			for (var iterator = pending.entrySet().iterator(); iterator.hasNext(); ) {
				var entry = iterator.next();
				var member = entry.getValue();
				if (member.vehicle() != null && !added.containsKey(member.vehicle())) continue;
				var vehicle = member.vehicle() == null ? null : added.get(member.vehicle());
				if (vehicle != null) {
					if (!member.entity().startRiding(vehicle)) {
						throw new IllegalStateException("snapshot passenger refused its vehicle");
					}
				}
				// An entity the level already holds as this very object is one the install put back rather than
				// created: it never left, so there is nothing to add. Adding it would be the second entity with one
				// UUID in the same tick, which the level's own lookup refuses while the removal it has not processed
				// still names that UUID - the duplicate `UUID of added entity already exists` a chain run carries
				// a thousand of.
				if (level.getEntity(member.entity().getUUID()) != member.entity()
					&& !level.addFreshEntity(member.entity())) {
					throw new IllegalStateException("level refused a snapshot entity");
				}
				added.put(entry.getKey(), member.entity());
				iterator.remove();
				progress = true;
			}
			if (!progress) throw new IllegalStateException("snapshot entity group has no vehicle to start from");
		}
	}
}
