package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

/**
 * Streams the {@code entities} root list, per adapter.md. The caller supplies one complete
 * riding/leash group; this class only saves, overlays and sorts it by unsigned UUID.
 */
public final class EntityCapture {
	static final int SITE = 7;
	/** The fluid-state update a created entity has not made: its own site, because it is the restore's need. */
	static final int FLUID_SITE = 11;
	static final int NAVIGATION_SITE = 10;
	static final Comparator<UUID> UNSIGNED_UUID = (left, right) -> {
		int byMost = Long.compareUnsigned(left.getMostSignificantBits(), right.getMostSignificantBits());
		return byMost != 0 ? byMost
			: Long.compareUnsigned(left.getLeastSignificantBits(), right.getLeastSignificantBits());
	};

	private static FieldAccessor firstTick;
	private static FieldAccessor speedModifier;
	private static FieldAccessor fluidInteraction;
	private static FieldAccessor wasTouchingWater;
	private static FieldAccessor navigationPath;
	private static FieldAccessor mobTarget;
	private static FieldAccessor creeperSwell;
	private static FieldAccessor armadilloStateTicks;
	private static FieldAccessor villagerGossipTime;
	private static FieldAccessor creeperOldSwell;
	private static volatile boolean verified;

	private EntityCapture() {
	}

	public static synchronized void verify() throws AdapterAccessor.Mismatch {
		if (verified) return;
		GoalCoverage.verifySelectors();
		BrainCapture.verify();
		NavigationCapture.verify();
		SensingCapture.verify();
		firstTick = AdapterAccessor.field(SITE, Entity.class, "firstTick", boolean.class);
		mobTarget = AdapterAccessor.field(GoalCoverage.SITE, Mob.class, "target", LivingEntity.class);
		creeperSwell = AdapterAccessor.field(SITE, Creeper.class, "swell", int.class);
		armadilloStateTicks = AdapterAccessor.field(SITE, Armadillo.class, "inStateTicks", long.class);
		villagerGossipTime = AdapterAccessor.field(SITE, Villager.class, "lastGossipTime", long.class);
		creeperOldSwell = AdapterAccessor.field(SITE, Creeper.class, "oldSwell", int.class);
		speedModifier = AdapterAccessor.field(NAVIGATION_SITE, PathNavigation.class, "speedModifier", double.class);
		navigationPath = AdapterAccessor.field(NAVIGATION_SITE, PathNavigation.class, "path", Path.class);
		fluidInteraction = AdapterAccessor.field(FLUID_SITE, Entity.class, "fluidInteraction",
			EntityFluidInteraction.class);
		wasTouchingWater = AdapterAccessor.field(FLUID_SITE, Entity.class, "wasTouchingWater", boolean.class);
		verified = true;
	}

	/** Writes the entities and answers how many rows it wrote. */
	public static int capture(Collection<? extends Entity> entities, CanonicalWriter writer) {
		ensureVerified();
		List<Entity> sorted = new ArrayList<>(entities);
		sorted.sort(Comparator.comparing(Entity::getUUID, UNSIGNED_UUID));
		writer.beginList("entities");
		UUID previous = null;
		for (Entity entity : sorted) {
			UUID id = entity.getUUID();
			if (id.equals(previous)) throw new IllegalStateException("duplicate entity UUID");
			writeEntry(writer, id, save(entity));
			previous = id;
		}
		writer.end();
		return sorted.size();
	}

	static void requireServerOwnedRaidBoundary(Raid raid) {
		if (raid != null && !raid.isStopped()) {
			throw new IllegalStateException("villager raid behavior is server-owned");
		}
	}

	static void requireSupportedVillagerAge(boolean baby) {
		if (baby) throw new IllegalStateException("baby villager behavior is server-owned");
	}

	private static void requireEntityBoundary(Entity entity) {
		if (entity instanceof Piglin piglin && (piglin.isBaby() || piglin.getBrain().isActive(Activity.RIDE))) {
			throw new IllegalStateException("piglin riding behavior is server-owned");
		}
		if (entity instanceof Villager villager) {
			requireSupportedVillagerAge(villager.isBaby());
			if (villager.level() instanceof ServerLevel level) {
				requireServerOwnedRaidBoundary(level.getRaidAt(villager.blockPosition()));
			}
		}
	}

