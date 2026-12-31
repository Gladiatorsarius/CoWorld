package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import gladiatorsarius.coworld.common.log.CoWorldLog;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BegGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.FollowPlayerRiddenEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.OcelotAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.monster.Silverfish;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/** Validates the manifest's goal registry against the pinned artifact at startup. */
final class GoalCoverage {
	static final int SITE = 9;
	private static final String SILVERFISH_MERGE = Silverfish.class.getName() + "$SilverfishMergeWithStoneGoal";
	/**
	 * Goals whose running state is never restored, because the entity reference they run on is not part of the goal.
	 *
	 * <p>Twelve of these goals keep the entity they act on in a field of their own that the manifest does not capture,
	 * and dereference it on the tick path with no null check at all. Vanilla only ever reaches such a goal running
	 * after a {@code start()} that filled the field, so a goal restored running from a snapshot runs on {@code null}
	 * and throws: a child server died on a restored school this way (NPE in {@code AbstractSchoolingFish.stopFollowing}
	 * from {@code FollowFlockLeaderGoal.stop}, client-gametest run 52971264153). The reference cannot be rebound at
	 * install either: every entity of a snapshot is created before any of them is in the level, and the level still
	 * holds the copies the install is replacing, so a lookup there names an entity that is about to be discarded.
	 *
	 * <p>Three more are in the set although their own code guards the reference. {@code FollowPlayerRiddenEntityGoal}
	 * and {@code Dolphin$DolphinSwimWithPlayerGoal} open their own {@code canContinueToUse} with a null check on it, so
	 * a restored-running instance is stopped by the selector's sweep instead of throwing, and
	 * {@code SulfurCube$SulfurCubeSearchForItemsGoal} has no {@code canContinueToUse} of its own at all, so the
	 * inherited default calls its {@code canUse} every tick, which fills the field or stops the goal. They stay in the
	 * set because the safe direction costs one tick of restart delay and nothing else.
	 *
	 * <p>{@code FollowMobGoal}, {@code LeapAtTargetGoal}, {@code OfferFlowerGoal}, {@code Cat$CatRelaxOnOwnerGoal},
	 * {@code Raider$ObtainRaidLeaderBannerGoal}, {@code Enderman$EndermanLookForPlayerGoal} and most of the target
	 * goals ({@code TargetGoal} and its subclasses, whose {@code canContinueToUse} falls back to a null check) keep a
	 * reference too and stay out of this set: they null-check it, or they only read it in {@code start()}.
	 * {@code NonTameRandomTargetGoal} is the exception among them: its own {@code canContinueToUse} hands the inherited
	 * target to {@code TargetingConditions.test}, where the only null guard is on the mob and the target is dereferenced
	 * before any branch. See {@code docs/adapter.md}.
	 *
	 * <p>The rule follows the class hierarchy. A subclass that inherits the dereference crashes the same way, and the
	 * artifact has several ({@code Fox$FoxFollowParentGoal}, the breed, look-at, avoid and tempt subclasses); one that
	 * guards the reference itself comes back stopped as well, which only costs it the tick vanilla needs to restart it.
	 * Two listed classes are package-private in the artifact, so they join by name: the dolphin swim-with-player goal and
	 * the sulfur cube item-search goal.
	 */
	private static final Set<Class<? extends Goal>> RESTARTS_INSTEAD_OF_RUNNING = Set.of(
		AvoidEntityGoal.class,
		BegGoal.class,
		BreedGoal.class,
		FollowFlockLeaderGoal.class,
		FollowOwnerGoal.class,
		FollowParentGoal.class,
		FollowPlayerRiddenEntityGoal.class,
		LookAtPlayerGoal.class,
		MoveTowardsTargetGoal.class,
		NonTameRandomTargetGoal.class,
		OcelotAttackGoal.class,
		RangedAttackGoal.class,
		TemptGoal.class);
	/**
	 * The listed classes that are package-private in the artifact, so they cannot be named as a class literal here.
	 * They join the rule by name, and the rule walks the superclass chain, so their subclasses inherit it as well.
	 */
	private static final Set<String> RESTARTS_INSTEAD_OF_RUNNING_NAMES = Set.of(
		"net.minecraft.world.entity.animal.dolphin.Dolphin$DolphinSwimWithPlayerGoal",
		"net.minecraft.world.entity.monster.cubemob.SulfurCube$SulfurCubeSearchForItemsGoal");
	private static FieldAccessor goals;
	private static FieldAccessor targets;
	private static FieldAccessor running;
	private static FieldAccessor locked;
	private static FieldAccessor disabled;
	private static Map<String, List<GoalField>> overlays = Map.of();
	private static boolean verified;
	private static volatile Set<String> registered = Set.of();

