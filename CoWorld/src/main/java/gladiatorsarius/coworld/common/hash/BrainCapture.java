package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_COOLING_DOWN;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.LOOK_TARGET;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.NEAREST_REPELLENT;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.SECONDARY_JOB_SITE;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.VISIBLE_ADULT_HOGLIN_COUNT;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.VISIBLE_ADULT_PIGLIN_COUNT;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET;

final class BrainCapture {
	private static FieldAccessor schedule;
	private static FieldAccessor sensors;
	private static FieldAccessor countdown;
	private static FieldAccessor trackEyeHeight;
	private static FieldAccessor targetEyeHeight;

	private static final String ATTACK_COOLDOWN = "attack_cooling_down";
	private static final String CANT_REACH_SINCE = "cant_reach_walk_target_since";
	private static final String LOOK = "look_target";
	private static final String WALK = "walk_target";
	private static final String PATH_MEMORY = "path";
	private static final String ATTACK = "attack_target";
	private static final String MOVEMENT = "move_to_target_sink";
	private static final String TIMED = "timed_behaviors";
	private static final String ENTITY_MEMORIES = "entity_memories";
	private static final String VISIBILITY = "visible_mobs";
	private static final String HOGLIN_COUNT = "visible_adult_hoglin_count";
	private static final String PIGLIN_COUNT = "visible_adult_piglin_count";
	private static final String REPELLENT = "nearest_repellent";
	private static final String SECONDARY_JOBS = "secondary_job_site";
	private static final Set<String> OPTIONAL_FIELDS = Set.of(ATTACK_COOLDOWN, CANT_REACH_SINCE,
		LOOK, WALK, PATH_MEMORY, ATTACK, MOVEMENT, TIMED, ENTITY_MEMORIES, VISIBILITY, HOGLIN_COUNT, PIGLIN_COUNT, REPELLENT, SECONDARY_JOBS);

	record Prepared(Path path, Runnable apply) implements Runnable {
		@Override
		public void run() {
			apply.run();
		}
	}

	private record LiveMemories(CompoundTag data, CompoundTag entityMemories) implements Brain.Visitor {
		@Override
		public <T> void acceptEmpty(MemoryModuleType<T> type) {
		}

		@Override
		public <T> void accept(MemoryModuleType<T> type, T value) {
			accept(type, value, Long.MAX_VALUE);
		}

		@Override
		public <T> void accept(MemoryModuleType<T> type, T value, long timeToLive) {
			if (type == ATTACK_COOLING_DOWN) {
				write(ATTACK_COOLDOWN, ByteTag.valueOf((boolean) value), timeToLive);
			} else if (type == CANT_REACH_WALK_TARGET_SINCE) {
				write(CANT_REACH_SINCE, LongTag.valueOf((long) value), timeToLive);
			} else if (type == LOOK_TARGET) {
				write(LOOK, captureTarget((PositionTracker) value), timeToLive);
			} else if (type == WALK_TARGET) {
				WalkTarget walk = (WalkTarget) value;
				write(WALK, captureWalkTarget(walk), timeToLive);
			} else if (type == ATTACK_TARGET) {
				write(ATTACK, EntityCapture.uuidTag(((LivingEntity) value).getUUID()), timeToLive);
			} else if (type == PATH) {
				write(PATH_MEMORY, PathCapture.capture((Path) value), timeToLive);
			} else if (type == NEAREST_VISIBLE_LIVING_ENTITIES) {
				write(VISIBILITY, VisibilityMemoryCapture.capture((NearestVisibleLivingEntities) value), timeToLive);
			} else if (type == VISIBLE_ADULT_HOGLIN_COUNT) {
				write(HOGLIN_COUNT, IntTag.valueOf((int) value), timeToLive);
			} else if (type == VISIBLE_ADULT_PIGLIN_COUNT) {
				write(PIGLIN_COUNT, IntTag.valueOf((int) value), timeToLive);
			} else if (type == NEAREST_REPELLENT) {
				write(REPELLENT, writeBlockPosition((BlockPos) value), timeToLive);
			} else if (type == SECONDARY_JOB_SITE) {
				var positions = new ListTag();
				for (Object item : (List<?>) value) {
					GlobalPos position = (GlobalPos) item;
					var encoded = new CompoundTag();
					encoded.putString("dimension", position.dimension().identifier().toString());
					encoded.put("position", writeBlockPosition(position.pos()));
					positions.add(encoded);
				}
				write(SECONDARY_JOBS, positions, timeToLive);
			} else if (!type.canSerialize() && !EntityMemoryCapture.capture(entityMemories, type, value, timeToLive)) {
				throw new IllegalStateException("unmapped live brain memory");
			}
		}