	static CompoundTag save(Entity entity) {
		requireEntityBoundary(entity);
		ProblemReporter.Collector problems = new ProblemReporter.Collector();
		TagValueOutput output = TagValueOutput.createWithContext(problems,
			entity.level().registryAccess());
		if (!entity.saveAsPassenger(output)) {
			throw new IllegalStateException("entity not saveable");
		}
		if (!problems.isEmpty()) throw new IllegalStateException("entity save problems");
		CompoundTag data = output.buildResult();
		if (entity instanceof LivingEntity living) {
			// The attribute map is written as the entity type's full set, with this entity's own bases. A living entity
			// materializes an attribute instance when something first reads it, so the map vanilla saves depends on what
			// the entity has done rather than on its state: two copies of one zombie serialize apart because one of them
			// has ticked. Writing the type's whole set makes the capture a function of state, which is what every
			// comparison downstream reads (run 53124710495 refused a chunk for `attributes[minecraft:movement_speed]
			// expected=absent captured={base:0.23}`, the type's own default on the copy the install had created).
			materializeAttributes(data, effectiveAttributes(living.getAttributes()));
			normalizeSavedAttributes(data);
		}
		Entity vehicle = entity.getVehicle();
		writeRelationships(data, entity.getPassengers().stream().map(Entity::getUUID).toList(),
			vehicle == null ? null : vehicle.getUUID(), entity.position());
		writeOverlay(data, captureOverlay(entity));
		if (entity instanceof Mob mob) {
			LivingEntity target = (LivingEntity) mobTarget.get(mob);
			writeMobTarget(data, target == null ? null : target.getUUID());
			writeNavigationSpeed(data, (double) speedModifier.get(mob.getNavigation()));
			writeNavigationPath(data, mob.getNavigation().getPath(), BrainCapture.currentPath(mob.getBrain()));
			data.getCompound("navigation").orElseThrow().put("runtime", NavigationCapture.capture(mob.getNavigation()));
			GoalCoverage.captureSelectors(mob, data);
			data.put("brain_overlay", BrainCapture.capture(mob.getBrain()));
			data.put("sensing", SensingCapture.capture(mob.getSensing(), id -> {
				Entity cached = mob.level().getEntity(id);
				return cached == null ? null : cached.getUUID();
			}));
		}
		if (entity instanceof Armadillo) writeArmadilloStateTicks(data, (long) armadilloStateTicks.get(entity));
		if (entity instanceof Villager) data.putLong("last_gossip_time", (long) villagerGossipTime.get(entity));
		if (entity instanceof Creeper creeper) {
			writeCreeperSwelling(data, new CreeperSwelling((int) creeperOldSwell.get(creeper),
				(int) creeperSwell.get(creeper), creeper.getSwellDir()));
		}
		return data;
	}

	/**
	 * The type's full attribute set with this entity's effective bases, read without materializing an instance.
	 *
	 * <p>{@link AttributeMap#hasAttribute} answers membership from the instances the entity already has and the type's
	 * own supplier, and {@link AttributeMap#getBaseValue} answers the instance's base or the supplier's default, so
	 * neither call creates the instance it reports on. A capture must not change the entity it captures.
	 */
	static Map<String, Double> effectiveAttributes(AttributeMap attributes) {
		var effective = new TreeMap<String, Double>();
		for (var row : attributes()) {
			if (!attributes.hasAttribute(row.holder())) continue;
			effective.put(row.id(), attributes.getBaseValue(row.holder()));
		}
		return effective;
	}

	/** One registry attribute, resolved once: the capture runs per entity, and this is the same list every time. */
	private record RegistryAttribute(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute>
		holder, String id) {
	}

	/**
	 * Every attribute the registry holds, resolved once on first use rather than per entity per capture.
	 *
	 * <p>Not a class-load initializer: this class is loaded by unit tests that never bootstrap the registry, and a
	 * static initializer that touched it would fail the class itself rather than the capture. The registry is frozen by
	 * the time anything is captured, so one resolution is the whole run.
	 */
	private static volatile List<RegistryAttribute> attributes;

