package gladiatorsarius.coworld.common.hash;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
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
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrainCaptureTest {
	@BeforeAll
	static void bootstrapRegistries() throws AdapterAccessor.Mismatch {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		BrainCapture.verifySites();
	}

	@Test
	void aMemoryTheCaptureDoesNotCarryIsErasedOnRestore() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		TestBrain restored = new TestBrain(MemoryMap.EMPTY);
		restored.setMemory(MemoryModuleType.ATTACK_COOLING_DOWN, true);

		restoreOverlay(source, restored);

		assertTrue(restored.getMemory(MemoryModuleType.ATTACK_COOLING_DOWN).isEmpty(),
			"a memory the capture does not carry has to be erased on restore, not left behind");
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
	void restoresSecondaryJobSitesInNativeOrderWithRemainingLifetime() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var sites = List.of(GlobalPos.of(Level.NETHER, new BlockPos(-4, 64, 7)),
			GlobalPos.of(Level.OVERWORLD, new BlockPos(5, -2, -9)));
		source.setMemoryWithExpiry(MemoryModuleType.SECONDARY_JOB_SITE, sites, 23);
		TestBrain restored = vanillaRoundTrip(source);
		assertTrue(restored.getMemory(MemoryModuleType.SECONDARY_JOB_SITE).isEmpty());

		restoreOverlay(source, restored);

		assertEquals(sites, restored.getMemory(MemoryModuleType.SECONDARY_JOB_SITE).orElseThrow());
		assertEquals(23, restored.getTimeUntilExpiry(MemoryModuleType.SECONDARY_JOB_SITE));
	}

	@Test
	void rejectsNoncanonicalSecondaryJobDimensionBeforeReplacingMemory() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		var sites = List.of(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO));
		source.setMemory(MemoryModuleType.SECONDARY_JOB_SITE, sites);
		var overlay = BrainCapture.capture(source);
		var entry = overlay.getCompound("secondary_job_site").orElseThrow();
		var positions = (net.minecraft.nbt.ListTag) entry.get("value");
		((CompoundTag) positions.getFirst()).putString("dimension", "overworld");
		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(source, overlay, id -> null));
		assertEquals(sites, source.getMemory(MemoryModuleType.SECONDARY_JOB_SITE).orElseThrow());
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

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.ValueSource(strings = {"nearby_adult_piglins", "nearest_visible_adult_piglins"})
	void resolvesFirstPiglinInEachSensorListBeforeDecliningMissingReference(String key) {
		var source = new TestBrain(MemoryMap.EMPTY);
		var first = new java.util.UUID(0, 18);
		var second = new java.util.UUID(0, 12);
		var refs = new net.minecraft.nbt.ListTag();
		refs.add(EntityCapture.uuidTag(first));
		refs.add(EntityCapture.uuidTag(second));
		var memory = new CompoundTag();
		memory.put("value", refs);
		memory.putLong("ttl", 7);
		var memories = new CompoundTag();
		memories.put("minecraft:" + key, memory);
		var snapshot = BrainCapture.capture(source);
		snapshot.put("entity_memories", memories);
		var queried = new java.util.ArrayList<java.util.UUID>();

		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(source, snapshot, id -> {
			queried.add(id);
			return null;
		}));
		assertEquals(List.of(first), queried);
	}

	@Test
	void preservesPiglinRepellentPositionAndLifetime() {
		var source = new TestBrain(MemoryMap.EMPTY);
		var position = new net.minecraft.core.BlockPos(-31, 84, 253);
		source.setMemoryWithExpiry(MemoryModuleType.NEAREST_REPELLENT, position, 17L);
		var restored = vanillaRoundTrip(source);

		restoreOverlay(source, restored);

		assertEquals(position, restored.getMemory(MemoryModuleType.NEAREST_REPELLENT).orElseThrow());
		assertEquals(17L, restored.getTimeUntilExpiry(MemoryModuleType.NEAREST_REPELLENT));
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
	void restoresStoppedHarvestCooldownAndCandidateOrder() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.HarvestFarmland();
		var destination = new net.minecraft.world.entity.ai.behavior.HarvestFarmland();
		var cooldown = field(source.getClass(), "nextOkStartTime");
		cooldown.setLong(source, 531L);
		var orderedPositions = List.of(new net.minecraft.core.BlockPos(6, 70, 0), new net.minecraft.core.BlockPos(-7, 85, 6));
		var candidates = field(source.getClass(), "validFarmlandAroundVillager");
		@SuppressWarnings("unchecked")
		var sourceCandidates = (List<net.minecraft.core.BlockPos>) candidates.get(source);
		sourceCandidates.addAll(orderedPositions);

		TimedBehaviorCapture.preparePersistent(destination, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(531L, cooldown.getLong(destination));
		assertEquals(orderedPositions, candidates.get(destination));
	}

	@Test
	void restoresVillagerJumpWithoutStartingIt() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.JumpOnBed(1);
		var destination = new net.minecraft.world.entity.ai.behavior.JumpOnBed(1);
		var bed = field(source.getClass(), "targetBed");
		var expected = new net.minecraft.core.BlockPos(-8, 103, 25);
		bed.set(source, expected);
		field(Behavior.class, "status").set(source, Behavior.Status.RUNNING);

		TimedBehaviorCapture.preparePersistent(destination, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(Behavior.Status.RUNNING, destination.getStatus());
		assertEquals(expected, bed.get(destination));
	}

	@Test
	void restoresVillagerTradeItems() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.TradeWithVillager();
		var destination = new net.minecraft.world.entity.ai.behavior.TradeWithVillager();
		var trades = field(source.getClass(), "trades");
		var items = Set.of(net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.WHEAT);
		trades.set(source, items);

		TimedBehaviorCapture.preparePersistent(destination, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(items, trades.get(destination));
	}

	@Test
	void restoresVillagerBonemealTarget() throws Exception {
		var source = new net.minecraft.world.entity.ai.behavior.UseBonemeal();
		var destination = new net.minecraft.world.entity.ai.behavior.UseBonemeal();
		var crop = field(source.getClass(), "cropPos");
		var expected = java.util.Optional.of(new net.minecraft.core.BlockPos(9, 55, -7));
		crop.set(source, expected);

		TimedBehaviorCapture.preparePersistent(destination, TimedBehaviorCapture.capturePersistent(source)).run();

		assertEquals(expected, crop.get(destination));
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
	void restoresPiglinConditionalWalkWithoutRunningItsAction() throws Exception {
		var source = new OneShotFixture("piglin_conditional_walk", null);
		var destination = new OneShotFixture("piglin_conditional_walk", null);
		field(net.minecraft.world.entity.ai.behavior.OneShot.class, "status").set(source, Behavior.Status.RUNNING);

		OneShotCapture.prepare(destination, OneShotCapture.capture(source)).run();

		assertEquals(Behavior.Status.RUNNING, destination.getStatus());
	}

	@Test
	void acceptsPinnedPiglinConditionalWalkInsideAGate() {
		var behavior = new OneShotFixture("piglin_conditional_walk", null);

		assertTrue(OneShotCapture.supports(behavior));
	}

	@org.junit.jupiter.params.ParameterizedTest
	@org.junit.jupiter.params.provider.ValueSource(strings = {"walk_from_block_memory", "village_random_stroll", "socialize_at_bell", "inside_brownian_walk", "go_to_closest_village"})
	void acceptsPinnedStatelessVillagerFactories(String kind) {
		assertTrue(OneShotCapture.supports(new OneShotFixture(kind, null)));
	}

	@Test
	void restoresVillagerPoiListCooldownWhileStopped() {
		var source = new OneShotFixture("stroll_to_poi_list", new org.apache.commons.lang3.mutable.MutableLong(123));
		var destination = new OneShotFixture("stroll_to_poi_list", new org.apache.commons.lang3.mutable.MutableLong());

		OneShotCapture.prepare(destination, OneShotCapture.capture(source)).run();

		assertEquals(123L, destination.cooldown.longValue());
	}

	@Test
	void restoresPoiAcquisitionClockWhileRetryMapIsEmpty() {
		var source = new OneShotFixture("acquire_poi_home", new org.apache.commons.lang3.mutable.MutableLong(511));
		var destination = new OneShotFixture("acquire_poi_home", new org.apache.commons.lang3.mutable.MutableLong());

		OneShotCapture.prepare(destination, OneShotCapture.capture(source)).run();

		assertEquals(511L, destination.cooldown.longValue());
	}

	@Test
	void rejectsPoiAcquisitionWithAStoredRetry() {
		var source = new OneShotFixture("acquire_poi_home", new org.apache.commons.lang3.mutable.MutableLong(511));
		source.snapshotBoundary = false;

		assertThrows(IllegalStateException.class, () -> OneShotCapture.capture(source));
	}

	@Test
	void restoresHomeSearchCacheAndClockWhileStopped() {
		var source = new OneShotFixture("home_search", new org.apache.commons.lang3.mutable.MutableLong(111));
		var destination = new OneShotFixture("home_search", new org.apache.commons.lang3.mutable.MutableLong());
		source.homeCache = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap(Map.of(33L, 55L, -4L, 39L));
		destination.homeCache = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap(Map.of(7L, 8L));

		OneShotCapture.prepare(destination, OneShotCapture.capture(source)).run();

		assertEquals(111L, destination.cooldown.longValue());
		assertEquals(source.homeCache, destination.homeCache);
	}

	@Test
	void rejectsDuplicateHomeSearchPositionsBeforeRestore() {
		var destination = new OneShotFixture("home_search", new org.apache.commons.lang3.mutable.MutableLong());
		destination.homeCache = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
		var snapshot = OneShotCapture.capture(destination);
		snapshot.putLongArray("recent_homes", new long[]{1, 20, 1, 99});

		assertThrows(IllegalStateException.class, () -> OneShotCapture.prepare(destination, snapshot));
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

	@Test
	void preservesStoppedDoorClockAndNodeAndDeclinesMalformedNode() {
		var initialNode = new net.minecraft.world.level.pathfinder.Node(-4, 64, 7);
		var source = new OneShotFixture("interact_with_door", null);
		source.door = new OneShotAccess.DoorInteraction(new org.apache.commons.lang3.mutable.MutableObject<>(initialNode),
			new org.apache.commons.lang3.mutable.MutableInt(20));
		var destination = new OneShotFixture("interact_with_door", null);
		destination.door = new OneShotAccess.DoorInteraction(new org.apache.commons.lang3.mutable.MutableObject<>(),
			new org.apache.commons.lang3.mutable.MutableInt());
		var snapshot = OneShotCapture.capture(source);
		OneShotCapture.prepare(destination, snapshot).run();
		assertEquals(20, destination.door.cooldown().intValue());
		assertEquals(initialNode, destination.door.lastNode().getValue());
		assertEquals(Behavior.Status.STOPPED, destination.getStatus());

		snapshot.putIntArray("last_checked_node", new int[]{3, 4});
		snapshot.putInt("remaining_cooldown", 17);
		assertThrows(IllegalStateException.class, () -> OneShotCapture.prepare(destination, snapshot));
		assertEquals(20, destination.door.cooldown().intValue());
	}

	@Test
	void preservesStoppedHeroGiftClockButDeclinesRunningGifts() throws ReflectiveOperationException {
		var source = new net.minecraft.world.entity.ai.behavior.GiveGiftToHero(100);
		var restored = new net.minecraft.world.entity.ai.behavior.GiveGiftToHero(100);
		Field remaining = field(source.getClass(), "timeUntilNextGift");
		remaining.setInt(source, 427);
		var snapshot = TimedBehaviorCapture.capturePersistent(source);
		TimedBehaviorCapture.preparePersistent(restored, snapshot).run();
		assertEquals(427, remaining.getInt(restored));
		assertEquals(Behavior.Status.STOPPED, restored.getStatus());

		snapshot.putBoolean("running", true);
		assertThrows(IllegalStateException.class, () -> TimedBehaviorCapture.preparePersistent(restored, snapshot));
		field(Behavior.class, "status").set(source, Behavior.Status.RUNNING);
		assertThrows(IllegalStateException.class, () -> TimedBehaviorCapture.capturePersistent(source));
	}

	@Test
	void keepsStoppedHiddenTicksAcrossTemporaryAbsenceOfBellMemories() {
		var source = new OneShotFixture("set_hidden_state", null);
		source.ticksHidden = new org.apache.commons.lang3.mutable.MutableInt(299);
		var destination = new OneShotFixture("set_hidden_state", null);
		destination.ticksHidden = new org.apache.commons.lang3.mutable.MutableInt();
		var snapshot = OneShotCapture.capture(source);
		OneShotCapture.prepare(destination, snapshot).run();
		assertEquals(299, destination.ticksHidden.intValue());
		assertEquals(Behavior.Status.STOPPED, destination.getStatus());

		snapshot.putLong("ticks_hidden", 300L);
		assertThrows(IllegalStateException.class, () -> OneShotCapture.prepare(destination, snapshot));
		assertEquals(299, destination.ticksHidden.intValue());
	}

	@Test
	void declinesStoppedNondefaultCrossbowOnCaptureAndRestore() throws ReflectiveOperationException {
		var source = new Brain<net.minecraft.world.entity.monster.piglin.Piglin>(List.of(), List.of(),
			List.of(), MemoryMap.EMPTY, RandomSource.create(0)) {};
		var attack = new net.minecraft.world.entity.ai.behavior.CrossbowAttack<net.minecraft.world.entity.monster.piglin.Piglin, LivingEntity>();
		source.addActivity(Activity.FIGHT, ImmutableList.of(Pair.of(0, attack)), Set.of(), Set.of());
		var clean = BrainCapture.capture(source);
		BrainCapture.prepare(source, clean, id -> null).run();
		Field state = field(attack.getClass(), "crossbowState");
		Object charged = java.util.Arrays.stream(state.getType().getEnumConstants())
			.filter(value -> ((Enum<?>) value).name().equals("CHARGED")).findFirst().orElseThrow();
		state.set(attack, charged);
		assertEquals(Behavior.Status.STOPPED, attack.getStatus());
		assertThrows(IllegalStateException.class, () -> BrainCapture.capture(source));
		assertThrows(IllegalStateException.class, () -> BrainCapture.prepare(source, clean, id -> null));
	}

	private static final class OneShotFixture extends net.minecraft.world.entity.ai.behavior.OneShot<LivingEntity>
		implements OneShotAccess, TriggerGateAccess {
		final org.apache.commons.lang3.mutable.MutableLong cooldown;
		String kind;
		DoorInteraction door;
		org.apache.commons.lang3.mutable.MutableInt ticksHidden;

		@Override
		public org.apache.commons.lang3.mutable.MutableInt coworld$ticksHidden() {
			return ticksHidden;
		}

		@Override
		public DoorInteraction coworld$doorInteraction() {
			return door;
		}

		it.unimi.dsi.fastutil.longs.Long2LongMap homeCache;
		boolean snapshotBoundary = true;

		@Override
		public boolean coworld$canSnapshotOneShot() {
			return snapshotBoundary;
		}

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
		public it.unimi.dsi.fastutil.longs.Long2LongMap coworld$homeCache() {
			return homeCache;
		}

		@Override
		public void coworld$bindHomeSearch(org.apache.commons.lang3.mutable.MutableLong clock,
			it.unimi.dsi.fastutil.longs.Long2LongMap cache) {
			throw new UnsupportedOperationException();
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
	void aChildWithAPersistentTimerCarryingItsStateIsRestoredRatherThanRefused() {
		// A child whose timer outlives the tick it started in carries that timer in its entry. Restore has to read it
		// through the persistent-timer path; anything else refuses a child this build wrote itself.
		var source = new net.minecraft.world.entity.ai.behavior.SleepInBed();
		var restored = new net.minecraft.world.entity.ai.behavior.SleepInBed();
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(source, 1)));
		var destination = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(restored, 1)));
		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(source));

		CompositeBehaviorCapture.prepare(destination, List.of(restored), snapshot).run();
	}

	@Test
	void aMappedChildCarryingItsStateIsRestoredRatherThanRefused() {
		// A child this build maps, captured with its state, is restored. Refusing it is the failure the state
		// branches exist to prevent.
		var sourceChild = new OneShotFixture("interact_with", null);
		sourceChild.coworld$bindTriggerGate(
			new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>()
				.add(new OneShotFixture("interact_with", null), 1));
		var destinationChild = new OneShotFixture("interact_with", null);
		destinationChild.coworld$bindTriggerGate(
			new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>()
				.add(new OneShotFixture("interact_with", null), 1));
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(sourceChild, 1)));
		var destination = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(destinationChild, 1)));
		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(sourceChild));

		CompositeBehaviorCapture.prepare(destination, List.of(destinationChild), snapshot).run();

		assertEquals(snapshot.get("random"),
			CompositeBehaviorCapture.capture(destination, List.of(destinationChild)).get("random"));
	}

	@Test
	void aTriggerGateAndAPlainGateAreNamedDifferently() {
		// The two composites carry their state under different keys, and the key is what restore reads to find it.
		var trigger = new OneShotFixture(null, null);
		trigger.coworld$bindTriggerGate(
			new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>()
				.add(new OneShotFixture(null, null), 1));
		var plain = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(new DoNothing(1, 1), 1)));

		assertEquals("trigger_gate", CompositeBehaviorCapture.key(trigger));
		assertEquals("gate", CompositeBehaviorCapture.key(plain));
	}

	@Test
	void aMappedChildThatCarriesNoStateIsRefusedRatherThanSkipped() {
		// Only a child this build has no mapping for may be skipped when its entry carries no state. A child that is
		// mapped - here a trigger gate - whose state went missing is a snapshot this build could not have written.
		var sourceChild = new OneShotFixture("interact_with", null);
		sourceChild.coworld$bindTriggerGate(
			new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>()
				.add(new OneShotFixture("interact_with", null), 1));
		var destinationChild = new OneShotFixture("interact_with", null);
		destinationChild.coworld$bindTriggerGate(
			new net.minecraft.world.entity.ai.behavior.ShufflingList<OneShotFixture>()
				.add(new OneShotFixture("interact_with", null), 1));
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(sourceChild, 1)));
		var destination = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(destinationChild, 1)));
		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(sourceChild));
		((CompoundTag) ((net.minecraft.nbt.ListTag) snapshot.get("children")).get(0)).remove("trigger_gate");

		assertThrows(IllegalStateException.class,
			() -> CompositeBehaviorCapture.prepare(destination, List.of(destinationChild), snapshot));
	}

	@Test
	void anOrderIndexPastTheChildrenIsRefused() {
		// The saved order names which child each position holds. An index equal to the child count is not a
		// position in the list, and the refusal has to be the capture's own rather than an array index escaping it.
		var idle = new DoNothing(1, 1);
		var active = new DoNothing(1, 1);
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(idle, 1), Pair.of(active, 1)));
		var restoredIdle = new DoNothing(1, 1);
		var restoredActive = new DoNothing(1, 1);
		var destination = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(restoredIdle, 1), Pair.of(restoredActive, 1)));
		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(idle, active));
		snapshot.put("order", new IntArrayTag(new int[]{0, 2}));

		assertThrows(IllegalStateException.class,
			() -> CompositeBehaviorCapture.prepare(destination, List.of(restoredIdle, restoredActive), snapshot));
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

	/**
	 * A gate child this build has no mapping for carries state only while it runs. A stopped one is skipped instead of
	 * declining the unit: the entry keeps the class and the weight, restore leaves the destination's own instance alone,
	 * and the recapture is the snapshot again - which is what the install compares. Declining here refused the whole
	 * chunk, and on a child server it stalled every unit the session owned.
	 */
	@Test
	void skipsAGateChildItHasNoMappingForWhileItIsStopped() {
		var unmapped = new UnmappedBehavior();
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(unmapped, 3)));

		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(unmapped));

		var children = snapshot.getList("children").orElseThrow();
		assertEquals(1, children.size());
		var child = (CompoundTag) children.getFirst();
		assertEquals(2, child.size(), "a child with nothing to carry records its class and weight only");
		assertEquals(UnmappedBehavior.class.getName(), child.getStringOr("class", ""));
		assertEquals(3, child.getIntOr("weight", -1));
	}

	@Test
	void aStoppedUnmappedGateChildComesBackStoppedAndRecapturesTheSame() {
		var source = new UnmappedBehavior();
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(source, 1)));
		CompoundTag snapshot = CompositeBehaviorCapture.capture(gate, List.of(source));

		var restored = new UnmappedBehavior();
		var destination = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(
			List.of(Pair.of(restored, 1)));
		CompositeBehaviorCapture.prepare(destination, List.of(restored), snapshot).run();

		assertEquals(Behavior.Status.STOPPED, restored.getStatus(), "it comes back stopped, which is what it was");
		assertEquals(snapshot, CompositeBehaviorCapture.capture(destination, List.of(restored)),
			"and the recapture is the snapshot again, which is what an install compares");
	}

	@Test
	void declinesAGateChildItHasNoMappingForWhileItIsRunning() {
		var running = new UnmappedBehavior() {
			@Override
			public Behavior.Status getStatus() {
				return Behavior.Status.RUNNING;
			}
		};
		var gate = new net.minecraft.world.entity.ai.behavior.RunOne<LivingEntity>(List.of(Pair.of(running, 1)));

		assertThrows(IllegalStateException.class, () -> CompositeBehaviorCapture.capture(gate, List.of(running)));
	}

	/** A behavior the adapter's tables do not name: its exact class is in none of them. */
	private static class UnmappedBehavior extends DoNothing {
		UnmappedBehavior() {
			super(1, 1);
		}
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
			super(List.of(MemoryModuleType.ATTACK_COOLING_DOWN, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH, MemoryModuleType.LOOK_TARGET, MemoryModuleType.WALK_TARGET, MemoryModuleType.NEAREST_LIVING_ENTITIES, MemoryModuleType.BREED_TARGET, MemoryModuleType.VISIBLE_ADULT_PIGLIN_COUNT, MemoryModuleType.VISIBLE_ADULT_HOGLIN_COUNT, MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM, MemoryModuleType.NEARBY_ADULT_PIGLINS, MemoryModuleType.NEAREST_VISIBLE_ADULT_PIGLINS, MemoryModuleType.NEAREST_REPELLENT, MemoryModuleType.SECONDARY_JOB_SITE), List.of(sensor), List.of(), memories, RandomSource.create(0));
		}
	}

	/** A brain that holds no entity memory carries no entity_memories member at all. */
	@Test
	void aBrainWithNoEntityMemoryCarriesNoEntityMemoriesMember() {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);

		CompoundTag overlay = BrainCapture.capture(source);

		assertTrue(overlay.get("entity_memories") == null,
			"an empty memory set is not a member, so a decode never sees a member it cannot fill");
	}
}
