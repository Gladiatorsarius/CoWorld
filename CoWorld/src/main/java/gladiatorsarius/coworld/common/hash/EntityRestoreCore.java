package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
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
		return create(level, member, typeId, data, uuid -> null);
	}

	/**
	 * The same restore, with the identities a member's saved state names resolved through {@code targets}.
	 *
	 * <p>A mob's target, its attack memory, its look target and the entities in its visibility memory are pointers to
	 * other entities, and the adapter's rule is that they are resolved against the members staged in this attempt and
	 * the destination entities that are staying - never a copy this install is about to remove - and that a missing
	 * one declines the install (docs/adapter.md). The caller is the only place that knows which entities those are.
	 */
	public static Optional<Entity> create(ServerLevel level, UUID member, Identifier typeId, CompoundTag data,
			java.util.function.Function<UUID, ? extends Entity> targets) {
		return create(level, member, typeId, data, targets, id -> false);
	}

	/** One entity, with the references {@code notCarried} names left out of its overlay. */
	public static Optional<Entity> create(ServerLevel level, UUID member, Identifier typeId, CompoundTag data,
			java.util.function.Function<UUID, ? extends Entity> targets,
			java.util.function.Predicate<UUID> notCarried) {
		Objects.requireNonNull(targets, "targets");
		Objects.requireNonNull(notCarried, "notCarried");
		var staged = stage(level, member, typeId, data);
		staged.ifPresent(entity -> applyOverlay(data, entity, targets, notCarried));
		return staged;
	}

	/**
	 * Creates one entity from its saved data and proves it is the entity the data names, without applying the overlay.
	 *
	 * <p>A restore that carries more than one member stages all of them first and applies the overlays afterwards, so a
	 * saved reference resolves against the whole attempt: a mob targeting a member created after it, or two mobs that
	 * target each other, are ordinary cases and neither may decline for the order they happened to be created in.
	 */
	public static Optional<Entity> stage(ServerLevel level, UUID member, Identifier typeId, CompoundTag data) {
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
		return Optional.of(entity);
	}

	/**
	 * Applies a staged entity's saved overlay, resolving the identities it names through {@code targets}, and computes
	 * the fluid state its first tick would.
	 *
	 * <p>The fluid state is what the entity's surroundings say, not what a freshly constructed one assumes: a mob
	 * created into water has not computed it, so state saved from that computation reads as absent (a zombie's drowning
	 * count is saved as -1 whenever its eye is not in water), and the install refuses the chunk for a field it lost
	 * itself.
	 */
	public static void applyOverlay(CompoundTag data, Entity entity,
			java.util.function.Function<UUID, ? extends Entity> targets) {
		applyOverlay(data, entity, targets, id -> false);
	}

	/**
	 * Applies a staged entity's saved overlay, leaving out the references {@code notCarried} names - the ones this
	 * snapshot never carried - and computing the fluid state its first tick would.
	 */
	public static void applyOverlay(CompoundTag data, Entity entity,
			java.util.function.Function<UUID, ? extends Entity> targets,
			java.util.function.Predicate<UUID> notCarried) {
		Objects.requireNonNull(data, "data");
		Objects.requireNonNull(entity, "entity");
		Objects.requireNonNull(targets, "targets");
		Objects.requireNonNull(notCarried, "notCarried");
		EntityCapture.restoreOverlay(data, entity, targets, notCarried);
		EntityCapture.refreshFluidState(entity);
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

	/**
	 * Makes the level's entity manager agree with the status the chunk reports, before anything is added there.
	 *
	 * <p>A chunk reports its full status from its holder the moment the promotion runs, while the manager that decides
	 * whether an added entity becomes findable learns the same status from a notification the promotion only queues on
	 * a later task, and drops it when another promotion or a demotion supersedes it. An entity added inside that window
	 * goes into a section created from the manager's older visibility: the level holds it, the chunk is entity ticking,
	 * and {@code level.getEntity} cannot find it. This applies the status the chunk reports now, through the manager's
	 * own entry point for it, so an add that follows is tracked the way the chunk already says it should be.
	 *
	 * <p>The engine's own queued notification for the same chunk then finds nothing to change: applying a status a
	 * section already has reports the same previous status, so no entity is tracked or untracked twice, and a
	 * notification that carries a lower status than the chunk reports only ends ticking, never tracking.
	 */
	public static void reconcileVisibility(ServerLevel level, net.minecraft.world.level.ChunkPos position) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(position, "position");
		if (!(level instanceof ChunkVisibilityReconcile manager)) return;
		var chunk = level.getChunkSource().getChunkNow(position.x(), position.z());
		// A column this level does not hold resident is not an install destination, and asking for it would load it.
		if (chunk == null) return;
		// The two counts are walks of the chunk's whole tracked set, and this runs once per installed chunk, so they
		// are taken only when the line below will be written: CoWorldLog.debug evaluates its arguments eagerly, and
		// debug is off at the default log level.
		if (!CoWorldLog.isDebugEnabled()) {
			manager.coworld$reconcileChunkVisibility(position, chunk.getFullStatus());
			return;
		}
		var before = trackedCount(level, position);
		manager.coworld$reconcileChunkVisibility(position, chunk.getFullStatus());
		// The count is the point of the line: a chunk whose tracked set grows here was holding entities the level's
		// own lookup could not reach, which is the state the reconcile exists for, and it is what makes a caller that
		// scanned the chunk before this call read fewer entities than the chunk holds.
		CoWorldLog.debug("[install] visibility reconciled chunk={} status={} tracked before={} after={}",
			position.x() + "," + position.z(), chunk.getFullStatus(), before, trackedCount(level, position));
	}

	/** One member as a log line names it: identity, type and where it stands. */
	private static String identity(Entity entity) {
		return entity.getUUID() + " " + BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
			+ " at " + entity.chunkPosition().x() + "," + entity.chunkPosition().z();
	}

	/** The entities the level tracks in one chunk now: what every reader of the chunk's entity set sees. */
	private static int trackedCount(ServerLevel level, net.minecraft.world.level.ChunkPos position) {
		return level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
			entity -> !entity.isRemoved() && entity.chunkPosition().equals(position)).size();
	}

	/**
	 * The members the level does not hold in its own lookup, as "uuid type", after they were added.
	 *
	 * <p>{@code level.getEntity} reads the manager's tracked set and nothing else, so an empty answer for an entity
	 * that was just added is the one signal that the add did not land where the level looks: the entity is in the
	 * chunk's entity section and is not findable. That is a failed install, not a member that is merely late, and it is
	 * named with its identity so the refusal says which one.
	 */
	public static List<String> untracked(ServerLevel level, List<? extends Entity> added) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(added, "added");
		var missing = new ArrayList<String>(0);
		for (var entity : added) {
			if (level.getEntity(entity.getUUID()) == entity) continue;
			missing.add(entity.getUUID() + " " + BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
		}
		return List.copyOf(missing);
	}

	/**
	 * The members an add put in the level where the level's own lookup cannot find them, named by identity.
	 *
	 * <p>A failure rather than a deferral: a later attempt adds the same members the same way, and the chunk that was
	 * half-replaced has to be reclaimed instead of ticked, so the caller is told which members and how many.
	 */
	public static final class Untracked extends IllegalStateException {
		Untracked(List<String> members, int added) {
			super("the level did not take " + members.size() + " of " + added + " entities into its lookup: " + members);
		}
	}

	/**
	 * The level knows this identity and refuses to hold a second copy of it, while its own lookup cannot find the copy
	 * it already knows: the copy is registered somewhere no reader and no removal reaches, which is what a chunk's
	 * entity manager does between an entity moving and the move being registered. Nothing was added - the refusal is
	 * the level's own identity guard - so this is not a duplicate, it is a member that cannot be installed yet.
	 *
	 * <p>It is retryable rather than terminal: the manager registers a move on a later tick than the one that made it,
	 * so a later attempt at a later state can find the copy where the lookup can see it and relocate it.
	 */
	public static final class IdentityUnreachable extends IllegalStateException {
		private final java.util.UUID identity;

		public IdentityUnreachable(java.util.UUID identity, String detail) {
			super("level refused a snapshot entity " + detail + " known but not findable");
			this.identity = identity;
		}

		/** The identity whose copy the level knows but cannot find. */
		public java.util.UUID identity() {
			return identity;
		}
	}

	/** Adds every member whose vehicle is not part of this set, then its passengers, until nothing is left. */
	public static void addVehiclesFirst(ServerLevel level, Map<UUID, Loaded> loaded) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(loaded, "loaded");
		var pending = new LinkedHashMap<>(loaded);
		var added = new HashMap<UUID, Entity>();
		var reconciled = new HashSet<Long>();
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
				// Once per chunk, before its first member is added: the manager has to agree with the status the chunk
				// already reports, or the add lands in a section it does not treat as accessible and the level holds
				// the member where its own lookup cannot find it.
				if (reconciled.add(member.entity().chunkPosition().pack())) {
					reconcileVisibility(level, member.entity().chunkPosition());
				}
				if (!level.addFreshEntity(member.entity())) {
					// The level refuses an identity it already knows. Whether its own lookup can find that identity
					// decides what the refusal is: not findable means the identity is registered somewhere no reader
					// and no removal reaches, which is the one case named as its own refusal.
					var known = level.getEntity(member.entity().getUUID());
					if (known == null) {
						throw new IdentityUnreachable(member.entity().getUUID(), identity(member.entity()));
					}
					throw new IllegalStateException("level refused a snapshot entity " + identity(member.entity())
						+ " findable as " + known.chunkPosition());
				}
				// An add the level accepts but its own identity lookup cannot find is the anomaly this path can produce
				// and nothing else reports: the chunk holds the member, the chunk reports entity ticking, and
				// `level.getEntity` answers null - which is what a caller reads as "the member is gone". Only that case is
				// loud: the line for a normal add would be one per member per install.
				if (level.getEntity(member.entity().getUUID()) != member.entity()) {
					CoWorldLog.info("[install] entity added but not findable uuid={} type={} chunk={} loaded={}",
						member.entity().getUUID(), BuiltInRegistries.ENTITY_TYPE.getKey(member.entity().getType()),
						member.entity().chunkPosition().x() + "," + member.entity().chunkPosition().z(),
						level.areEntitiesLoaded(member.entity().chunkPosition().pack()));
				}
				added.put(entry.getKey(), member.entity());
				iterator.remove();
				progress = true;
			}
			if (!progress) throw new IllegalStateException("snapshot entity group has no vehicle to start from");
		}
		// Every member is in the level now, and a member the level cannot find is a member that is not installed: the
		// check is what turns a silent half-install into a named failure, for both the chunk install and the group
		// install that share this method.
		var untracked = untracked(level, List.copyOf(added.values()));
		if (!untracked.isEmpty()) {
			throw new Untracked(untracked, added.size());
		}
	}
}