	private static List<RegistryAttribute> attributes() {
		var known = attributes;
		if (known == null) {
			known = BuiltInRegistries.ATTRIBUTE.stream()
				.map(attribute -> new RegistryAttribute(BuiltInRegistries.ATTRIBUTE.wrapAsHolder(attribute),
					BuiltInRegistries.ATTRIBUTE.getKey(attribute).toString()))
				.toList();
			attributes = known;
		}
		return known;
	}

	/**
	 * Write the attribute map as the full set, each row with this entity's own base and its own modifiers.
	 *
	 * <p>Pure in its two arguments, so the rule is testable without a level: a saved compound and the effective set a
	 * type gives an entity produce the canonical map. A row the entity states keeps its base; an attribute it never read
	 * takes the type's default, which is the value it would have had if read. The output is sorted by id and applying
	 * this twice changes nothing, so two copies of one entity that differ only in which attributes they have read
	 * canonicalize equal - which is the whole point.
	 *
	 * <p>A saved list that names the same attribute twice collapses to the last row before anything is written. A live
	 * entity cannot produce that: {@code pack} emits one row per instance and the instances are keyed by attribute, so
	 * the collapse is a convenience rather than a check.
	 *
	 * <p>A row the type does not declare is dropped. It cannot round-trip in a single build: the install recreates the
	 * member from these bytes, the recapture writes only declared rows, and the byte comparison would then refuse the
	 * chunk for a row the install had dropped silently. Dropping it here makes that a property of the capture instead of
	 * a refusal later, and the type's own supplier is the only thing that can say an attribute applies to a mob.
	 *
	 * <p>What is canonical is the row <em>set</em>, not the order inside a row: vanilla's {@code pack} writes an
	 * attribute's modifiers in the order the map holds them, and this keeps that order as it stands, which
	 * {@code docs/adapter.md} requires. Two copies of one entity that added the same modifiers in different orders
	 * therefore still differ, which is the accepted risk the adapter doc names.
	 */
	static void materializeAttributes(CompoundTag data, Map<String, Double> effective) {
		var saved = new TreeMap<String, CompoundTag>();
		Tag raw = data.get("attributes");
		if (raw instanceof ListTag rows) {
			for (Tag row : rows) {
				if (!(row instanceof CompoundTag attribute) || !(attribute.get("id") instanceof StringTag id)) {
					throw new IllegalStateException("invalid saved attribute");
				}
				saved.put(id.value(), attribute);
			}
		} else if (raw != null) {
			throw new IllegalStateException("invalid saved attributes");
		}
		var full = new ListTag();
		for (var entry : new TreeMap<>(effective).entrySet()) {
			var attribute = new CompoundTag();
			attribute.putString("id", entry.getKey());
			var row = saved.remove(entry.getKey());
			attribute.putDouble("base", row != null && row.get("base") instanceof NumericTag base
				? base.doubleValue() : entry.getValue());
			if (row != null && row.get("modifiers") instanceof ListTag modifiers && !modifiers.isEmpty()) {
				attribute.put("modifiers", modifiers.copy());
			}
			full.add(attribute);
		}
		data.put("attributes", full);
	}

	/**
	 * Give a created entity the fluid state its own first tick would compute - the state, and nothing else a tick would
	 * do with it.
	 *
	 * <p>A zombie's drowning tracker is the case this exists for: it counts the ticks a zombie's eye has spent in water,
	 * saves that count, and writes its not-afflicted value whenever the eye is not in water - so an entity that has not
	 * computed its fluid state saves the count as absent. An entity created into water has not computed it, because that
	 * is work its own first tick does, and the count the snapshot carried is lost - the install then refuses a correct
	 * chunk for {@code InWaterTime expected=0 captured=-1} (run 53158621130).
	 *
	 * <p>Only the state. {@code Entity.updateFluidInteraction} computes it and then does three things a tick does with
	 * it, all of which a created entity must not do: it plays a splash effect and spawns its particle burst, which draws
	 * from the entity's own {@code RandomSource}; it pushes the entity along the fluid's current when
	 * {@code isPushedByFluid()}; and it resets the fall distance. Creation is not a tick, so a copy that performed them
	 * arrived at the comparison with a moved random stream and a moved velocity - a glow squid refused for
	 * {@code random.seed} after exactly the 112 draws of its splash burst, and a falling block for {@code Motion} pushed
	 * one step by the water it fell through. The state itself is the interaction's own update plus the flag
	 * {@code isInWater} answers from, which is what this sets.
	 */
	public static void refreshFluidState(Entity entity) {
		ensureVerified();
		var interaction = (EntityFluidInteraction) fluidInteraction.get(entity);
		interaction.update(entity, !entity.isPushedByFluid());
		wasTouchingWater.set(entity, interaction.isInFluid(FluidTags.WATER));
		entity.updateSwimming();
	}

