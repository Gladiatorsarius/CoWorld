package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.AnimalPanic;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.schedule.Activity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;

final class TimedBehaviorCapture {
	private static Map<Class<?>, Timing> timings;
	private static final Comparator<Slot> SLOT_ORDER = Comparator.comparingInt(Slot::priority)
		.thenComparing(Slot::activity).thenComparingInt(Slot::index);

	private record Timing(FieldAccessor status, FieldAccessor end) {}
	private record Slot(int priority, String activity, int index) {}

	private TimedBehaviorCapture() {
	}

	static void verify() throws AdapterAccessor.Mismatch {
		CompositeBehaviorCapture.verify();
		PoiStrollCapture.verify();
		Timing standard = timing(Behavior.class);
		timings = Map.of(DoNothing.class, timing(DoNothing.class),
			AnimalPanic.class, standard, CountDownCooldownTicks.class, standard);
	}

	private static Timing timing(Class<?> owner) throws AdapterAccessor.Mismatch {
		int site = EntityCapture.NAVIGATION_SITE;
		return new Timing(AdapterAccessor.field(site, owner, "status", Behavior.Status.class),
			AdapterAccessor.field(site, owner, "endTimestamp", long.class));
	}

	static boolean supports(BehaviorControl<?> behavior) {
		return timings.containsKey(behavior.getClass());
	}

	static long deadline(BehaviorControl<?> behavior) {
		return (long) timings.get(behavior.getClass()).end().get(behavior);
	}

	static Runnable resume(BehaviorControl<?> behavior, long end) {
		Timing timing = timings.get(behavior.getClass());
		return () -> {
			timing.end().set(behavior, end);
			timing.status().set(behavior, Behavior.Status.RUNNING);
		};
	}

	static ListTag capture(Brain<?> brain) {
		ListTag result = new ListTag();
		var slots = registrations(brain);
		var running = Collections.newSetFromMap(new IdentityHashMap<BehaviorControl<?>, Boolean>());
		slots.entrySet().stream().sorted(Map.Entry.comparingByKey(SLOT_ORDER)).forEach(entry -> {
			var behavior = entry.getValue();
			boolean composite = CompositeBehaviorCapture.supports(behavior);
			boolean poiStroll = PoiStrollCapture.supports(behavior);
			if (!composite && !poiStroll && behavior.getStatus() != Behavior.Status.RUNNING) return;
			if (!running.add(behavior)) throw invalid();
			var slot = entry.getKey();
			CompoundTag state = new CompoundTag();
			state.putInt("priority", slot.priority());
			state.putString("activity", slot.activity());
			state.putInt("index", slot.index());
			state.putString("class", behavior.getClass().getName());
			if (composite) state.put("gate", CompositeBehaviorCapture.capture((GateBehavior<?>) behavior,
				CompositeBehaviorCapture.initialOrder(behavior)));
			else if (poiStroll) state.put("poi_stroll", PoiStrollCapture.capture(behavior));
			else state.putLong("end_timestamp", deadline(behavior));
			result.add(state);
		});
		return result;
	}

	static Runnable prepare(Brain<?> brain, Tag tag) {
		var slots = registrations(brain);
		long mandatory = slots.values().stream()
			.filter(behavior -> CompositeBehaviorCapture.supports(behavior) || PoiStrollCapture.supports(behavior)).count();
		if (tag == null && mandatory == 0) return () -> {};
		if (!(tag instanceof ListTag states) || states.isEmpty()) throw invalid();
		var prepared = new ArrayList<Runnable>(states.size());
		var distinct = Collections.newSetFromMap(new IdentityHashMap<BehaviorControl<?>, Boolean>());
		Slot previous = null;
		for (Tag entry : states) {
			if (!(entry instanceof CompoundTag state) || state.size() != 5
				|| !(state.get("priority") instanceof IntTag priority)
				|| !(state.get("activity") instanceof StringTag activity)
				|| !(state.get("index") instanceof IntTag index)
				|| !(state.get("class") instanceof StringTag type)) throw invalid();
			Slot slot = new Slot(priority.value(), activity.value(), index.value());
			var behavior = slots.get(slot);
			if (behavior == null || !behavior.getClass().getName().equals(type.value()) || !distinct.add(behavior)
				|| (previous != null && SLOT_ORDER.compare(previous, slot) >= 0)) throw invalid();
			if (CompositeBehaviorCapture.supports(behavior)) {
				mandatory--;
				prepared.add(CompositeBehaviorCapture.prepare((GateBehavior<?>) behavior,
					CompositeBehaviorCapture.initialOrder(behavior), state.get("gate")));
			} else if (PoiStrollCapture.supports(behavior)) {
				mandatory--;
				prepared.add(PoiStrollCapture.prepare(behavior, state.get("poi_stroll")));
			} else if (state.get("end_timestamp") instanceof LongTag end) {
				prepared.add(resume(behavior, end.value()));
			} else throw invalid();
			previous = slot;
		}
		if (mandatory != 0) throw invalid();
		return () -> prepared.forEach(Runnable::run);
	}

	private static Map<Slot, BehaviorControl<?>> registrations(Brain<?> brain) {
		Map<Slot, BehaviorControl<?>> slots = new LinkedHashMap<>();
		MovementBehaviorCapture.registrations(brain).forEach((priority, activities) -> {
			((Map<?, ?>) activities).forEach((activity, group) -> {
				var key = BuiltInRegistries.ACTIVITY.getKey((Activity) activity);
				int index = 0;
				for (Object item : (Collection<?>) group) {
					BehaviorControl<?> behavior = (BehaviorControl<?>) item;
					if (supports(behavior) || CompositeBehaviorCapture.supports(behavior) || PoiStrollCapture.supports(behavior)) {
						if (key == null) throw invalid();
						slots.put(new Slot((int) priority, key.toString(), index), behavior);
					}
					index++;
				}
			});
		});
		return slots;
	}

	private static IllegalStateException invalid() {
		return new IllegalStateException("invalid timed brain behavior");
	}
}
