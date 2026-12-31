package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.animal.armadillo.ArmadilloAi.ArmadilloBallUp;
import net.minecraft.world.entity.animal.armadillo.ArmadilloAi.ArmadilloPanic;
import net.minecraft.world.entity.ai.behavior.AnimalMakeLove;
import net.minecraft.world.entity.ai.behavior.FollowTemptation;
import net.minecraft.world.entity.ai.behavior.RandomLookAround;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.AnimalPanic;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.behavior.CrossbowAttack;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.behavior.GoToPotentialJobSite;
import net.minecraft.world.entity.ai.behavior.GiveGiftToHero;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.JumpOnBed;
import net.minecraft.world.entity.ai.behavior.TradeWithVillager;
import net.minecraft.world.entity.ai.behavior.HarvestFarmland;
import net.minecraft.world.entity.ai.behavior.UseBonemeal;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import net.minecraft.world.entity.ai.behavior.WorkAtComposter;
import net.minecraft.world.entity.ai.behavior.WorkAtPoi;
import net.minecraft.nbt.ByteTag;
import net.minecraft.world.entity.ai.behavior.Swim;
import net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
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
	private static Map<Class<?>, FieldAccessor> persistentTimers;
	private static FieldAccessor dangerWasAround;
	private static FieldAccessor crossbowPhase;
	private static final Comparator<Slot> SLOT_ORDER = Comparator.comparingInt(Slot::priority)
		.thenComparing(Slot::activity).thenComparingInt(Slot::index);

	private record Timing(FieldAccessor status, FieldAccessor end) {}
	private record Slot(int priority, String activity, int index) {}

	private TimedBehaviorCapture() {
	}

	static void verifySites() throws AdapterAccessor.Mismatch {
		CompositeBehaviorCapture.verifySites();
		OneShotCapture.verifySites();
		VillagerBehaviorCapture.verifySites();
		Timing standard = timing(Behavior.class);
		timings = Map.ofEntries(Map.entry(DoNothing.class, timing(DoNothing.class)),
			Map.entry(AnimalPanic.class, standard), Map.entry(CountDownCooldownTicks.class, standard),
			Map.entry(VillagerPanicTrigger.class, standard), Map.entry(GoToPotentialJobSite.class, standard),
			Map.entry(Swim.class, standard), Map.entry(LookAtTargetSink.class, standard),
			Map.entry(SleepInBed.class, standard), Map.entry(WorkAtPoi.class, standard), Map.entry(WorkAtComposter.class, standard),
			Map.entry(VillagerMakeLove.class, standard), Map.entry(AnimalMakeLove.class, standard),
			Map.entry(ArmadilloBallUp.class, standard), Map.entry(ArmadilloPanic.class, standard),
			Map.entry(FollowTemptation.class, standard), Map.entry(RandomLookAround.class, standard),
			Map.entry(JumpOnBed.class, standard), Map.entry(TradeWithVillager.class, standard),
			Map.entry(HarvestFarmland.class, standard), Map.entry(UseBonemeal.class, standard),
			Map.entry(GiveGiftToHero.class, standard));
		int site = EntityCapture.NAVIGATION_SITE;
		FieldAccessor lastCheck = AdapterAccessor.field(site, WorkAtPoi.class, "lastCheck", long.class);
		persistentTimers = Map.of(SleepInBed.class, AdapterAccessor.field(site, SleepInBed.class, "nextOkStartTime", long.class),
			WorkAtPoi.class, lastCheck, WorkAtComposter.class, lastCheck,
			VillagerMakeLove.class, AdapterAccessor.field(site, VillagerMakeLove.class, "birthTimestamp", long.class),
			AnimalMakeLove.class, AdapterAccessor.field(site, AnimalMakeLove.class, "spawnChildAtTime", long.class),
			ArmadilloBallUp.class, AdapterAccessor.field(site, ArmadilloBallUp.class, "nextPeekTimer", int.class));
		dangerWasAround = AdapterAccessor.field(site, ArmadilloBallUp.class, "dangerWasAround", boolean.class);
		crossbowPhase = AdapterAccessor.fieldNamedEnum(site, CrossbowAttack.class, "crossbowState",
			CrossbowAttack.class.getName() + "$CrossbowState");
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

	static boolean hasPersistentTimer(BehaviorControl<?> behavior) {
		return persistentTimers.containsKey(behavior.getClass()) || VillagerBehaviorCapture.supports(behavior);
	}

	static CompoundTag capturePersistent(BehaviorControl<?> behavior) {
		boolean running = behavior.getStatus() == Behavior.Status.RUNNING;
		if (behavior instanceof GiveGiftToHero && running) throw invalid();
		CompoundTag state = new CompoundTag();
		state.putBoolean("running", running);
		state.putLong("end_timestamp", deadline(behavior));
		if (VillagerBehaviorCapture.supports(behavior)) {
			state.put("villager", VillagerBehaviorCapture.capture(behavior));
			return state;
		}
		state.putLong("timer", ((Number) persistentTimers.get(behavior.getClass()).get(behavior)).longValue());
		if (behavior instanceof ArmadilloBallUp) state.putBoolean("danger_was_around", (boolean) dangerWasAround.get(behavior));
		return state;
	}

	static Runnable preparePersistent(BehaviorControl<?> behavior, Tag tag) {
		boolean ballUp = behavior instanceof ArmadilloBallUp;
		if (!(tag instanceof CompoundTag state) || state.size() != (ballUp ? 4 : 3)
			|| !(state.get("running") instanceof ByteTag running) || (running.value() != 0 && running.value() != 1)
			|| !(state.get("end_timestamp") instanceof LongTag end)
			|| behavior instanceof GiveGiftToHero && running.value() != 0) throw invalid();
		Runnable restore = VillagerBehaviorCapture.supports(behavior)
			? VillagerBehaviorCapture.prepare(behavior, state.get("villager"))
			: prepareTimer(behavior, state, ballUp);
		Timing timing = timings.get(behavior.getClass());
		return () -> {
			restore.run();
			timing.end().set(behavior, end.value());
			timing.status().set(behavior, running.value() == 1 ? Behavior.Status.RUNNING : Behavior.Status.STOPPED);
		};
	}

	private static Runnable prepareTimer(BehaviorControl<?> behavior, CompoundTag state, boolean ballUp) {
		if (!(state.get("timer") instanceof LongTag timer)) throw invalid();
		FieldAccessor field = persistentTimers.get(behavior.getClass());
		if (!ballUp) return () -> field.set(behavior, timer.value());
		if (!(state.get("danger_was_around") instanceof ByteTag flag) || (flag.value() != 0 && flag.value() != 1)
			|| timer.value() < Integer.MIN_VALUE || timer.value() > Integer.MAX_VALUE) throw invalid();
		return () -> {
			field.set(behavior, (int) timer.value());
			dangerWasAround.set(behavior, flag.value() == 1);
		};
	}

	static ListTag capture(Brain<?> brain) {
		ListTag result = new ListTag();
		var slots = registrations(brain);
		var running = Collections.newSetFromMap(new IdentityHashMap<BehaviorControl<?>, Boolean>());
		slots.entrySet().stream().sorted(Map.Entry.comparingByKey(SLOT_ORDER)).forEach(entry -> {
			var behavior = entry.getValue();
			boolean composite = CompositeBehaviorCapture.supports(behavior);
			boolean oneShot = OneShotCapture.supports(behavior);
			boolean persistent = hasPersistentTimer(behavior);
			if (!composite && !oneShot && !persistent && behavior.getStatus() != Behavior.Status.RUNNING) return;
			if (!running.add(behavior)) throw invalid();
			var slot = entry.getKey();
			CompoundTag state = new CompoundTag();
			state.putInt("priority", slot.priority());
			state.putString("activity", slot.activity());
			state.putInt("index", slot.index());
			state.putString("class", behavior.getClass().getName());
			if (composite) state.put(CompositeBehaviorCapture.key(behavior), CompositeBehaviorCapture.capture(behavior,
				CompositeBehaviorCapture.initialOrder(behavior)));
			else if (oneShot) state.put(OneShotCapture.key(behavior), OneShotCapture.capture(behavior));
			else if (persistent) state.put("persistent_timer", capturePersistent(behavior));
			else state.putLong("end_timestamp", deadline(behavior));
			result.add(state);
		});
		return result;
	}

	static Runnable prepare(Brain<?> brain, Tag tag) {
		var slots = registrations(brain);
		long mandatory = slots.values().stream()
			.filter(behavior -> CompositeBehaviorCapture.supports(behavior) || OneShotCapture.supports(behavior)
				|| hasPersistentTimer(behavior)).count();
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
				prepared.add(CompositeBehaviorCapture.prepare(behavior,
					CompositeBehaviorCapture.initialOrder(behavior), state.get(CompositeBehaviorCapture.key(behavior))));
			} else if (OneShotCapture.supports(behavior)) {
				mandatory--;
				prepared.add(OneShotCapture.prepare(behavior, state.get(OneShotCapture.key(behavior))));
			} else if (hasPersistentTimer(behavior)) {
				mandatory--;
				prepared.add(preparePersistent(behavior, state.get("persistent_timer")));
			} else if (state.get("end_timestamp") instanceof LongTag end) {
				prepared.add(resume(behavior, end.value()));
			} else throw invalid();
			previous = slot;
		}
		if (mandatory != 0) throw invalid();
		return () -> prepared.forEach(Runnable::run);
	}

	private static void requireServerBoundary(BehaviorControl<?> behavior) {
		// The phase survives stop. In UNCHARGED the next use does not read the old attack delay.
		if (behavior instanceof CrossbowAttack<?, ?>
			&& (behavior.getStatus() != Behavior.Status.STOPPED
				|| !(crossbowPhase.get(behavior) instanceof Enum<?> phase) || !phase.name().equals("UNCHARGED"))) {
			throw new IllegalStateException("active crossbow behavior is server-owned");
		}
	}

	private static Map<Slot, BehaviorControl<?>> registrations(Brain<?> brain) {
		Map<Slot, BehaviorControl<?>> slots = new LinkedHashMap<>();
		MovementBehaviorCapture.registrations(brain).forEach((priority, activities) -> {
			((Map<?, ?>) activities).forEach((activity, group) -> {
				var key = BuiltInRegistries.ACTIVITY.getKey((Activity) activity);
				int index = 0;
				for (Object item : (Collection<?>) group) {
					BehaviorControl<?> behavior = (BehaviorControl<?>) item;
					requireServerBoundary(behavior);
					if (supports(behavior) || CompositeBehaviorCapture.supports(behavior) || OneShotCapture.supports(behavior)) {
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