	static void normalizeSavedAttributes(CompoundTag data) {
		Tag raw = data.get("attributes");
		if (raw == null) return;
		if (!(raw instanceof ListTag attributes)) throw new IllegalStateException("invalid saved attributes");
		var byId = new TreeMap<String, CompoundTag>();
		for (Tag value : attributes) {
			if (!(value instanceof CompoundTag attribute) || !(attribute.get("id") instanceof StringTag id)) {
				throw new IllegalStateException("invalid saved attribute");
			}
			Identifier key = Identifier.tryParse(id.value());
			if (key == null || !key.toString().equals(id.value()) || byId.putIfAbsent(id.value(), attribute) != null) {
				throw new IllegalStateException("invalid or duplicate saved attribute ID");
			}
		}
		if (attributes.size() > 1) {
			var ordered = new ListTag();
			byId.values().forEach(ordered::add);
			data.put("attributes", ordered);
		}
	}

	@SuppressWarnings("removal") // DoubleTag.valueOf folds negative zero.
	static void writeRelationships(CompoundTag data, List<UUID> passengers, UUID vehicle, Vec3 position) {
		data.remove("Passengers");
		if (!passengers.isEmpty()) {
			ListTag references = new ListTag();
			for (UUID passenger : passengers) references.add(uuidTag(passenger));
			data.put("passengers", references);
		}
		if (vehicle != null) {
			data.put("vehicle", uuidTag(vehicle));
			// Vanilla saves a rider's X/Z at the vehicle's position.
			ListTag coordinates = new ListTag();
			coordinates.add(new DoubleTag(position.x));
			coordinates.add(new DoubleTag(position.y));
			coordinates.add(new DoubleTag(position.z));
			data.put("Pos", coordinates);
		}
	}

