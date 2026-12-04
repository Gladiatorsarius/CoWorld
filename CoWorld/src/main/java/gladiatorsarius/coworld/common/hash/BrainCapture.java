package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.schedule.Activity;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;

final class BrainCapture {
	private static FieldAccessor schedule;
	private static FieldAccessor sensors;
	private static FieldAccessor countdown;

	private static final Brain.Visitor REQUIRE_SERIALIZABLE_MEMORIES = new Brain.Visitor() {
		@Override
		public <T> void acceptEmpty(MemoryModuleType<T> type) {
		}

		@Override
		public <T> void accept(MemoryModuleType<T> type, T value) {
			if (!type.canSerialize()) throw new IllegalStateException("unmapped live brain memory");
		}

		@Override
		public <T> void accept(MemoryModuleType<T> type, T value, long timeToLive) {
			accept(type, value);
		}
	};

	private BrainCapture() {
	}

	static void verify() throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		schedule = AdapterAccessor.field(site, Brain.class, "lastScheduleUpdate", long.class);
		sensors = AdapterAccessor.field(site, Brain.class, "sensors", Map.class);
		countdown = AdapterAccessor.field(site, Sensor.class, "timeToTick", long.class);
	}

	static CompoundTag capture(Brain<?> brain) {
		brain.forEach(REQUIRE_SERIALIZABLE_MEMORIES);
		CompoundTag data = new CompoundTag();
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
		if (data.size() != 3 || !(data.get("active_activities") instanceof ListTag activities)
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
		return () -> {
			brain.getActiveActivities().clear();
			brain.getActiveActivities().addAll(active);
			schedule.set(brain, tick.value());
			restored.forEach(countdown::set);
		};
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
