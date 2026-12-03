package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Validates the manifest's goal registry against the pinned artifact at startup. */
final class GoalCoverage {
	static final int SITE = 9;
	private static FieldAccessor goals;
	private static FieldAccessor targets;
	private static FieldAccessor running;
	private static FieldAccessor locked;
	private static FieldAccessor disabled;
	private static FieldAccessor relativeLookX;
	private static FieldAccessor relativeLookZ;
	private static FieldAccessor lookTime;
	private static boolean verified;
	private static volatile Set<String> registered = Set.of();

	static synchronized void verifySelectors() throws AdapterAccessor.Mismatch {
		if (verified) return;
		goals = AdapterAccessor.field(SITE, Mob.class, "goalSelector", GoalSelector.class);
		targets = AdapterAccessor.field(SITE, Mob.class, "targetSelector", GoalSelector.class);
		running = AdapterAccessor.field(SITE, WrappedGoal.class, "isRunning", boolean.class);
		locked = AdapterAccessor.field(SITE, GoalSelector.class, "lockedFlags", Map.class);
		disabled = AdapterAccessor.field(SITE, GoalSelector.class, "disabledFlags", EnumSet.class);
		relativeLookX = AdapterAccessor.field(SITE, RandomLookAroundGoal.class, "relX", double.class);
		relativeLookZ = AdapterAccessor.field(SITE, RandomLookAroundGoal.class, "relZ", double.class);
		lookTime = AdapterAccessor.field(SITE, RandomLookAroundGoal.class, "lookTime", int.class);
		verified = true;
	}

	static void captureSelectors(Mob mob, CompoundTag data) {
		GoalSelector goalSelector = (GoalSelector) goals.get(mob);
		GoalSelector targetSelector = (GoalSelector) targets.get(mob);
		requireRegistered(goalSelector, mob);
		requireRegistered(targetSelector, mob);
		data.put("goal_selector", captureSelector(goalSelector));
		data.put("target_selector", captureSelector(targetSelector));
	}

	static Runnable prepareSelectors(Mob mob, CompoundTag data) {
		GoalSelector goalSelector = (GoalSelector) goals.get(mob);
		GoalSelector targetSelector = (GoalSelector) targets.get(mob);
		requireRegistered(goalSelector, mob);
		requireRegistered(targetSelector, mob);
		Runnable restoreGoals = prepareSelector(goalSelector,
			data.getCompound("goal_selector").orElseThrow(GoalCoverage::selectorMismatch));
		Runnable restoreTargets = prepareSelector(targetSelector,
			data.getCompound("target_selector").orElseThrow(GoalCoverage::selectorMismatch));
		return () -> {
			restoreGoals.run();
			restoreTargets.run();
		};
	}

