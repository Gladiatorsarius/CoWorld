package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.FollowFlockLeaderGoal;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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

	/**
	 * The schooling fish that killed a child server: a running {@code FollowFlockLeaderGoal} carries no leader of its
	 * own, so it comes back stopped instead of running on nothing.
	 */
	@Test
	void restartsAFlockFollowInsteadOfRestoringItRunning() {
		assertFalse(GoalCoverage.restoresRunning(FollowFlockLeaderGoal.class, true));
	}

	@Test
	void keepsAStoppedFlockFollowStopped() {
		assertFalse(GoalCoverage.restoresRunning(FollowFlockLeaderGoal.class, false));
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
	 * What the install relies on: it recaptures the chunk it just restored and compares the rows byte for byte, so a
	 * snapshot has to record what a restore produces rather than what the source is running.
	 */
	@Test
	void captureOfAnInstalledSelectorEqualsTheSnapshotItCameFrom() throws AdapterAccessor.Mismatch {
		GoalCoverage.verifySelectors();
		GoalSelector source = new GoalSelector();
		source.addGoal(1, new RandomStrollGoal(null, 1.0));
		source.addGoal(2, testGoal(true));
		for (WrappedGoal goal : source.getAvailableGoals()) runningFlag().set(goal, true);
		var snapshot = GoalCoverage.captureSelector(source);
		GoalSelector installed = new GoalSelector();
		installed.addGoal(1, new RandomStrollGoal(null, 1.0));
		installed.addGoal(2, testGoal(true));

		GoalCoverage.restoreSelector(installed, snapshot);

		assertEquals(snapshot, GoalCoverage.captureSelector(installed));
	}

	private static AdapterAccessor.FieldAccessor runningFlag() throws AdapterAccessor.Mismatch {
		return AdapterAccessor.field(GoalCoverage.SITE, WrappedGoal.class, "isRunning", boolean.class);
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

		GoalCoverage.verify(manifest);
	}

	@Test
	void acceptsAbstractGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"net.minecraft.world.entity.ai.goal.MoveToBlockGoal","fields":[]}]
			""");

		GoalCoverage.verify(manifest);
	}

	@Test
	void rejectsNonGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"java.lang.String","fields":[]}]
			""");

		assertEquals("goal target", assertThrows(AdapterManifestException.class,
			() -> GoalCoverage.verify(manifest)).reason());
	}

	@Test
	void rejectsUnknownGoalTarget() throws AdapterManifestException {
		AdapterManifest manifest = load("""
			[{"kind":"goal","target":"no.such.Goal","fields":[]}]
			""");

		assertEquals("goal target", assertThrows(AdapterManifestException.class,
			() -> GoalCoverage.verify(manifest)).reason());
	}
}