	/**
	 * Whether a captured running goal of this class comes back running. The rule is the goal's class, because the
	 * reference it would run on belongs to the goal's class and not to its captured state. A subclass of a listed
	 * class inherits the rule: it inherits the dereference with it.
	 */
	static boolean restoresRunning(Class<?> goalClass, boolean capturedRunning) {
		if (!capturedRunning) return false;
		if (carriesAnEntityReference(goalClass)) return false;
		for (Class<?> type = goalClass; type != null; type = type.getSuperclass()) {
			if (RESTARTS_INSTEAD_OF_RUNNING.contains(type)) return false;
			if (RESTARTS_INSTEAD_OF_RUNNING_NAMES.contains(type.getName())) return false;
		}
		return true;
	}

	/**
	 * Whether a goal keeps an entity it acts on in a field of its own, which the snapshot carries as a UUID. Such a
	 * goal is restored stopped: the destination resolves that UUID among the entities the snapshot itself carries, so
	 * the reference can come back null, and a goal running on a null target throws on its tick path or silently stops
	 * the wrong way. The capture writes the stopped flag this produces, so the install's recapture agrees with the
	 * snapshot it installed; vanilla restarts the goal through {@code canUse} one tick later.
	 */
	static boolean carriesAnEntityReference(Class<?> goalClass) {
		try {
			verifySelectors();
		} catch (AdapterAccessor.Mismatch mismatch) {
			throw new IllegalStateException("goal coverage access unavailable", mismatch);
		}
		for (Class<?> type = goalClass; type != null; type = type.getSuperclass()) {
			var fields = overlays.get(type.getName());
			if (fields == null) continue;
			for (var field : fields) {
				if (field.entityReference()) return true;
			}
		}
		return false;
	}