	private static void requireRegistered(GoalSelector selector, Mob mob) {
		for (WrappedGoal goal : selector.getAvailableGoals()) {
			String name = goal.getGoal().getClass().getName();
			if (registered.contains(name)) continue;
			if (CoWorldLog.isDebugEnabled()) {
				CoWorldLog.debug("[adapter] goal coverage miss goal_class={} entity_type={}",
					name, BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()));
			}
			throw new IllegalStateException("unknown goal class");
		}
	}

	static CompoundTag captureSelector(GoalSelector selector) {
		CompoundTag data = new CompoundTag();
		ListTag entries = new ListTag();
		List<WrappedGoal> ordered = new ArrayList<>(selector.getAvailableGoals());
		for (WrappedGoal goal : ordered) {
			CompoundTag entry = identity(goal);
			entry.put("flags", flags(goal.getFlags()));
			entry.putBoolean("running", goal.isRunning());
			if (goal.getGoal().getClass() == RandomLookAroundGoal.class) {
				entry.put("state", captureRandomLook(goal.getGoal()));
			}
			entries.add(entry);
		}
		data.put("goals", entries);
		CompoundTag locks = new CompoundTag();
		for (var lock : locks(selector).entrySet()) {
			WrappedGoal goal = lock.getValue();
			int index = ordered.indexOf(goal);
			if (index < 0 || ordered.get(index) != goal || !goal.getFlags().contains(lock.getKey())) {
				throw selectorMismatch();
			}
			locks.put(lock.getKey().name(), lockIdentity(goal, index));
		}
		data.put("locked_flags", locks);
		data.put("disabled_flags", flags(disabled(selector)));
		return data;
	}

	static void restoreSelector(GoalSelector selector, CompoundTag data) {
		prepareSelector(selector, data).run();
	}

	private static Runnable prepareSelector(GoalSelector selector, CompoundTag data) {
		List<WrappedGoal> rebuilt = new ArrayList<>(selector.getAvailableGoals());
		ListTag entries = data.getList("goals").orElseThrow(GoalCoverage::selectorMismatch);
		if (rebuilt.size() != entries.size()) throw selectorMismatch();
		boolean[] active = new boolean[rebuilt.size()];
		List<Runnable> restoreStates = new ArrayList<>();
		for (int index = 0; index < rebuilt.size(); index++) {
			WrappedGoal goal = rebuilt.get(index);
			CompoundTag entry = entries.getCompound(index).orElseThrow(GoalCoverage::selectorMismatch);
			CompoundTag expected = identity(goal);
			expected.put("flags", flags(goal.getFlags()));
			active[index] = entry.getBoolean("running").orElseThrow(GoalCoverage::selectorMismatch);
			expected.putBoolean("running", active[index]);
			if (goal.getGoal().getClass() == RandomLookAroundGoal.class) {
				CompoundTag state = entry.getCompound("state").orElseThrow(GoalCoverage::selectorMismatch);
				restoreStates.add(prepareRandomLook(goal.getGoal(), state));
				expected.put("state", state);
			}
			if (!expected.equals(entry)) throw selectorMismatch();
		}

		CompoundTag locks = data.getCompound("locked_flags").orElseThrow(GoalCoverage::selectorMismatch);
		Map<Flag, WrappedGoal> restoredLocks = new EnumMap<>(Flag.class);
		for (String key : locks.keySet()) {
			Flag flag = Flag.valueOf(key);
			CompoundTag target = locks.getCompound(key).orElseThrow(GoalCoverage::selectorMismatch);
			if (!(target.get("goal_index") instanceof IntTag index)
				|| index.value() < 0 || index.value() >= rebuilt.size()) throw selectorMismatch();
			WrappedGoal goal = rebuilt.get(index.value());
			if (!goal.getFlags().contains(flag) || !lockIdentity(goal, index.value()).equals(target)) {
				throw selectorMismatch();
			}
			restoredLocks.put(flag, goal);
		}

		EnumSet<Flag> restoredDisabled = EnumSet.noneOf(Flag.class);
		ListTag disabledFlags = data.getList("disabled_flags").orElseThrow(GoalCoverage::selectorMismatch);
		for (var flag : disabledFlags) {
			restoredDisabled.add(Flag.valueOf(flag.asString().orElseThrow(GoalCoverage::selectorMismatch)));
		}
		if (!flags(restoredDisabled).equals(disabledFlags)) throw selectorMismatch();

		return () -> {
			for (Runnable restoreState : restoreStates) restoreState.run();
			for (int index = 0; index < rebuilt.size(); index++) running.set(rebuilt.get(index), active[index]);
			Map<Flag, WrappedGoal> currentLocks = locks(selector);
			currentLocks.clear();
			currentLocks.putAll(restoredLocks);
			EnumSet<Flag> currentDisabled = disabled(selector);
			currentDisabled.clear();
			currentDisabled.addAll(restoredDisabled);
		};
	}

	@SuppressWarnings("removal") // DoubleTag.valueOf folds negative zero.
	private static CompoundTag captureRandomLook(Goal goal) {
		CompoundTag state = new CompoundTag();
		state.put("relative_x", new DoubleTag((double) relativeLookX.get(goal)));
		state.put("relative_z", new DoubleTag((double) relativeLookZ.get(goal)));
		state.putInt("look_time", (int) lookTime.get(goal));
		return state;
	}

	private static Runnable prepareRandomLook(Goal goal, CompoundTag state) {
		if (state.size() != 3 || !(state.get("relative_x") instanceof DoubleTag x)
			|| !(state.get("relative_z") instanceof DoubleTag z)
			|| !(state.get("look_time") instanceof IntTag time)) throw selectorMismatch();
		return () -> {
			relativeLookX.set(goal, x.value());
			relativeLookZ.set(goal, z.value());
			lookTime.set(goal, time.value());
		};
	}

	private static CompoundTag lockIdentity(WrappedGoal goal, int index) {
		CompoundTag target = identity(goal);
		target.putInt("goal_index", index);
		return target;
	}

	private static CompoundTag identity(WrappedGoal goal) {
		CompoundTag identity = new CompoundTag();
		identity.putString("goal_class", goal.getGoal().getClass().getName());
		identity.putInt("priority", goal.getPriority());
		return identity;
	}

	private static ListTag flags(EnumSet<Flag> flags) {
		ListTag list = new ListTag();
		for (Flag flag : flags) list.add(StringTag.valueOf(flag.name()));
		return list;
	}

	@SuppressWarnings("unchecked")
	private static Map<Flag, WrappedGoal> locks(GoalSelector selector) {
		return (Map<Flag, WrappedGoal>) locked.get(selector);
	}

	@SuppressWarnings("unchecked")
	private static EnumSet<Flag> disabled(GoalSelector selector) {
		return (EnumSet<Flag>) disabled.get(selector);
	}

	private static IllegalStateException selectorMismatch() {
		return new IllegalStateException("goal selector mismatch");
	}

	private GoalCoverage() {
	}

	static void verify(AdapterManifest manifest) throws AdapterManifestException {
		Set<String> names = new HashSet<>();
		for (AdapterManifest.Entry entry : manifest.entries()) {
			if (!"goal".equals(entry.kind())) continue;
			requireGoal(entry.target());
			names.add(entry.target());
		}
		registered = Set.copyOf(names);
	}

	private static void requireGoal(String target) throws AdapterManifestException {
		Class<?> type;
		try {
			type = Class.forName(target, false, GoalCoverage.class.getClassLoader());
		} catch (ClassNotFoundException | LinkageError exception) {
			throw new AdapterManifestException("goal target", exception);
		}
		if (!Goal.class.isAssignableFrom(type)) {
			throw new AdapterManifestException("goal target");
		}
	}
}