	static ByteArrayTag uuidTag(UUID id) {
		return new ByteArrayTag(ByteBuffer.allocate(16)
			.putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits()).array());
	}

	static void writeArmadilloStateTicks(CompoundTag data, long ticks) {
		data.putLong("armadillo_state_ticks", ticks);
	}

	static long readGossipTime(CompoundTag data) {
		if (data.get("last_gossip_time") instanceof LongTag ticks) return ticks.value();
		throw missing("last_gossip_time");
	}

	static long readArmadilloStateTicks(CompoundTag data) {
		if (data.get("armadillo_state_ticks") instanceof LongTag ticks) return ticks.value();
		throw missing("armadillo_state_ticks");
	}

	record CreeperSwelling(int previous, int current, int direction) {}

	static void writeCreeperSwelling(CompoundTag data, CreeperSwelling state) {
		CompoundTag swelling = new CompoundTag();
		swelling.putInt("previous", state.previous());
		swelling.putInt("current", state.current());
		swelling.putInt("direction", state.direction());
		data.put("creeper_swelling", swelling);
	}

	static CreeperSwelling readCreeperSwelling(CompoundTag data) {
		CompoundTag swelling = data.getCompound("creeper_swelling").orElseThrow(() -> missing("creeper_swelling"));
		if (swelling.size() != 3 || !(swelling.get("previous") instanceof IntTag previous)
			|| !(swelling.get("current") instanceof IntTag current)
			|| !(swelling.get("direction") instanceof IntTag direction)) throw missing("creeper_swelling");
		return new CreeperSwelling(previous.value(), current.value(), direction.value());
	}

	static void writeMobTarget(CompoundTag data, UUID target) {
		if (target == null) data.remove("target");
		else data.put("target", uuidTag(target));
	}

	static LivingEntity resolveMobTarget(CompoundTag data, Function<UUID, ? extends Entity> lookup) {
		return resolveMobTarget(data, lookup, id -> false);
	}

	/**
	 * The mob's saved target, with the references the snapshot never carried left out.
	 *
	 * <p>{@code notCarried} answers whether an identity the lookup cannot resolve is one this snapshot could not carry
	 * at all - a target outside the unit, a player the destination does not hold. Such a reference is not restored and
	 * the mob comes back without a target, which its own AI re-acquires; a reference that should have been there still
	 * refuses.
	 */
	static LivingEntity resolveMobTarget(CompoundTag data, Function<UUID, ? extends Entity> lookup,
			java.util.function.Predicate<UUID> notCarried) {
		return resolveTarget(data.get("target"), lookup, notCarried);
	}

	static LivingEntity resolveTarget(Tag value, Function<UUID, ? extends Entity> lookup) {
		return resolveTarget(value, lookup, id -> false);
	}

	static LivingEntity resolveTarget(Tag value, Function<UUID, ? extends Entity> lookup,
			java.util.function.Predicate<UUID> notCarried) {
		if (value == null) return null;
		var resolved = resolveEntityReference(value, lookup, notCarried);
		if (resolved == null) return null;
		if (resolved instanceof LivingEntity target) return target;
		throw new IllegalStateException("target is not a living entity");
	}

	/**
	 * A saved reference this restore could not resolve, named by the identity it asked for.
	 *
	 * <p>The identity is carried rather than only written into the message: the caller is the only place that knows
	 * what the lookup was made of, so it is the place that can say which kind of missing target this is.
	 */
	static final class UnresolvedTarget extends IllegalStateException {
		private final UUID identity;

		UnresolvedTarget(UUID identity) {
			super("unresolved mob target UUID " + identity);
			this.identity = identity;
		}

		UUID identity() {
			return identity;
		}
	}

	static UUID readUuid(Tag value) {
		if (!(value instanceof ByteArrayTag encoded) || encoded.getAsByteArray().length != 16) {
			throw new IllegalStateException("invalid mob target UUID");
		}
		ByteBuffer bytes = ByteBuffer.wrap(encoded.getAsByteArray());
		return new UUID(bytes.getLong(), bytes.getLong());
	}

	static Entity resolveEntityReference(Tag value, Function<UUID, ? extends Entity> lookup) {
		return resolveEntityReference(value, lookup, id -> false);
	}

	/**
	 * One saved reference, or null when the identity is one this snapshot never carried.
	 *
	 * <p>The null answer is only for an identity the caller's own rule names as not carried; every other unresolved
	 * reference still refuses, so a target that should have been staged is never silently dropped.
	 */
	static Entity resolveEntityReference(Tag value, Function<UUID, ? extends Entity> lookup,
			java.util.function.Predicate<UUID> notCarried) {
		UUID id = readUuid(value);
		Entity target = lookup.apply(id);
		if (target == null || !id.equals(target.getUUID())) {
			if (target == null && notCarried.test(id)) return null;
			throw new UnresolvedTarget(id);
		}
		return target;
	}

	@SuppressWarnings("removal") // DoubleTag.valueOf folds negative zero.
	static void writeNavigationSpeed(CompoundTag data, double speed) {
		CompoundTag navigation = new CompoundTag();
		navigation.put("speed_modifier", new DoubleTag(speed));
		data.put("navigation", navigation);
	}

	static double readNavigationSpeed(CompoundTag data) {
		CompoundTag navigation = data.getCompound("navigation")
			.orElseThrow(() -> missing("navigation"));
		if (navigation.get("speed_modifier") instanceof DoubleTag speed) return speed.value();
		throw missing("navigation.speed_modifier");
	}

	static void writeNavigationPath(CompoundTag data, Path path, Path brainPath) {
		if (path == null) return;
		CompoundTag navigation = data.getCompound("navigation").orElseThrow(() -> missing("navigation"));
		if (path == brainPath) navigation.putBoolean("uses_brain_path", true);
		else navigation.put("path", PathCapture.capture(path));
	}

	static Path readNavigationPath(CompoundTag data, Path brainPath) {
		CompoundTag navigation = data.getCompound("navigation").orElseThrow(() -> missing("navigation"));
		Tag path = navigation.get("path");
		Tag shared = navigation.get("uses_brain_path");
		if (shared != null) {
			if (!ByteTag.valueOf(true).equals(shared) || path != null || brainPath == null) {
				throw missing("navigation.uses_brain_path");
			}
			return brainPath;
		}
		return path == null ? null : PathCapture.read(path);
	}

	static void writeEntry(CanonicalWriter writer, UUID uuid, CompoundTag data) {
		writer.addCompound();
		writer.putUuid("uuid", uuid);
		CanonicalNbt.put("data", data, writer);
		writer.end();
	}

	@SuppressWarnings("removal") // FloatTag.valueOf folds negative zero.
	static void writeOverlay(CompoundTag data, Overlay overlay) {
		data.putInt("tick_count", overlay.tickCount());
		data.put("x_rot_o", new FloatTag(overlay.xRotO()));
		data.put("y_rot_o", new FloatTag(overlay.yRotO()));
		data.put("move_dist", new FloatTag(overlay.moveDist()));
		data.putBoolean("horizontal_collision", overlay.horizontalCollision());
		data.putBoolean("vertical_collision", overlay.verticalCollision());
		data.putBoolean("vertical_collision_below", overlay.verticalCollisionBelow());
		data.putBoolean("minor_horizontal_collision", overlay.minorHorizontalCollision());
		data.putBoolean("first_tick", overlay.firstTick());
		CompoundTag random = new CompoundTag();
		overlay.random().writeTo(random);
		data.put("random", random);
	}

	static Overlay readOverlay(CompoundTag data) {
		if (!(data.get("tick_count") instanceof IntTag tickCount)) throw missing("tick_count");
		return new Overlay(tickCount.value(),
			readFloat(data, "x_rot_o"), readFloat(data, "y_rot_o"), readFloat(data, "move_dist"),
			readFlag(data, "horizontal_collision"), readFlag(data, "vertical_collision"),
			readFlag(data, "vertical_collision_below"), readFlag(data, "minor_horizontal_collision"),
			readFlag(data, "first_tick"),
			RngCapture.State.read(data.getCompound("random").orElseThrow(() -> missing("random"))));
	}

	private static float readFloat(CompoundTag data, String key) {
		if (data.get(key) instanceof FloatTag value) return value.value();
		throw missing(key);
	}

	private static boolean readFlag(CompoundTag data, String key) {
		if (data.get(key) instanceof ByteTag value && (value.value() == 0 || value.value() == 1)) {
			return value.value() == 1;
		}
		throw missing(key);
	}

	static Vec2 readSavedRotation(CompoundTag data) {
		if (!(data.get("Rotation") instanceof ListTag rotation) || rotation.size() != 2
			|| !(rotation.get(0) instanceof FloatTag yaw) || !Float.isFinite(yaw.value())
			|| !(rotation.get(1) instanceof FloatTag pitch) || !Float.isFinite(pitch.value())
			|| pitch.value() < -90.0F || pitch.value() > 90.0F) throw missing("Rotation");
		return new Vec2(yaw.value(), pitch.value());
	}

	static void restoreOverlay(CompoundTag data, Entity entity, Function<UUID, ? extends Entity> lookup) {
		restoreOverlay(data, entity, lookup, id -> false);
	}

	/**
	 * Applies the saved overlay, leaving out the references {@code notCarried} names.
	 *
	 * <p>Only the mob's own target can be left out this way: every other reference in the overlay either tolerates a
	 * missing entity already (the sensing cache) or is a link this restore must be able to resolve.
	 */
	static void restoreOverlay(CompoundTag data, Entity entity, Function<UUID, ? extends Entity> lookup,
			java.util.function.Predicate<UUID> notCarried) {
		ensureVerified();
		requireEntityBoundary(entity);
		Overlay overlay = readOverlay(data);
		Vec2 rotation = readSavedRotation(data);
		PathNavigation navigation = entity instanceof Mob mob ? mob.getNavigation() : null;
		double speed = navigation == null ? 0.0 : readNavigationSpeed(data);
		Runnable restoreSelectors = entity instanceof Mob mob ? GoalCoverage.prepareSelectors(mob, data, lookup) : null;
		BrainCapture.Prepared restoreBrain = entity instanceof Mob mob ? BrainCapture.prepare(mob.getBrain(),
			data.getCompound("brain_overlay").orElseThrow(() -> missing("brain_overlay")), lookup, mob) : null;
		Path restoredPath = restoreBrain == null ? null : readNavigationPath(data, restoreBrain.path());
		var restoreNavigation = navigation == null ? null : NavigationCapture.prepare(data.getCompound("navigation")
			.flatMap(snapshot -> snapshot.getCompound("runtime")).orElseThrow(() -> missing("navigation.runtime")),
			navigation.getClass());
		Runnable restoreSensing = entity instanceof Mob mob ? SensingCapture.prepare(mob.getSensing(),
			data.getCompound("sensing").orElseThrow(() -> missing("sensing")), id -> {
				Entity cached = lookup.apply(id);
				if (cached == null) return OptionalInt.empty();
				if (!id.equals(cached.getUUID())) throw missing("sensing UUID");
				return OptionalInt.of(cached.getId());
			}) : null;
		LivingEntity target = entity instanceof Mob ? resolveMobTarget(data, lookup, notCarried) : null;
		CreeperSwelling swelling = entity instanceof Creeper ? readCreeperSwelling(data) : null;
		long curlTicks = entity instanceof Armadillo ? readArmadilloStateTicks(data) : 0L;
		long gossipTime = entity instanceof Villager ? readGossipTime(data) : 0L;
		RngCapture.restore(entity.getRandom(), overlay.random());
		// Entity.load invokes setRot, which reduces the saved yaw modulo 360.
		entity.setYRot(rotation.x);
		entity.setXRot(rotation.y);
		entity.tickCount = overlay.tickCount();
		entity.xRotO = overlay.xRotO();
		entity.yRotO = overlay.yRotO();
		entity.moveDist = overlay.moveDist();
		entity.horizontalCollision = overlay.horizontalCollision();
		entity.verticalCollision = overlay.verticalCollision();
		entity.verticalCollisionBelow = overlay.verticalCollisionBelow();
		entity.minorHorizontalCollision = overlay.minorHorizontalCollision();
		firstTick.set(entity, overlay.firstTick());
		if (restoreSelectors != null) {
			mobTarget.set(entity, target);
			restoreSelectors.run();
			restoreBrain.run();
			restoreSensing.run();
			navigation.setSpeedModifier(speed);
			navigationPath.set(navigation, restoredPath);
			restoreNavigation.accept(navigation);
		}
		if (entity instanceof Armadillo) armadilloStateTicks.set(entity, curlTicks);
		if (entity instanceof Villager) villagerGossipTime.set(entity, gossipTime);
		if (entity instanceof Creeper creeper) {
			creeperOldSwell.set(creeper, swelling.previous());
			creeperSwell.set(creeper, swelling.current());
			creeper.setSwellDir(swelling.direction());
		}
	}

	private static Overlay captureOverlay(Entity entity) {
		RngCapture.State random = RngCapture.capture(entity.getRandom())
			.orElseThrow(() -> new IllegalStateException("unknown entity random"));
		return new Overlay(entity.tickCount, entity.xRotO, entity.yRotO, entity.moveDist,
			entity.horizontalCollision, entity.verticalCollision, entity.verticalCollisionBelow,
			entity.minorHorizontalCollision, (boolean) firstTick.get(entity), random);
	}

	private static IllegalStateException missing(String field) {
		return new IllegalStateException("missing entity overlay " + field);
	}

	private static void ensureVerified() {
		if (verified) return;
		AdapterAccessor.requireVerified(EntityCapture::verify);
	}

	record Overlay(int tickCount, float xRotO, float yRotO, float moveDist,
				   boolean horizontalCollision, boolean verticalCollision,
				   boolean verticalCollisionBelow, boolean minorHorizontalCollision,
				   boolean firstTick, RngCapture.State random) {
	}
}
