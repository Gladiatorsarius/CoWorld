package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.BegGoal;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.ai.goal.FollowMobGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.FollowPlayerRiddenEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.OcelotAttackGoal;
import net.minecraft.world.entity.ai.goal.OfferFlowerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;

import java.io.StringReader;
import java.lang.reflect.Modifier;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GoalCoverageTest {
	private static AdapterManifest load(String entries) throws AdapterManifestException {
		return AdapterManifestLoader.load(new StringReader("""
			{"schema_id":"coworld-v1","schema_version":3,"entries":%s}
			""".formatted(entries)));
	}

	private static Set<String> concreteGoals() throws Exception {
		ClassLoader loader = Goal.class.getClassLoader();
		URL url = loader.getResource("net/minecraft/world/entity/ai/goal/Goal.class");
		TreeSet<String> classes = new TreeSet<>();
		if ("jar".equals(url.getProtocol())) {
			JarFile jar = ((JarURLConnection) url.openConnection()).getJarFile();
			Enumeration<JarEntry> entries = jar.entries();
			while (entries.hasMoreElements()) {
				String name = entries.nextElement().getName();
				if (name.startsWith("net/minecraft/") && name.endsWith(".class")) {
					classes.add(name.substring(0, name.length() - 6).replace('/', '.'));
				}
			}
		} else {
			Path root = Path.of(url.toURI());
			for (int index = 0; index < 8; index++) root = root.getParent();
			Path base = root;
			try (Stream<Path> files = Files.walk(base)) {
				files.filter(path -> path.toString().endsWith(".class")).forEach(path -> {
					String name = base.relativize(path).toString();
					classes.add(name.substring(0, name.length() - 6).replace('/', '.'));
				});
			}
		}
		Set<String> goals = new TreeSet<>();
		for (String name : classes) {
			Class<?> type = Class.forName(name, false, loader);
			if (Goal.class.isAssignableFrom(type) && !Modifier.isAbstract(type.getModifiers())
				&& !type.isInterface()) {
				goals.add(type.getName());
			}
		}
		return goals;
	}

	@Test
	void restoresRunningGoalOnRebuiltSelector() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = selector(2);
		source.tick();
		GoalSelector destination = selector(2);

		GoalCoverage.restoreSelector(destination, GoalCoverage.captureSelector(source));

		assertEquals(true, destination.getAvailableGoals().iterator().next().isRunning());
	}

	@Test
	void theCapturedSelectorNamesEachGoalByItsClass() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = selector(2);

		CompoundTag state = GoalCoverage.captureSelector(source);

		CompoundTag goal = state.getList("goals").orElseThrow().getCompound(0).orElseThrow();
		assertEquals(testGoal(true).getClass().getName(), goal.getString("goal_class").orElseThrow(),
			"a captured goal is named by its class, which is how a rebuilt selector recognises it");
	}

	@Test
	void aRestoreDropsADisabledFlagTheSnapshotDoesNotCarry() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = selector(2);
		var state = GoalCoverage.captureSelector(source);
		GoalSelector destination = selector(2);
		destination.disableControlFlag(Goal.Flag.JUMP);

		GoalCoverage.restoreSelector(destination, state);

		assertEquals(state, GoalCoverage.captureSelector(destination),
			"a flag the selector had disabled before the restore and the snapshot does not carry has to be gone");
	}

	@Test
	void restoresSelectorLocksAndDisabledFlags() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = selector(2);
		source.tick();
		source.disableControlFlag(Goal.Flag.LOOK);
		GoalSelector destination = selector(2);
		var state = GoalCoverage.captureSelector(source);

		GoalCoverage.restoreSelector(destination, state);

		assertEquals(state, GoalCoverage.captureSelector(destination));
	}

	@Test
	void rejectsSelectorWithDifferentPriority() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector destination = selector(3);

		assertThrows(IllegalStateException.class, () ->
			GoalCoverage.restoreSelector(destination, GoalCoverage.captureSelector(selector(2))));
	}

	@Test
	void restoresSecondLockWithSameGoalClassAndPriority() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = duplicateSelector();
		source.tick();
		GoalSelector destination = duplicateSelector();

		GoalCoverage.restoreSelector(destination, GoalCoverage.captureSelector(source));

		assertEquals(1, GoalCoverage.captureSelector(destination).getCompound("locked_flags").orElseThrow()
			.getCompound("MOVE").orElseThrow().getIntOr("goal_index", -1));
	}

	@Test
	void rejectsLockIndexOutsideSelector() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = duplicateSelector();
		source.tick();
		var state = GoalCoverage.captureSelector(source);
		state.getCompound("locked_flags").orElseThrow().getCompound("MOVE").orElseThrow()
			.putInt("goal_index", 2);

		assertThrows(IllegalStateException.class, () -> GoalCoverage.restoreSelector(duplicateSelector(), state));
	}

	@Test
	void rejectsStaleLockAfterReaddingSameGoal() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector selector = new GoalSelector();
		Goal goal = testGoal(true);
		selector.addGoal(2, goal);
		selector.tick();
		selector.removeGoal(goal);
		selector.addGoal(2, goal);

		assertThrows(IllegalStateException.class, () -> GoalCoverage.captureSelector(selector));
	}

	@Test
	void restoresRandomLookCountdown() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		RandomLookAroundGoal source = new RandomLookAroundGoal(null);
		AdapterAccessor.field(GoalCoverage.SITE, RandomLookAroundGoal.class, "lookTime", int.class)
			.set(source, -1);
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		RandomLookAroundGoal restored = new RandomLookAroundGoal(null);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		assertFalse(restored.canContinueToUse());
	}

	@Test
	void preservesRandomLookDirectionBits() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		var x = AdapterAccessor.field(GoalCoverage.SITE, RandomLookAroundGoal.class, "relX", double.class);
		var z = AdapterAccessor.field(GoalCoverage.SITE, RandomLookAroundGoal.class, "relZ", double.class);
		RandomLookAroundGoal source = new RandomLookAroundGoal(null);
		x.set(source, -0.0);
		z.set(source, -0.75);
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		RandomLookAroundGoal restored = new RandomLookAroundGoal(null);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		assertEquals(Double.doubleToRawLongBits(-0.0), Double.doubleToRawLongBits((double) x.get(restored)));
		assertEquals(-0.75, (double) z.get(restored));
	}

	@Test
	void rejectsMissingRandomLookStateBeforeRestoring() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, new RandomLookAroundGoal(null));
		var state = GoalCoverage.captureSelector(before);
		state.getList("goals").orElseThrow().getCompound(0).orElseThrow().remove("state");
		GoalSelector after = new GoalSelector();
		after.addGoal(2, new RandomLookAroundGoal(null));

		assertThrows(IllegalStateException.class, () -> GoalCoverage.restoreSelector(after, state));
	}

	@Test
	void restoresForcedRandomStroll() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		RandomStrollGoal source = new RandomStrollGoal(null, 1.0);
		source.trigger();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		RandomStrollGoal restored = new RandomStrollGoal(null, 1.0);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		var forceTrigger = AdapterAccessor.field(GoalCoverage.SITE, RandomStrollGoal.class,
			"forceTrigger", boolean.class);
		assertEquals(true, forceTrigger.get(restored));
	}

	@Test
	void rejectsZeroRandomStrollInterval() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, new RandomStrollGoal(null, 1.0));
		var state = GoalCoverage.captureSelector(before);
		state.getList("goals").orElseThrow().getCompound(0).orElseThrow()
			.getCompound("state").orElseThrow().putInt("interval", 0);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, new RandomStrollGoal(null, 1.0));

		assertThrows(IllegalStateException.class, () -> GoalCoverage.restoreSelector(after, state));
	}

	@Test
	void restoresInheritedRandomStrollTrigger() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		var source = new WaterAvoidingRandomStrollGoal(null, 1.0);
		source.trigger();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		var restored = new WaterAvoidingRandomStrollGoal(null, 1.0);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		assertEquals(true, AdapterAccessor.field(GoalCoverage.SITE, RandomStrollGoal.class,
			"forceTrigger", boolean.class).get(restored));
	}

	@Test
	void restoresForcedReturnToVillage() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		var source = new MoveBackToVillageGoal(null, 1.0, true);
		source.trigger();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		var restored = new MoveBackToVillageGoal(null, 1.0, true);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		assertEquals(true, AdapterAccessor.field(GoalCoverage.SITE, RandomStrollGoal.class,
			"forceTrigger", boolean.class).get(restored));
	}

	@Test
	void aMergeGoalThatMergesWithoutADirectionIsRefused() throws Exception {
		GoalCoverage.verifySelectors();
		Class<?> type = Class.forName(Silverfish.class.getName() + "$SilverfishMergeWithStoneGoal");
		var constructor = type.getDeclaredConstructor(Silverfish.class);
		constructor.setAccessible(true);
		var direction = AdapterAccessor.field(GoalCoverage.SITE, type, "selectedDirection", Direction.class);
		var merge = AdapterAccessor.field(GoalCoverage.SITE, type, "doMerge", boolean.class);
		Goal source = (Goal) constructor.newInstance((Silverfish) null);
		direction.set(source, null);
		merge.set(source, true);
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);

		assertThrows(IllegalStateException.class, () -> GoalCoverage.captureSelector(before),
			"a merge goal that merges with no direction has no state to capture");
	}

	@Test
	void aRestoreThatWouldMergeWithoutADirectionIsRefused() throws Exception {
		GoalCoverage.verifySelectors();
		Class<?> type = Class.forName(Silverfish.class.getName() + "$SilverfishMergeWithStoneGoal");
		var constructor = type.getDeclaredConstructor(Silverfish.class);
		constructor.setAccessible(true);
		var direction = AdapterAccessor.field(GoalCoverage.SITE, type, "selectedDirection", Direction.class);
		var merge = AdapterAccessor.field(GoalCoverage.SITE, type, "doMerge", boolean.class);
		Goal source = (Goal) constructor.newInstance((Silverfish) null);
		direction.set(source, null);
		merge.set(source, false);
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		CompoundTag state = GoalCoverage.captureSelector(before);
		state.getList("goals").orElseThrow().getCompound(0).orElseThrow()
			.getCompound("state").orElseThrow().putBoolean("do_merge", true);

		GoalSelector after = new GoalSelector();
		after.addGoal(2, (Goal) constructor.newInstance((Silverfish) null));

		assertThrows(IllegalStateException.class, () -> GoalCoverage.restoreSelector(after, state),
			"a restore that would leave the merge goal merging with no direction has to be refused");
	}

	@ParameterizedTest
	@NullSource
	@EnumSource(value = Direction.class, names = "NORTH")
	void restoresSilverfishMergeDirection(Direction selected) throws Exception {
		GoalCoverage.verifySelectors();
		Class<?> type = Class.forName(Silverfish.class.getName() + "$SilverfishMergeWithStoneGoal");
		var constructor = type.getDeclaredConstructor(Silverfish.class);
		constructor.setAccessible(true);
		var direction = AdapterAccessor.field(GoalCoverage.SITE, type, "selectedDirection", Direction.class);
		var merge = AdapterAccessor.field(GoalCoverage.SITE, type, "doMerge", boolean.class);
		Goal source = (Goal) constructor.newInstance((Silverfish) null);
		direction.set(source, selected);
		merge.set(source, selected != null);
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		Goal restored = (Goal) constructor.newInstance((Silverfish) null);
		direction.set(restored, Direction.SOUTH);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		assertEquals(selected, direction.get(restored));
		assertEquals(selected != null, merge.get(restored));
	}

	@Test
	void resolvesSwellGoalTargetFromSnapshot() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector selector = new GoalSelector();
		selector.addGoal(2, new SwellGoal(null));
		var state = GoalCoverage.captureSelector(selector);
		var goal = state.getList("goals").orElseThrow().getCompound(0).orElseThrow();
		var targetField = new CompoundTag();
		var expected = new UUID(7L, 19L);
		EntityCapture.writeMobTarget(targetField, expected);
		goal.put("state", targetField);
		var seen = new AtomicReference<UUID>();

		assertThrows(IllegalStateException.class, () -> GoalCoverage.restoreSelector(selector, state, id -> {
			seen.set(id);
			return null;
		}));
		assertEquals(expected, seen.get());
	}

	@Test
	void restoresCaravanFollowSpeedAndCounter() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		var speed = AdapterAccessor.field(GoalCoverage.SITE, LlamaFollowCaravanGoal.class, "speedModifier", double.class);
		var counter = AdapterAccessor.field(GoalCoverage.SITE, LlamaFollowCaravanGoal.class, "distCheckCounter", int.class);
		var source = new LlamaFollowCaravanGoal(null, 2.1);
		speed.set(source, 3.15);
		counter.set(source, 17);
		GoalSelector before = new GoalSelector();
		before.addGoal(2, source);
		var restored = new LlamaFollowCaravanGoal(null, 2.1);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, restored);

		GoalCoverage.restoreSelector(after, GoalCoverage.captureSelector(before));

		assertEquals(3.15, speed.get(restored));
		assertEquals(17, counter.get(restored));
	}

	@Test
	void restoresEveryOtherGoalRunning() {
		assertTrue(GoalCoverage.restoresRunning(RandomStrollGoal.class, true));
	}

	@Test
	void declaresNoCaptureFieldsForTheFlockFollowGoal() throws Exception {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);

		var entry = manifest.entries().stream()
			.filter(candidate -> candidate.target().equals(FollowFlockLeaderGoal.class.getName()))
			.findFirst().orElseThrow();

		assertEquals(List.of(), entry.fields());
	}

	/**
	 * Every goal class whose entity reference the manifest does not capture. Restoring any of them running hands the
	 * goal a null reference that vanilla never produces, and the tick path dereferences it.
	 */
	static Stream<Class<? extends Goal>> referenceDependentGoals() throws ClassNotFoundException {
		return Stream.of(
			AvoidEntityGoal.class,
			BegGoal.class,
			BreedGoal.class,
			byName("net.minecraft.world.entity.animal.dolphin.Dolphin$DolphinSwimWithPlayerGoal"),
			FollowFlockLeaderGoal.class,
			FollowOwnerGoal.class,
			FollowParentGoal.class,
			FollowPlayerRiddenEntityGoal.class,
			LookAtPlayerGoal.class,
			MoveTowardsTargetGoal.class,
			NonTameRandomTargetGoal.class,
			OcelotAttackGoal.class,
			RangedAttackGoal.class,
			byName("net.minecraft.world.entity.monster.cubemob.SulfurCube$SulfurCubeSearchForItemsGoal"),
			TemptGoal.class);
	}

	/** A goal class the test cannot name as a literal, because the artifact declares it package-private. */
	private static Class<? extends Goal> byName(String name) throws ClassNotFoundException {
		return Class.forName(name, false, Goal.class.getClassLoader()).asSubclass(Goal.class);
	}

	@ParameterizedTest
	@MethodSource("referenceDependentGoals")
	void neverRestoresRunningGoalOnAnUncapturedEntityReference(Class<? extends Goal> type) {
		assertFalse(GoalCoverage.restoresRunning(type, true));
		assertFalse(GoalCoverage.restoresRunning(type, false));
	}

	@Test
	void keepsRestoringRunningGoalsThatTolerateAMissingReference() {
		assertEquals(true, GoalCoverage.restoresRunning(RandomLookAroundGoal.class, true));
		assertEquals(true, GoalCoverage.restoresRunning(FollowMobGoal.class, true));
		assertEquals(true, GoalCoverage.restoresRunning(LeapAtTargetGoal.class, true));
		assertEquals(true, GoalCoverage.restoresRunning(OfferFlowerGoal.class, true));
		assertEquals(false, GoalCoverage.restoresRunning(RandomLookAroundGoal.class, false));
	}

	/**
	 * The artifact ships subclasses of the listed goals. Each one inherits the dereference unless it guards the
	 * reference itself, so the rule has to follow the hierarchy: a class the rule missed would crash on restore.
	 */
	@Test
	void appliesTheRuleToEveryManifestSubclassOfAReferenceDependentGoal() throws Exception {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);
		Set<String> covered = new TreeSet<>();
		for (AdapterManifest.Entry entry : manifest.entries()) {
			if (!"goal".equals(entry.kind())) continue;
			Class<?> type = Class.forName(entry.target(), false, Goal.class.getClassLoader());
			for (Class<? extends Goal> listed : referenceDependentGoals().toList()) {
				if (listed == type || !listed.isAssignableFrom(type)) continue;
				covered.add(entry.target());
				assertFalse(GoalCoverage.restoresRunning(type, true), entry.target());
			}
		}

		assertEquals(new TreeSet<>(List.of(
			"net.minecraft.world.entity.animal.feline.Cat$CatAvoidEntityGoal",
			"net.minecraft.world.entity.animal.feline.Ocelot$OcelotAvoidEntityGoal",
			"net.minecraft.world.entity.animal.fox.Fox$FoxBreedGoal",
			"net.minecraft.world.entity.animal.fox.Fox$FoxFollowParentGoal",
			"net.minecraft.world.entity.animal.fox.Fox$FoxLookAtPlayerGoal",
			"net.minecraft.world.entity.animal.panda.Panda$PandaAvoidGoal",
			"net.minecraft.world.entity.animal.panda.Panda$PandaBreedGoal",
			"net.minecraft.world.entity.animal.feline.Cat$CatTemptGoal",
			"net.minecraft.world.entity.animal.feline.Ocelot$OcelotTemptGoal",
			"net.minecraft.world.entity.animal.panda.Panda$PandaLookAtPlayerGoal",
			"net.minecraft.world.entity.animal.rabbit.Rabbit$RabbitAvoidEntityGoal",
			"net.minecraft.world.entity.animal.turtle.Turtle$TurtleBreedGoal",
			"net.minecraft.world.entity.animal.wolf.Wolf$WolfAvoidEntityGoal",
			"net.minecraft.world.entity.ai.goal.InteractGoal",
			"net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal",
			"net.minecraft.world.entity.monster.cubemob.SulfurCube$SulfurCubeTemptGoal",
			"net.minecraft.world.entity.monster.zombie.Drowned$DrownedTridentAttackGoal",
			"net.minecraft.world.entity.ai.goal.TemptGoal$ForNonPathfinders")), covered);
	}

	/**
	 * The rule exists because of this dereference: a listed goal read without a start that filled the reference throws
	 * on the tick path. Pinning it here means a later artifact that guards the reference fails this test and the goal
	 * can leave the set.
	 */
	@Test
	void listedGoalsDereferenceTheirUncapturedReferenceOnTheTickPath() {
		var lookAt = new LookAtPlayerGoal(null, Player.class, 8.0F);
		assertThrows(NullPointerException.class, lookAt::canContinueToUse);

		var ocelot = new OcelotAttackGoal(null);
		assertThrows(NullPointerException.class, ocelot::canContinueToUse);
	}

	/**
	 * The restore side of the rule, on the state an older snapshot holds: the capture writes the flag the restore
	 * produces, so a snapshot that says such a goal is running and locks its flag reaches the restore only when another
	 * build wrote it. The restore has to drop both - the goal comes back stopped and takes no flag back.
	 */
	@Test
	void restoresReferenceDependentGoalStoppedAndUnlocked() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, new OcelotAttackGoal(null));
		WrappedGoal wrapped = before.getAvailableGoals().iterator().next();
		AdapterAccessor.field(GoalCoverage.SITE, WrappedGoal.class, "isRunning", boolean.class).set(wrapped, true);
		var state = GoalCoverage.captureSelector(before);
		var entry = state.getList("goals").orElseThrow().getCompound(0).orElseThrow();
		entry.putBoolean("running", true);
		var lock = new CompoundTag();
		lock.putString("goal_class", entry.getString("goal_class").orElseThrow());
		lock.putInt("priority", entry.getIntOr("priority", -1));
		lock.putInt("goal_index", 0);
		state.getCompound("locked_flags").orElseThrow().put("MOVE", lock);
		GoalSelector after = new GoalSelector();
		after.addGoal(2, new OcelotAttackGoal(null));

		GoalCoverage.restoreSelector(after, state);

		assertFalse(after.getAvailableGoals().iterator().next().isRunning());
		// Read the selector's own lock map, not the capture: a capture drops the lock of a stopped goal either way.
		assertEquals(0, ((java.util.Map<?, ?>) AdapterAccessor.field(GoalCoverage.SITE, GoalSelector.class,
			"lockedFlags", java.util.Map.class).get(after)).size());
	}

	/**
	 * The install compares its own recapture with the snapshot it installed and refuses the chunk when they differ. A
	 * capture that wrote the live running flag would make every install of a chunk with such a goal running disagree
	 * with itself, so the capture writes the flag the install restores, and a recapture of the install equals it.
	 */
	@Test
	void captureOfAnInstalledSelectorEqualsTheSnapshotItCameFrom() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector before = new GoalSelector();
		before.addGoal(2, new OcelotAttackGoal(null));
		WrappedGoal wrapped = before.getAvailableGoals().iterator().next();
		AdapterAccessor.field(GoalCoverage.SITE, WrappedGoal.class, "isRunning", boolean.class).set(wrapped, true);
		var snapshot = GoalCoverage.captureSelector(before);
		assertFalse(snapshot.getList("goals").orElseThrow().getCompound(0).orElseThrow()
			.getBoolean("running").orElseThrow());
		GoalSelector after = new GoalSelector();
		after.addGoal(2, new OcelotAttackGoal(null));

		GoalCoverage.restoreSelector(after, snapshot);

		assertEquals(snapshot, GoalCoverage.captureSelector(after));
	}

	private static GoalSelector duplicateSelector() {
		GoalSelector selector = new GoalSelector();
		selector.addGoal(2, testGoal(false));
		selector.addGoal(2, testGoal(true));
		return selector;
	}

	private static GoalSelector selector(int priority) {
		GoalSelector selector = new GoalSelector();
		selector.addGoal(priority, testGoal(true));
		return selector;
	}

	private static Goal testGoal(boolean canStart) {
		Goal goal = new Goal() {
			@Override
			public boolean canUse() {
				return canStart;
			}
		};
		goal.setFlags(EnumSet.of(Goal.Flag.MOVE));
		return goal;
	}

	@Test
	void shippedManifestCoversEveryConcreteGoal() throws Exception {
		AdapterManifest manifest = AdapterManifestLoader.loadResource(SnapshotAdapter.MANIFEST_RESOURCE);
		Set<String> declared = manifest.entries().stream()
			.filter(entry -> "goal".equals(entry.kind()))
			.map(AdapterManifest.Entry::target)
			.collect(Collectors.toSet());
		Set<String> found = concreteGoals();

		assertFalse(found.isEmpty());
		assertEquals(Set.of(), found.stream().filter(name -> !declared.contains(name))
			.collect(Collectors.toSet()));
	}

	@Test
	void acceptsConcreteGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"net.minecraft.world.entity.ai.goal.BegGoal","fields":[]}]
			""");

		GoalCoverage.verifyCoverage(manifest);
	}

	@Test
	void acceptsAbstractGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"net.minecraft.world.entity.ai.goal.MoveToBlockGoal","fields":[]}]
			""");

		GoalCoverage.verifyCoverage(manifest);
	}

	@Test
	void rejectsNonGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"java.lang.String","fields":[]}]
			""");

		assertEquals("goal target", assertThrows(AdapterManifestException.class,
			() -> GoalCoverage.verifyCoverage(manifest)).reason());
	}

	@Test
	void rejectsUnknownGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"no.such.Goal","fields":[]}]
			""");

		assertEquals("goal target", assertThrows(AdapterManifestException.class,
			() -> GoalCoverage.verifyCoverage(manifest)).reason());
	}
}