	static synchronized void verifySelectors() throws AdapterAccessor.Mismatch {
		if (verified) return;
		goals = AdapterAccessor.field(SITE, Mob.class, "goalSelector", GoalSelector.class);
		targets = AdapterAccessor.field(SITE, Mob.class, "targetSelector", GoalSelector.class);
		running = AdapterAccessor.field(SITE, WrappedGoal.class, "isRunning", boolean.class);
		locked = AdapterAccessor.field(SITE, GoalSelector.class, "lockedFlags", Map.class);
		disabled = AdapterAccessor.field(SITE, GoalSelector.class, "disabledFlags", EnumSet.class);
		List<GoalField> stroll = List.of(
			field(RandomStrollGoal.class, "wantedX", double.class, "wanted_x"),
			field(RandomStrollGoal.class, "wantedY", double.class, "wanted_y"),
			field(RandomStrollGoal.class, "wantedZ", double.class, "wanted_z"),
			field(RandomStrollGoal.class, "interval", int.class, "interval"),
			field(RandomStrollGoal.class, "forceTrigger", boolean.class, "force_trigger"));
		Map<String, List<GoalField>> mappings = new HashMap<>(Map.of(
			RandomLookAroundGoal.class.getName(), List.of(
				field(RandomLookAroundGoal.class, "relX", double.class, "relative_x"),
				field(RandomLookAroundGoal.class, "relZ", double.class, "relative_z"),
				field(RandomLookAroundGoal.class, "lookTime", int.class, "look_time")),
			RandomStrollGoal.class.getName(), stroll,
			GolemRandomStrollInVillageGoal.class.getName(), stroll,
			RandomSwimmingGoal.class.getName(), stroll,
			WaterAvoidingRandomFlyingGoal.class.getName(), stroll,
			WaterAvoidingRandomStrollGoal.class.getName(), stroll,
			"net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal", stroll,
			"net.minecraft.world.entity.animal.fish.AbstractFish$FishSwimGoal", stroll,
			"net.minecraft.world.entity.animal.parrot.Parrot$ParrotWanderGoal", stroll,
			"net.minecraft.world.entity.animal.turtle.Turtle$TurtleRandomStrollGoal", stroll));
		Class<? extends Goal> silverfish = Arrays.stream(Silverfish.class.getDeclaredClasses())
			.filter(type -> type.getName().equals(SILVERFISH_MERGE))
			.findFirst().orElseThrow(GoalCoverage::selectorMismatch).asSubclass(Goal.class);
		List<GoalField> merge = new ArrayList<>(stroll);
		merge.add(field(silverfish, "selectedDirection", Direction.class, "selected_direction"));
		merge.add(field(silverfish, "doMerge", boolean.class, "do_merge"));
		mappings.put(SILVERFISH_MERGE, List.copyOf(merge));
		mappings.put(SwellGoal.class.getName(), List.of(field(SwellGoal.class, "target", LivingEntity.class, "target")));
		mappings.put(LlamaFollowCaravanGoal.class.getName(), List.of(
			field(LlamaFollowCaravanGoal.class, "speedModifier", double.class, "speed_modifier"),
			field(LlamaFollowCaravanGoal.class, "distCheckCounter", int.class, "distance_check_counter")));
		overlays = Map.copyOf(mappings);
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

	static Runnable prepareSelectors(Mob mob, CompoundTag data, Function<UUID, ? extends Entity> lookup) {
		GoalSelector goalSelector = (GoalSelector) goals.get(mob);
		GoalSelector targetSelector = (GoalSelector) targets.get(mob);
		requireRegistered(goalSelector, mob);
		requireRegistered(targetSelector, mob);
		Runnable restoreGoals = prepareSelector(goalSelector,
			data.getCompound("goal_selector").orElseThrow(GoalCoverage::selectorMismatch), lookup);
		Runnable restoreTargets = prepareSelector(targetSelector,
			data.getCompound("target_selector").orElseThrow(GoalCoverage::selectorMismatch), lookup);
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
			// The snapshot records what a restore produces, not what the source is running: the install recaptures the
			// chunk it just restored and compares the rows byte for byte, so a flag captured as running and restored
			// stopped would refuse the install of its own snapshot.
			entry.putBoolean("running", restoresRunning(goal.getGoal().getClass(), goal.isRunning()));
			List<GoalField> fields = overlays.get(goal.getGoal().getClass().getName());
			if (fields != null) {
				CompoundTag state = new CompoundTag();
				for (GoalField field : fields) {
					Tag value = field.capture(goal.getGoal());
					if (value != null) state.put(field.key(), value);
				}
				validateMergeState(goal.getGoal(), state);
				entry.put("state", state);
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
			// The same rule as the entry above: a goal the snapshot records stopped holds no flag in the snapshot.
			if (!restoresRunning(goal.getGoal().getClass(), goal.isRunning())) continue;
			locks.put(lock.getKey().name(), lockIdentity(goal, index));
		}
		data.put("locked_flags", locks);
		data.put("disabled_flags", flags(disabled(selector)));
		return data;
	}

	static void restoreSelector(GoalSelector selector, CompoundTag data) {
		restoreSelector(selector, data, id -> null);
	}

	static void restoreSelector(GoalSelector selector, CompoundTag data, Function<UUID, ? extends Entity> lookup) {
		prepareSelector(selector, data, lookup).run();
	}

	private static Runnable prepareSelector(GoalSelector selector, CompoundTag data,
											Function<UUID, ? extends Entity> lookup) {
		List<WrappedGoal> rebuilt = new ArrayList<>(selector.getAvailableGoals());
		ListTag entries = data.getList("goals").orElseThrow(GoalCoverage::selectorMismatch);
		if (rebuilt.size() != entries.size()) throw selectorMismatch();
		boolean[] active = new boolean[rebuilt.size()];
		boolean[] restoredRunning = new boolean[rebuilt.size()];
		List<Runnable> restoreStates = new ArrayList<>();
		for (int index = 0; index < rebuilt.size(); index++) {
			WrappedGoal goal = rebuilt.get(index);
			CompoundTag entry = entries.getCompound(index).orElseThrow(GoalCoverage::selectorMismatch);
			CompoundTag expected = identity(goal);
			expected.put("flags", flags(goal.getFlags()));
			active[index] = entry.getBoolean("running").orElseThrow(GoalCoverage::selectorMismatch);
			restoredRunning[index] = restoresRunning(goal.getGoal().getClass(), active[index]);
			expected.putBoolean("running", active[index]);
			List<GoalField> fields = overlays.get(goal.getGoal().getClass().getName());
			if (fields != null) {
				CompoundTag state = entry.getCompound("state").orElseThrow(GoalCoverage::selectorMismatch);
				validateMergeState(goal.getGoal(), state);
				int present = 0;
				for (GoalField field : fields) {
					Tag value = state.get(field.key());
					if (value != null) present++;
					Restore restore = field.prepare(goal.getGoal(), value, lookup);
					restoreStates.add(restore.apply());
					// The snapshot may have been written before this rule, so a goal whose reference did not resolve is
					// stopped here rather than trusted to the flag it carries.
					if (!restore.mayRun()) restoredRunning[index] = false;
				}
				if (state.size() != present) throw selectorMismatch();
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
			// A lock is what a running goal holds on its flags, so a goal that comes back stopped takes none back.
			if (!restoredRunning[index.value()]) continue;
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
			for (int index = 0; index < rebuilt.size(); index++) running.set(rebuilt.get(index), restoredRunning[index]);
			Map<Flag, WrappedGoal> currentLocks = locks(selector);
			currentLocks.clear();
			currentLocks.putAll(restoredLocks);
			EnumSet<Flag> currentDisabled = disabled(selector);
			currentDisabled.clear();
			currentDisabled.addAll(restoredDisabled);
		};
	}

	private static void validateMergeState(Goal goal, CompoundTag state) {
		if (goal.getClass().getName().equals(SILVERFISH_MERGE)
			&& ByteTag.valueOf(true).equals(state.get("do_merge")) && !state.contains("selected_direction")) {
			throw selectorMismatch();
		}
	}

	private static GoalField field(Class<? extends Goal> owner, String member, Class<?> type, String key)
		throws AdapterAccessor.Mismatch {
		return new GoalField(key, type, AdapterAccessor.field(SITE, owner, member, type));
	}

	private record GoalField(String key, Class<?> type, FieldAccessor accessor) {
		/** Whether this field holds an entity the goal acts on, which the snapshot carries as a UUID. */
		boolean entityReference() {
			return type == LivingEntity.class;
		}

		@SuppressWarnings("removal") // DoubleTag.valueOf folds negative zero.
		Tag capture(Goal goal) {
			return switch (accessor.get(goal)) {
				case Double value -> new DoubleTag(value);
				case Integer value -> IntTag.valueOf(checkedInt(value));
				case Boolean value -> ByteTag.valueOf(value);
				case Direction direction -> StringTag.valueOf(direction.name());
				case LivingEntity target -> EntityCapture.uuidTag(target.getUUID());
				case null -> {
					if (type != Direction.class && type != LivingEntity.class) throw selectorMismatch();
					yield null;
				}
				default -> throw selectorMismatch();
			};
		}

		Restore prepare(Goal goal, Tag tag, Function<UUID, ? extends Entity> lookup) {
			Object value;
			if (type == double.class && tag instanceof DoubleTag number) value = number.value();
			else if (type == int.class && tag instanceof IntTag number) value = checkedInt(number.value());
			else if (type == boolean.class && tag instanceof ByteTag flag
				&& (flag.value() == 0 || flag.value() == 1)) value = flag.value() == 1;
			else if (type == Direction.class && tag instanceof StringTag direction) {
				value = Direction.valueOf(direction.value());
			} else if (type == Direction.class && tag == null) value = null;
			else if (type == LivingEntity.class) value = EntityCapture.resolveLooseTarget(tag, lookup);
			else throw selectorMismatch();
			// A captured reference the destination does not hold comes back null, and a goal that acts on it may not
			// come back running: vanilla reaches such a goal running only after a start() that filled the field, so a
			// restored-running instance runs on null and throws on its tick path (adapter.md's rule).
			boolean carried = !entityReference() || tag == null || value != null;
			return new Restore(() -> accessor.set(goal, value), carried);
		}

		private int checkedInt(int value) {
			if ("interval".equals(key) && value <= 0) throw selectorMismatch();
			return value;
		}
	}

	/** One field's restore: what it writes, and whether a goal carrying it may come back running. */
	private record Restore(Runnable apply, boolean mayRun) {}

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