		private void write(String key, Tag value, long timeToLive) {
			CompoundTag entry = new CompoundTag();
			entry.put("value", value);
			entry.putLong("ttl", timeToLive);
			data.put(key, entry);
		}
	}

	private BrainCapture() {
	}

	static void verifySites() throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		MovementBehaviorCapture.verifySites();
		TimedBehaviorCapture.verifySites();
		trackEyeHeight = AdapterAccessor.field(site, EntityTracker.class, "trackEyeHeight", boolean.class);
		targetEyeHeight = AdapterAccessor.field(site, EntityTracker.class, "targetEyeHeight", boolean.class);
		schedule = AdapterAccessor.field(site, Brain.class, "lastScheduleUpdate", long.class);
		sensors = AdapterAccessor.field(site, Brain.class, "sensors", Map.class);
		countdown = AdapterAccessor.field(site, Sensor.class, "timeToTick", long.class);
	}

	static CompoundTag capture(Brain<?> brain) {

		CompoundTag data = new CompoundTag();
		CompoundTag entityMemories = new CompoundTag();
		brain.forEach(new LiveMemories(data, entityMemories));
		if (!entityMemories.isEmpty()) data.put(ENTITY_MEMORIES, entityMemories);
		CompoundTag movement = MovementBehaviorCapture.capture(brain, currentPath(brain));
		if (movement != null) data.put(MOVEMENT, movement);
		ListTag timed = TimedBehaviorCapture.capture(brain);
		if (!timed.isEmpty()) data.put(TIMED, timed);
		ListTag activities = new ListTag();
		brain.getActiveActivities().stream().map(BuiltInRegistries.ACTIVITY::getKey)
			.map(BrainCapture::requiredKey).sorted().map(StringTag::valueOf).forEach(activities::add);
		data.put("active_activities", activities);
		data.putLong("last_schedule_update", (long) schedule.get(brain));

		CompoundTag timings = new CompoundTag();
		sensors(brain).forEach((type, sensor) -> {
			CompoundTag state = new CompoundTag();
			state.putLong("time_to_tick", (long) countdown.get(sensor));
			timings.put(sensorKey(type), state);
		});
		data.put("sensors", timings);
		return data;
	}

	static Path currentPath(Brain<?> brain) {
		return brain.checkMemory(PATH, MemoryStatus.REGISTERED) ? brain.getMemory(PATH).orElse(null) : null;
	}

	static Prepared prepare(Brain<?> brain, CompoundTag data, Function<UUID, ? extends Entity> lookup) {
		return prepare(brain, data, lookup, null);
	}

	static Prepared prepare(Brain<?> brain, CompoundTag data, Function<UUID, ? extends Entity> lookup, LivingEntity owner) {
		int memoryCount = 0;
		for (String key : OPTIONAL_FIELDS) {
			if (data.contains(key)) memoryCount++;
		}
		if (data.size() != 3 + memoryCount || !(data.get("active_activities") instanceof ListTag activities)
			|| !(data.get("last_schedule_update") instanceof LongTag tick)
			|| !(data.get("sensors") instanceof CompoundTag timings)) throw invalid();
		var active = new HashSet<Activity>();
		String previous = null;
		for (var tag : activities) {
			if (!(tag instanceof StringTag name)) throw invalid();
			String key = name.value();
			Identifier id = Identifier.tryParse(key);
			if (id == null || !id.toString().equals(key)
				|| (previous != null && previous.compareTo(key) >= 0)) throw invalid();
			Activity activity = BuiltInRegistries.ACTIVITY.getValue(id);
			if (activity == null || !active.add(activity)) throw invalid();
			if (owner instanceof Piglin && activity == Activity.RIDE) {
				throw new IllegalStateException("piglin riding behavior is server-owned");
			}
			previous = key;
		}

		var registered = sensors(brain);
		if (timings.size() != registered.size()) throw invalid();
		var restored = new LinkedHashMap<Sensor<?>, Long>();
		registered.forEach((type, sensor) -> {
			String key = sensorKey(type);
			if (!(timings.get(key) instanceof CompoundTag state) || state.size() != 1
				|| !(state.get("time_to_tick") instanceof LongTag time)) throw invalid();
			restored.put(sensor, time.value());
		});
		CompoundTag cooldown = readMemory(brain, data, ATTACK_COOLDOWN, ATTACK_COOLING_DOWN);
		CompoundTag unreachable = readMemory(brain, data, CANT_REACH_SINCE, CANT_REACH_WALK_TARGET_SINCE);
		Boolean coolingDown = readCooldown(cooldown);
		Long unreachableSince = readUnreachableSince(unreachable);
		long cooldownTtl = memoryTtl(cooldown);
		long unreachableTtl = memoryTtl(unreachable);
		CompoundTag look = readMemory(brain, data, LOOK, LOOK_TARGET);
		CompoundTag walk = readMemory(brain, data, WALK, WALK_TARGET);
		PositionTracker lookTarget = look == null ? null : readTarget(look.get("value"), 0, lookup);
		WalkTarget walkTarget = walk == null ? null : readWalkTarget(walk.get("value"), lookup);
		long lookTtl = memoryTtl(look);
		long walkTtl = memoryTtl(walk);
		CompoundTag path = readMemory(brain, data, PATH_MEMORY, PATH);
		Path brainPath = path == null ? null : PathCapture.read(path.get("value"));
		long pathTtl = memoryTtl(path);
		CompoundTag attack = readMemory(brain, data, ATTACK, ATTACK_TARGET);
		LivingEntity attackTarget = attack == null ? null : EntityCapture.resolveTarget(attack.get("value"), lookup);
		if (attack != null && attackTarget == null) throw invalid();
		long attackTtl = memoryTtl(attack);
		Runnable restoreMovement = MovementBehaviorCapture.prepare(brain, data.get(MOVEMENT), brainPath);
		Runnable restoreTimed = TimedBehaviorCapture.prepare(brain, data.get(TIMED));
		Runnable restoreEntityMemories = EntityMemoryCapture.prepare(brain, data.get(ENTITY_MEMORIES), lookup);
		CompoundTag visibility = readMemory(brain, data, VISIBILITY, NEAREST_VISIBLE_LIVING_ENTITIES);
		NearestVisibleLivingEntities visibleMobs = visibility == null ? null
			: VisibilityMemoryCapture.read(visibility.get("value"), owner, lookup);
		long visibilityTtl = memoryTtl(visibility);
		Runnable restoreHoglinCount = prepareCount(brain, data, HOGLIN_COUNT, VISIBLE_ADULT_HOGLIN_COUNT);
		Runnable restorePiglinCount = prepareCount(brain, data, PIGLIN_COUNT, VISIBLE_ADULT_PIGLIN_COUNT);
		CompoundTag repellent = readMemory(brain, data, REPELLENT, NEAREST_REPELLENT);
		BlockPos repellentPos = repellent == null ? null : readBlockPosition(repellent.get("value"));
		long repellentTtl = memoryTtl(repellent);
		CompoundTag jobs = readMemory(brain, data, SECONDARY_JOBS, SECONDARY_JOB_SITE);
		List<GlobalPos> jobPositions = jobs == null ? null : readSecondaryJobs(jobs.get("value"));
		long jobsTtl = memoryTtl(jobs);
		return new Prepared(brainPath, () -> {
			restoreMemory(brain, ATTACK_TARGET, attackTarget, attackTtl);
			restoreMemory(brain, ATTACK_COOLING_DOWN, coolingDown, cooldownTtl);
			restoreMemory(brain, CANT_REACH_WALK_TARGET_SINCE, unreachableSince, unreachableTtl);
			restoreMemory(brain, LOOK_TARGET, lookTarget, lookTtl);
			restoreMemory(brain, WALK_TARGET, walkTarget, walkTtl);
			restoreMemory(brain, PATH, brainPath, pathTtl);
			brain.getActiveActivities().clear();
			brain.getActiveActivities().addAll(active);
			schedule.set(brain, tick.value());
			restored.forEach(countdown::set);
			restoreMovement.run();
			restoreTimed.run();
			restoreEntityMemories.run();
			restoreHoglinCount.run();
			restorePiglinCount.run();
			restoreMemory(brain, NEAREST_REPELLENT, repellentPos, repellentTtl);
			restoreMemory(brain, SECONDARY_JOB_SITE, jobPositions, jobsTtl);
			restoreMemory(brain, NEAREST_VISIBLE_LIVING_ENTITIES, visibleMobs, visibilityTtl);
		});
	}

	@SuppressWarnings("removal") // The tag factories fold negative zero.
	private static CompoundTag captureTarget(PositionTracker tracker) {
		if (tracker.getClass() == EntityTracker.class) {
			EntityTracker entity = (EntityTracker) tracker;
			CompoundTag target = new CompoundTag();
			target.put("entity", EntityCapture.uuidTag(entity.getEntity().getUUID()));
			target.putBoolean("track_eye_height", (boolean) trackEyeHeight.get(entity));
			target.putBoolean("target_eye_height", (boolean) targetEyeHeight.get(entity));
			return target;
		}
		if (tracker.getClass() != BlockPosTracker.class) {
			throw new IllegalStateException("unmapped brain position tracker");
		}
		Vec3 pos = tracker.currentPosition();
		if (!Double.isFinite(pos.x()) || !Double.isFinite(pos.y()) || !Double.isFinite(pos.z())) throw invalid();
		CompoundTag target = new CompoundTag();
		target.put("x", new DoubleTag(pos.x()));
		target.put("y", new DoubleTag(pos.y()));
		target.put("z", new DoubleTag(pos.z()));
		return target;
	}

	@SuppressWarnings("removal") // The tag factory folds negative zero.
	private static CompoundTag captureWalkTarget(WalkTarget walk) {
		if (!Float.isFinite(walk.getSpeedModifier())) throw invalid();
		CompoundTag target = captureTarget(walk.getTarget());
		target.put("speed", new FloatTag(walk.getSpeedModifier()));
		target.putInt("close_enough_dist", walk.getCloseEnoughDist());
		return target;
	}

	private static PositionTracker readTarget(Tag value, int extraFields, Function<UUID, ? extends Entity> lookup) {
		if (value instanceof CompoundTag target && target.contains("entity")) {
			if (target.size() != 3 + extraFields) throw invalid();
			boolean trackEye = readFlag(target, "track_eye_height");
			boolean targetEye = readFlag(target, "target_eye_height");
			return new EntityTracker(EntityCapture.resolveEntityReference(target.get("entity"), lookup), trackEye, targetEye);
		}
		if (!(value instanceof CompoundTag target) || target.size() != 3 + extraFields
			|| !(target.get("x") instanceof DoubleTag x) || !Double.isFinite(x.value())
			|| !(target.get("y") instanceof DoubleTag y) || !Double.isFinite(y.value())
			|| !(target.get("z") instanceof DoubleTag z) || !Double.isFinite(z.value())) throw invalid();
		return new BlockPosTracker(new Vec3(x.value(), y.value(), z.value()));
	}

	private static boolean readFlag(CompoundTag target, String key) {
		if (target.get(key) instanceof ByteTag flag && (flag.value() == 0 || flag.value() == 1)) {
			return flag.value() == 1;
		}
		throw invalid();
	}

	private static WalkTarget readWalkTarget(Tag value, Function<UUID, ? extends Entity> lookup) {
		PositionTracker position = readTarget(value, 2, lookup);
		CompoundTag target = (CompoundTag) value;
		if (!(target.get("speed") instanceof FloatTag speed) || !Float.isFinite(speed.value())
			|| !(target.get("close_enough_dist") instanceof IntTag distance)) throw invalid();
		return new WalkTarget(position, speed.value(), distance.value());
	}

	private static CompoundTag readMemory(Brain<?> brain, CompoundTag data, String key, MemoryModuleType<?> type) {
		Tag tag = data.get(key);
		if (tag == null) return null;
		if (!(tag instanceof CompoundTag entry) || entry.size() != 2 || !(entry.get("ttl") instanceof LongTag)
			|| !brain.checkMemory(type, MemoryStatus.REGISTERED)) throw invalid();
		return entry;
	}

	private static Boolean readCooldown(CompoundTag entry) {
		if (entry == null) return null;
		if (entry.get("value") instanceof ByteTag value && (value.value() == 0 || value.value() == 1)) {
			return value.value() == 1;
		}
		throw invalid();
	}

	private static Long readUnreachableSince(CompoundTag entry) {
		if (entry == null) return null;
		if (entry.get("value") instanceof LongTag value) return value.value();
		throw invalid();
	}

	private static Runnable prepareCount(Brain<?> brain, CompoundTag data, String key, MemoryModuleType<Integer> type) {
		CompoundTag entry = readMemory(brain, data, key, type);
		Integer count = null;
		if (entry != null) {
			if (!(entry.get("value") instanceof IntTag value) || value.value() < 0) throw invalid();
			count = value.value();
		}
		Integer restored = count;
		long ttl = memoryTtl(entry);
		return () -> restoreMemory(brain, type, restored, ttl);
	}

	private static List<GlobalPos> readSecondaryJobs(Tag tag) {
		if (!(tag instanceof ListTag positions) || positions.isEmpty()) throw invalid();
		var decoded = new ArrayList<GlobalPos>(positions.size());
		for (Tag value : positions) {
			if (!(value instanceof CompoundTag position) || position.size() != 2
				|| !(position.get("dimension") instanceof StringTag dimension)) throw invalid();
			Identifier id = Identifier.tryParse(dimension.value());
			if (id == null || !id.toString().equals(dimension.value())) throw invalid();
			decoded.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, id), readBlockPosition(position.get("position"))));
		}
		return List.copyOf(decoded);
	}

	private static IntArrayTag writeBlockPosition(BlockPos pos) {
		return new IntArrayTag(new int[]{pos.getX(), pos.getY(), pos.getZ()});
	}

	private static BlockPos readBlockPosition(Tag tag) {
		if (!(tag instanceof IntArrayTag coordinates) || coordinates.size() != 3) throw invalid();
		int[] xyz = coordinates.getAsIntArray();
		return new BlockPos(xyz[0], xyz[1], xyz[2]);
	}

	private static long memoryTtl(CompoundTag entry) {
		return entry == null ? Long.MAX_VALUE : ((LongTag) entry.get("ttl")).value();
	}

	private static <T> void restoreMemory(Brain<?> brain, MemoryModuleType<T> type, T value, long ttl) {
		if (value != null) brain.setMemoryWithExpiry(type, value, ttl);
		else if (brain.checkMemory(type, MemoryStatus.REGISTERED)) brain.eraseMemory(type);
	}

	@SuppressWarnings("unchecked")
	private static Map<SensorType<?>, Sensor<?>> sensors(Brain<?> brain) {
		return (Map<SensorType<?>, Sensor<?>>) sensors.get(brain);
	}

	private static String sensorKey(SensorType<?> type) {
		return BuiltInRegistries.SENSOR_TYPE.getResourceKey(type)
			.orElseThrow(BrainCapture::invalid).identifier().toString();
	}

	private static String requiredKey(Identifier id) {
		if (id == null) throw invalid();
		return id.toString();
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid brain overlay");
	}
}
