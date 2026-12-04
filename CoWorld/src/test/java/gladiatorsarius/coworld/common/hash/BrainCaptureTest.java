package gladiatorsarius.coworld.common.hash;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.memory.MemoryMap;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.DummySensor;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.schedule.Activity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BrainCaptureTest {
	@BeforeAll
	static void bootstrapRegistries() throws AdapterAccessor.Mismatch {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		BrainCapture.verify();
	}

	@Test
	void vanillaBrainRoundTripLosesActiveActivities() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.getActiveActivities().add(Activity.WORK);

		assertNotEquals(source.getActiveActivities(), vanillaRoundTrip(source).getActiveActivities());
	}

	@Test
	void vanillaBrainRoundTripLosesScheduleUpdateTime() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		Field schedule = field(Brain.class, "lastScheduleUpdate");
		schedule.setLong(source, 123L);

		assertNotEquals(123L, schedule.getLong(vanillaRoundTrip(source)));
	}

	@Test
	void vanillaBrainRoundTripLosesSensorCountdown() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		Field countdown = field(Sensor.class, "timeToTick");
		countdown.setLong(sensor(source), 17L);

		assertNotEquals(17L, countdown.getLong(sensor(vanillaRoundTrip(source))));
	}

	@Test
	void vanillaBrainRoundTripLosesAttackCooldownMemory() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.setMemory(MemoryModuleType.ATTACK_COOLING_DOWN, true);

		assertEquals(false, vanillaRoundTrip(source).hasMemoryValue(MemoryModuleType.ATTACK_COOLING_DOWN));
	}

	@Test
	void restoresAttackCooldownAndItsRemainingLifetime() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.setMemoryWithExpiry(MemoryModuleType.ATTACK_COOLING_DOWN, true, 17);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(true, restored.getMemory(MemoryModuleType.ATTACK_COOLING_DOWN).orElseThrow());
		assertEquals(17, restored.getTimeUntilExpiry(MemoryModuleType.ATTACK_COOLING_DOWN));
	}

	@Test
	void appliesTheCooldownLifetimeValidatedDuringPrepare() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.setMemoryWithExpiry(MemoryModuleType.ATTACK_COOLING_DOWN, true, 17);
		TestBrain restored = vanillaRoundTrip(source);
		CompoundTag data = BrainCapture.capture(source);
		Runnable apply = BrainCapture.prepare(restored, data, key -> null);
		data.getCompound("attack_cooling_down").orElseThrow().putLong("ttl", 99);

		apply.run();

		assertEquals(17, restored.getTimeUntilExpiry(MemoryModuleType.ATTACK_COOLING_DOWN));
	}

	@Test
	void restoresUnreachableTargetTimestamp() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.setMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, 123L);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(123L, restored.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElseThrow());
	}

	@Test
	void restoresPreciseBlockLookTarget() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var position = new net.minecraft.world.phys.Vec3(-1.25, 3.125, 9.875);
		source.setMemory(MemoryModuleType.LOOK_TARGET, new net.minecraft.world.entity.ai.behavior.BlockPosTracker(position));
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(position, restored.getMemory(MemoryModuleType.LOOK_TARGET).orElseThrow().currentPosition());
	}

	@Test
	void restoresBlockWalkTargetParameters() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var position = new net.minecraft.world.phys.Vec3(-1.25, 3.125, 9.875);
		source.setMemory(MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(
			new net.minecraft.world.entity.ai.behavior.BlockPosTracker(position), 0.75F, 4));
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		var walk = restored.getMemory(MemoryModuleType.WALK_TARGET).orElseThrow();
		assertEquals(position, walk.getTarget().currentPosition());
		assertEquals(0.75F, walk.getSpeedModifier());
		assertEquals(4, walk.getCloseEnoughDist());
	}

	@Test
	void resolvesFirstSensorEntryBeforeDecliningMissingReference() {
		TestBrain brain = new TestBrain(MemoryMap.EMPTY);
		CompoundTag snapshot = BrainCapture.capture(brain);
		var first = new java.util.UUID(0, 4);
		var second = new java.util.UUID(0, 2);
		net.minecraft.nbt.ListTag values = new net.minecraft.nbt.ListTag();
		values.add(EntityCapture.uuidTag(first));
		values.add(EntityCapture.uuidTag(second));
		CompoundTag memory = new CompoundTag();
		memory.put("value", values);
		memory.putLong("ttl", 9);
		CompoundTag memories = new CompoundTag();
		memories.put("minecraft:mobs", memory);
		snapshot.put("entity_memories", memories);
		var requested = new java.util.ArrayList<java.util.UUID>();

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(brain, snapshot, id -> {
			requested.add(id);
			return null;
		}));
		assertEquals(List.of(first), requested);
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.MethodSource("villagerBehaviorsWithBaseTiming")
	void restoresBaseTimingForVillagerBehaviors(net.minecraft.world.entity.ai.behavior.Behavior<?> behavior) throws Exception {
		var timestamp = field(Behavior.class, "endTimestamp");

		TimedBehaviorCapture.resume(behavior, 91L).run();

		assertEquals(91L, timestamp.getLong(behavior));
		assertEquals(Behavior.Status.RUNNING, behavior.getStatus());
	}

	private static java.util.stream.Stream<net.minecraft.world.entity.ai.behavior.Behavior<?>> villagerBehaviorsWithBaseTiming() {
		return java.util.stream.Stream.of(
			new net.minecraft.world.entity.ai.behavior.VillagerPanicTrigger(),
			new net.minecraft.world.entity.ai.behavior.GoToPotentialJobSite(0.5F),
			new net.minecraft.world.entity.ai.behavior.Swim<>(0.5F),
			new net.minecraft.world.entity.ai.behavior.LookAtTargetSink(1, 2));
	}

	@Test
	void rejectsVillagerCaptureWhileTheLocalRaidIsStillLive() {
		var raid = new net.minecraft.world.entity.raid.Raid(net.minecraft.core.BlockPos.ZERO,
			net.minecraft.world.Difficulty.NORMAL);

		assertThrows(IllegalStateException.class, () -> EntityCapture.requireServerOwnedRaidBoundary(raid));
	}

	@Test
	void restoresTriggerGateShuffleRandomWithoutInvokingItsChildren() throws Exception {
		var source = new OneShotFixture(null, null);
		var destination = new OneShotFixture(null, null);
		var sourceChild = new OneShotFixture("interact_with", null);
		var destinationChild = new OneShotFixture("interact_with", null);
		var sourceList = new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>().add(sourceChild, 1);
		var destinationList = new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>().add(destinationChild, 1);
		source.coworld$bindTriggerGate(sourceList);
		destination.coworld$bindTriggerGate(destinationList);
		sourceList.shuffle();

		CompoundTag snapshot = CompositeBehaviorCapture.capture(source, source.coworld$initialBehaviorOrder());
		CompositeBehaviorCapture.prepare(destination, destination.coworld$initialBehaviorOrder(), snapshot).run();

		assertEquals(snapshot.get("random"),
			CompositeBehaviorCapture.capture(destination, destination.coworld$initialBehaviorOrder()).get("random"));
	}

	@Test
	void resolvesTheWantedItemAsAnEntityReference() {
		TestBrain brain = new TestBrain(MemoryMap.EMPTY);
		CompoundTag snapshot = BrainCapture.capture(brain);
		var item = new java.util.UUID(0, 29);
		var memory = new CompoundTag();
		memory.put("value", EntityCapture.uuidTag(item));
		memory.putLong("ttl", 9L);
		var memories = new CompoundTag();
		memories.put("minecraft:nearest_visible_wanted_item", memory);
		snapshot.put("entity_memories", memories);
		var requested = new java.util.ArrayList<java.util.UUID>();

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(brain, snapshot, id -> {
			requested.add(id);
			return null;
		}));
		assertEquals(List.of(item), requested);
	}

	@Test
	void preservesZeroPiglinSensorCount() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.setMemory(MemoryModuleType.VISIBLE_ADULT_PIGLIN_COUNT, 0);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(0, restored.getMemory(MemoryModuleType.VISIBLE_ADULT_PIGLIN_COUNT).orElseThrow());
	}

	@Test
	void preservesHoglinSensorCountLifetime() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.setMemoryWithExpiry(MemoryModuleType.VISIBLE_ADULT_HOGLIN_COUNT, 2, 19L);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(19L, restored.getTimeUntilExpiry(MemoryModuleType.VISIBLE_ADULT_HOGLIN_COUNT));
	}

	@Test
	void preservesArmadilloPeekCountdown() throws Exception {
		var source = new net.minecraft.world.entity.animal.armadillo.ArmadilloAi.ArmadilloBallUp();
		var restored = new net.minecraft.world.entity.animal.armadillo.ArmadilloAi.ArmadilloBallUp();
		var timer = field(source.getClass(), "nextPeekTimer");
		timer.setInt(source, 53);

		TimedBehaviorCapture.preparePersistent(restored, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(53, timer.getInt(restored));
	}

	@Test
	void capturesArmadilloMovementSinkSubclass() throws Exception {
		var type = Class.forName("net.minecraft.world.entity.animal.armadillo.ArmadilloAi$1");
		var constructor = type.getDeclaredConstructor();
		constructor.setAccessible(true);
		var sink = (net.minecraft.world.entity.ai.behavior.MoveToTargetSink) constructor.newInstance();
		var source = new MovementBrain(false);
		source.addActivity(Activity.CORE, ImmutableList.of(Pair.of(1, sink)), Set.of(), Set.of());
		field(Behavior.class, "status").set(sink, Behavior.Status.RUNNING);

		assertEquals(true, BrainCapture.capture(source).getCompound("move_to_target_sink").orElseThrow().getBooleanOr("running", false));
	}

	@Test
	void restoresSleepRetryTimeEvenWhenStopped() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.SleepInBed();
		var restored = new net.minecraft.world.entity.ai.behavior.SleepInBed();
		Field retry = field(net.minecraft.world.entity.ai.behavior.SleepInBed.class, "nextOkStartTime");
		retry.setLong(source, 71L);

		TimedBehaviorCapture.preparePersistent(restored, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(71L, retry.getLong(restored));
	}

	@Test
	void resolvesTheBreedingPartnerBeforeAcceptingTheSnapshot() {
		TestBrain brain = new TestBrain(MemoryMap.EMPTY);
		CompoundTag snapshot = BrainCapture.capture(brain);
		var partner = new java.util.UUID(0, 27);
		var memory = new CompoundTag();
		memory.put("value", EntityCapture.uuidTag(partner));
		memory.putLong("ttl", 9L);
		var memories = new CompoundTag();
		memories.put("minecraft:breed_target", memory);
		snapshot.put("entity_memories", memories);
		var requested = new java.util.ArrayList<java.util.UUID>();

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(brain, snapshot, id -> {
			requested.add(id);
			return null;
		}));
		assertEquals(List.of(partner), requested);
	}

	@Test
	void restoresVillagerBreedingDeadline() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.VillagerMakeLove();
		var restored = new net.minecraft.world.entity.ai.behavior.VillagerMakeLove();
		Field birth = field(net.minecraft.world.entity.ai.behavior.VillagerMakeLove.class, "birthTimestamp");
		birth.setLong(source, 149L);

		TimedBehaviorCapture.preparePersistent(restored, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(149L, birth.getLong(restored));
	}

	@Test
	void restoresInheritedComposterLastCheck() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.WorkAtComposter();
		var restored = new net.minecraft.world.entity.ai.behavior.WorkAtComposter();
		Field lastCheck = field(net.minecraft.world.entity.ai.behavior.WorkAtPoi.class, "lastCheck");
		lastCheck.setLong(source, 83L);

		TimedBehaviorCapture.preparePersistent(restored, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(83L, lastCheck.getLong(restored));
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.ValueSource(strings = {"interact_with", "baby_follow_adult", "random_stroll", "walk_from_look_target", "entity_look_target"})
	void restoresRunningOneShotWithoutReplayingItsTrigger(String kind) throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		OneShotFixture interaction = new OneShotFixture(kind, null);
		field(net.minecraft.world.entity.ai.behavior.OneShot.class, "status").set(interaction, Behavior.Status.RUNNING);
		source.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, interaction)), Set.of(), Set.of());
		TestBrain restored = vanillaRoundTrip(source);
		OneShotFixture destination = new OneShotFixture(kind, null);
		restored.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, destination)), Set.of(), Set.of());

		restoreOverlay(source, restored);

		assertEquals(Behavior.Status.RUNNING, destination.getStatus());
	}

	@Test
	void restoresLookTargetTickerWhileStopped() throws Exception {
		var source = new OneShotFixture(null, null);
		var destination = new OneShotFixture(null, null);
		var interval = net.minecraft.util.valueproviders.UniformInt.of(4, 9);
		var sourceTicker = new net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker(interval);
		var destinationTicker = new net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker(interval);
		source.coworld$bindLookTicker(sourceTicker);
		destination.coworld$bindLookTicker(destinationTicker);
		var countdown = field(sourceTicker.getClass(), "ticksUntilNextStart");
		countdown.setInt(sourceTicker, 7);

		OneShotCapture.prepare(destination, OneShotCapture.capture(source)).run();

		assertEquals(7, countdown.getInt(destinationTicker));
	}

	@Test
	void restoresPoiStrollCooldownEvenWhenTheBehaviorIsStopped() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		OneShotFixture stroll = new OneShotFixture();
		stroll.cooldown.setValue(183L);
		source.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, stroll)), Set.of(), Set.of());
		TestBrain restored = vanillaRoundTrip(source);
		OneShotFixture destination = new OneShotFixture();
		restored.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, destination)), Set.of(), Set.of());

		restoreOverlay(source, restored);

		assertEquals(183L, destination.cooldown.longValue());
	}

	private static final class OneShotFixture extends net.minecraft.world.entity.ai.behavior.OneShot<LivingEntity>
		implements OneShotAccess, TriggerGateAccess {
		final org.apache.commons.lang3.mutable.MutableLong cooldown;
		String kind;
		private net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker lookTicker;

		private net.minecraft.world.entity.ai.behavior.ShufflingList<?> triggerGate;
		private List<?> initial;

		@Override
		public void coworld$bindTriggerGate(net.minecraft.world.entity.ai.behavior.ShufflingList<?> list) {
			triggerGate = list;
			initial = list.stream().toList();
		}

		@Override
		public net.minecraft.world.entity.ai.behavior.ShufflingList<?> coworld$triggerGate() {
			return triggerGate;
		}

		@Override
		public List<?> coworld$initialBehaviorOrder() {
			return initial;
		}

		OneShotFixture() {
			this("stroll_around_poi", new org.apache.commons.lang3.mutable.MutableLong());
		}

		OneShotFixture(String kind, org.apache.commons.lang3.mutable.MutableLong cooldown) {
			this.kind = kind;
			this.cooldown = cooldown;
		}

		@Override
		public net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker coworld$lookTicker() {
			return lookTicker;
		}

		@Override
		public void coworld$bindLookTicker(net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes.Ticker ticker) {
			kind = "look_target_ticker";
			lookTicker = ticker;
		}

		@Override
		public org.apache.commons.lang3.mutable.MutableLong coworld$oneShotCooldown() {
			return cooldown;
		}

		@Override
		public String coworld$oneShotKind() {
			return kind;
		}

		@Override
		public void coworld$bindOneShot(String kind, org.apache.commons.lang3.mutable.MutableLong state) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Set<MemoryModuleType<?>> getRequiredMemories() {
			return Set.of();
		}

		@Override
		public boolean trigger(net.minecraft.server.level.ServerLevel level, LivingEntity entity, long time) {
			return false;
		}
	}

	@Test
	void rejectsSnapshotOmittingAConfiguredComposite() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		CompoundTag snapshot = BrainCapture.capture(source);
		TestBrain destination = new TestBrain(MemoryMap.EMPTY);
		var child = new DoNothing(1, 1);
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(child, 1)));
		destination.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, gate)), Set.of(), Set.of());

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(destination, snapshot, id -> null));
	}

	@Test
	void restoresCompositeChildStateAndShuffledOrder() throws ReflectiveOperationException {
		var idle = new DoNothing(1, 1);
		var active = new DoNothing(1, 1);
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(idle, 1), Pair.of(active, 1)));
		field(net.minecraft.world.entity.ai.behavior.GateBehavior.class, "status").set(gate, Behavior.Status.RUNNING);
		field(DoNothing.class, "status").set(active, Behavior.Status.RUNNING);
		field(DoNothing.class, "endTimestamp").setLong(active, 42L);
		java.util.Collections.reverse(gateEntries(gate));
		var restoredIdle = new DoNothing(1, 1);
		var restoredActive = new DoNothing(1, 1);
		var destination = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(restoredIdle, 1), Pair.of(restoredActive, 1)));

		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(idle, active));
		CompositeBehaviorCapture.prepare(destination, List.of(restoredIdle, restoredActive), snapshot).run();

		assertEquals(Behavior.Status.RUNNING, destination.getStatus());
		assertEquals(Behavior.Status.RUNNING, restoredActive.getStatus());
		assertEquals(42L, field(DoNothing.class, "endTimestamp").getLong(restoredActive));
		org.junit.jupiter.api.Assertions.assertSame(restoredActive, gateEntries(destination).getFirst().getData());
	}

	@SuppressWarnings("unchecked")
	private static List<net.minecraft.world.entity.ai.behavior.ShufflingList.WeightedEntry<?>> gateEntries(
		net.minecraft.world.entity.ai.behavior.GateBehavior<?> gate) throws ReflectiveOperationException {
		Object shuffled = field(net.minecraft.world.entity.ai.behavior.GateBehavior.class, "behaviors").get(gate);
		return (List<net.minecraft.world.entity.ai.behavior.ShufflingList.WeightedEntry<?>>)
			field(net.minecraft.world.entity.ai.behavior.ShufflingList.class, "entries").get(shuffled);
	}

	@Test
	void restoresTimedBehaviorToItsOriginalRegistrationSlot() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var idle = new DoNothing(1, 1);
		var running = new DoNothing(1, 1);
		source.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, idle), Pair.of(0, running)), Set.of(), Set.of());
		field(DoNothing.class, "status").set(running, Behavior.Status.RUNNING);
		field(DoNothing.class, "endTimestamp").setLong(running, 42L);
		TestBrain restored = vanillaRoundTrip(source);
		var restoredIdle = new DoNothing(1, 1);
		var restoredRunning = new DoNothing(1, 1);
		restored.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, restoredIdle), Pair.of(0, restoredRunning)),
			Set.of(), Set.of());

		restoreOverlay(source, restored);

		assertEquals(Behavior.Status.STOPPED, restoredIdle.getStatus());
		assertEquals(Behavior.Status.RUNNING, restoredRunning.getStatus());
		assertEquals(42L, field(DoNothing.class, "endTimestamp").getLong(restoredRunning));
	}

	@Test
	void declinesBrainWithAnUnmappedRunningBehavior() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var running = new DoNothing(1, 1) {
			@Override
			public Behavior.Status getStatus() {
				return Behavior.Status.RUNNING;
			}
		};
		source.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, running)), Set.of(), Set.of());

		assertThrows(IllegalStateException.class, () -> BrainCapture.capture(source));
	}

	@Test
	void rejectsUnresolvedEntityBackedLookTarget() {
		TestBrain brain = new TestBrain(MemoryMap.EMPTY);
		CompoundTag snapshot = BrainCapture.capture(brain);
		var id = new java.util.UUID(17, 22);
		CompoundTag target = new CompoundTag();
		target.put("entity", EntityCapture.uuidTag(id));
		target.putBoolean("track_eye_height", true);
		target.putBoolean("target_eye_height", false);
		CompoundTag memory = new CompoundTag();
		memory.put("value", target);
		memory.putLong("ttl", 7);
		snapshot.put("look_target", memory);
		var requested = new java.util.ArrayList<java.util.UUID>();

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(brain, snapshot, key -> {
			requested.add(key);
			return null;
		}));
		assertEquals(List.of(id), requested);
	}

	@Test
	void restoresMovementBehaviorWithTheSamePathObjectAsBrainMemory() throws ReflectiveOperationException {
		var source = new MovementBrain();
		var path = new net.minecraft.world.level.pathfinder.Path(List.of(new net.minecraft.world.level.pathfinder.Node(1, 2, 3)),
			new net.minecraft.core.BlockPos(1, 2, 3), true);
		field(Behavior.class, "status").set(source.sink, Behavior.Status.RUNNING);
		field(Behavior.class, "endTimestamp").setLong(source.sink, 123L);
		field(net.minecraft.world.entity.ai.behavior.MoveToTargetSink.class, "path").set(source.sink, path);
		source.setMemory(MemoryModuleType.PATH, path);
		var restored = new MovementBrain();

		BrainCapture.prepare(restored, BrainCapture.capture(source), key -> null).run();

		var restoredPath = restored.getMemory(MemoryModuleType.PATH).orElseThrow();
		org.junit.jupiter.api.Assertions.assertSame(restoredPath,
			field(net.minecraft.world.entity.ai.behavior.MoveToTargetSink.class, "path").get(restored.sink));
		assertEquals(Behavior.Status.RUNNING, restored.sink.getStatus());
		assertEquals(123L, field(Behavior.class, "endTimestamp").getLong(restored.sink));
	}

	@Test
	void navigationReusesTheDecodedBrainPathWhenMarkedShared() {
		var path = new net.minecraft.world.level.pathfinder.Path(List.of(), net.minecraft.core.BlockPos.ZERO, true);
		CompoundTag data = new CompoundTag();
		EntityCapture.writeNavigationSpeed(data, 1.0);
		EntityCapture.writeNavigationPath(data, path, path);

		org.junit.jupiter.api.Assertions.assertSame(path, EntityCapture.readNavigationPath(data, path));
	}

	@Test
	void restoresBrainPathAtTheSameWaypoint() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var first = new net.minecraft.world.level.pathfinder.Node(1, 2, 3);
		var second = new net.minecraft.world.level.pathfinder.Node(4, 5, 6);
		second.type = net.minecraft.world.level.pathfinder.PathType.WATER;
		var path = new net.minecraft.world.level.pathfinder.Path(List.of(first, second),
			new net.minecraft.core.BlockPos(7, 8, 9), true);
		path.advance();
		source.setMemory(MemoryModuleType.PATH, path);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		var result = restored.getMemory(MemoryModuleType.PATH).orElseThrow();
		assertEquals(path.getNextNodeIndex(), result.getNextNodeIndex());
		assertEquals(first.asBlockPos(), result.getNodePos(0));
		assertEquals(second.asBlockPos(), result.getNodePos(1));
		assertEquals(second.type, result.getNextNode().type);
		assertEquals(path.getTarget(), result.getTarget());
		assertEquals(path.canReach(), result.canReach());
	}

	@Test
	void restoresActiveActivities() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.getActiveActivities().add(Activity.WORK);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(source.getActiveActivities(), restored.getActiveActivities());
	}

	@Test
	void restoresScheduleUpdateTime() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		Field schedule = field(Brain.class, "lastScheduleUpdate");
		schedule.setLong(source, 123L);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(123L, schedule.getLong(restored));
	}

	@Test
	void restoresSensorCountdown() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		Field countdown = field(Sensor.class, "timeToTick");
		countdown.setLong(sensor(source), 17L);
		TestBrain restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(17L, countdown.getLong(sensor(restored)));
	}

	@Test
	void rejectsUnregisteredSensorInsteadOfUsingRegistryDefault() {
		TestBrain brain = new TestBrain(MemoryMap.EMPTY, new SensorType<>(DummySensor::new));

		assertThrows(IllegalStateException.class, () -> BrainCapture.capture(brain));
	}

	@Test
	void rejectsMalformedSensorCountdownBeforeChangingActivities() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		source.getActiveActivities().add(Activity.WORK);
		TestBrain restored = vanillaRoundTrip(source);
		CompoundTag data = BrainCapture.capture(source);
		var activities = Set.copyOf(restored.getActiveActivities());
		data.put("sensors", new CompoundTag());

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(restored, data, key -> null));
		assertEquals(activities, restored.getActiveActivities());
	}

	private static TestBrain vanillaRoundTrip(TestBrain source) {
		var encoded = Brain.Packed.CODEC.encodeStart(NbtOps.INSTANCE, source.pack()).getOrThrow();
		return new TestBrain(Brain.Packed.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow().memories());
	}

	private static void restoreOverlay(TestBrain source, TestBrain restored) {
		CompoundTag data = BrainCapture.capture(source);
		BrainCapture.prepare(restored, data, key -> null).run();
	}

	private static Object sensor(TestBrain brain) throws ReflectiveOperationException {
		return ((Map<?, ?>) field(Brain.class, "sensors").get(brain)).get(SensorType.DUMMY);
	}

	private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
		Field field = owner.getDeclaredField(name);
		field.setAccessible(true);
		return field;
	}

	private static final class MovementBrain extends Brain<net.minecraft.world.entity.Mob> {
		final net.minecraft.world.entity.ai.behavior.MoveToTargetSink sink = new net.minecraft.world.entity.ai.behavior.MoveToTargetSink();

		MovementBrain() {
			this(true);
		}

		MovementBrain(boolean includeDefaultSink) {
			super(List.of(MemoryModuleType.PATH), List.of(), List.of(), MemoryMap.EMPTY, RandomSource.create(0));
			if (includeDefaultSink) addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, sink)), Set.of(), Set.of());
			getActiveActivities().add(Activity.CORE);
		}
	}

	private static final class TestBrain extends Brain<LivingEntity> {
		TestBrain(MemoryMap memories) {
			this(memories, SensorType.DUMMY);
		}

		TestBrain(MemoryMap memories, SensorType<DummySensor> sensor) {
			super(List.of(MemoryModuleType.ATTACK_COOLING_DOWN, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH, MemoryModuleType.LOOK_TARGET, MemoryModuleType.WALK_TARGET, MemoryModuleType.NEAREST_LIVING_ENTITIES, MemoryModuleType.BREED_TARGET, MemoryModuleType.VISIBLE_ADULT_PIGLIN_COUNT, MemoryModuleType.VISIBLE_ADULT_HOGLIN_COUNT, MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM), List.of(sensor), List.of(), memories, RandomSource.create(0));
		}
	}
}
