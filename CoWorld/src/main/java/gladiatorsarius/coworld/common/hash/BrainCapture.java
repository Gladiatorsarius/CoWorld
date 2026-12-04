package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_COOLING_DOWN;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.LOOK_TARGET;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.PATH;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET;

final class BrainCapture {
	private static FieldAccessor schedule;
	private static FieldAccessor sensors;
	private static FieldAccessor countdown;

	private static final String ATTACK_COOLDOWN = "attack_cooling_down";
	private static final String CANT_REACH_SINCE = "cant_reach_walk_target_since";
	private static final String LOOK = "look_target";
	private static final String WALK = "walk_target";
	private static final String PATH_MEMORY = "path";
	private static final Set<String> OPTIONAL_MEMORIES = Set.of(ATTACK_COOLDOWN, CANT_REACH_SINCE, LOOK, WALK, PATH_MEMORY);

	private record LiveMemories(CompoundTag data) implements Brain.Visitor {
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
				write(LOOK, captureBlockTarget((PositionTracker) value), timeToLive);
			} else if (type == WALK_TARGET) {
				WalkTarget walk = (WalkTarget) value;
				write(WALK, captureWalkTarget(walk), timeToLive);
			} else if (type == PATH) {
				write(PATH_MEMORY, PathCapture.capture((Path) value), timeToLive);
			} else if (!type.canSerialize()) {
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

	static void verify() throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		schedule = AdapterAccessor.field(site, Brain.class, "lastScheduleUpdate", long.class);
		sensors = AdapterAccessor.field(site, Brain.class, "sensors", Map.class);
		countdown = AdapterAccessor.field(site, Sensor.class, "timeToTick", long.class);
	}

	static CompoundTag capture(Brain<?> brain) {
		if (!brain.getRunningBehaviors().isEmpty()) {
			throw new IllegalStateException("unmapped running brain behavior");
		}
		CompoundTag data = new CompoundTag();
		brain.forEach(new LiveMemories(data));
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

	static Runnable prepare(Brain<?> brain, CompoundTag data) {
		int memoryCount = 0;
		for (String key : OPTIONAL_MEMORIES) {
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
		PositionTracker lookTarget = look == null ? null : readBlockTarget(look.get("value"), 3);
		WalkTarget walkTarget = walk == null ? null : readWalkTarget(walk.get("value"));
		long lookTtl = memoryTtl(look);
		long walkTtl = memoryTtl(walk);
		CompoundTag path = readMemory(brain, data, PATH_MEMORY, PATH);
		Path brainPath = path == null ? null : PathCapture.read(path.get("value"));
		long pathTtl = memoryTtl(path);
		return () -> {
			restoreMemory(brain, ATTACK_COOLING_DOWN, coolingDown, cooldownTtl);
			restoreMemory(brain, CANT_REACH_WALK_TARGET_SINCE, unreachableSince, unreachableTtl);
			restoreMemory(brain, LOOK_TARGET, lookTarget, lookTtl);
			restoreMemory(brain, WALK_TARGET, walkTarget, walkTtl);
			restoreMemory(brain, PATH, brainPath, pathTtl);
			brain.getActiveActivities().clear();
			brain.getActiveActivities().addAll(active);
			schedule.set(brain, tick.value());
			restored.forEach(countdown::set);
		};
	}

	@SuppressWarnings("removal") // The tag factories fold negative zero.
	private static CompoundTag captureBlockTarget(PositionTracker tracker) {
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
		CompoundTag target = captureBlockTarget(walk.getTarget());
		target.put("speed", new FloatTag(walk.getSpeedModifier()));
		target.putInt("close_enough_dist", walk.getCloseEnoughDist());
		return target;
	}

	private static BlockPosTracker readBlockTarget(Tag value, int fieldCount) {
		if (!(value instanceof CompoundTag target) || target.size() != fieldCount
			|| !(target.get("x") instanceof DoubleTag x) || !Double.isFinite(x.value())
			|| !(target.get("y") instanceof DoubleTag y) || !Double.isFinite(y.value())
			|| !(target.get("z") instanceof DoubleTag z) || !Double.isFinite(z.value())) throw invalid();
		return new BlockPosTracker(new Vec3(x.value(), y.value(), z.value()));
	}

	private static WalkTarget readWalkTarget(Tag value) {
		BlockPosTracker position = readBlockTarget(value, 5);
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
