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

	@Test
	void restoresPoiStrollCooldownEvenWhenTheBehaviorIsStopped() throws ReflectiveOperationException {
		TestBrain source = new TestBrain(MemoryMap.EMPTY);
		PoiStrollFixture stroll = new PoiStrollFixture();
		stroll.cooldown.setValue(183L);
		source.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, stroll)), Set.of(), Set.of());
		TestBrain restored = vanillaRoundTrip(source);
		PoiStrollFixture destination = new PoiStrollFixture();
		restored.addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, destination)), Set.of(), Set.of());

		restoreOverlay(source, restored);

		assertEquals(183L, destination.cooldown.longValue());
	}

	private static final class PoiStrollFixture extends net.minecraft.world.entity.ai.behavior.OneShot<LivingEntity>
		implements PoiStrollAccess {
		final org.apache.commons.lang3.mutable.MutableLong cooldown = new org.apache.commons.lang3.mutable.MutableLong();

		@Override
		public org.apache.commons.lang3.mutable.MutableLong coworld$poiStrollCooldown() {
			return cooldown;
		}

		@Override
		public String coworld$poiStrollKind() {
			return "stroll_around_poi";
		}

		@Override
		public void coworld$bindPoiStroll(String kind, org.apache.commons.lang3.mutable.MutableLong state) {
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
			super(List.of(MemoryModuleType.PATH), List.of(), List.of(), MemoryMap.EMPTY, RandomSource.create(0));
			addActivity(Activity.CORE, ImmutableList.of(Pair.of(0, sink)), Set.of(), Set.of());
			getActiveActivities().add(Activity.CORE);
		}
	}

	private static final class TestBrain extends Brain<LivingEntity> {
		TestBrain(MemoryMap memories) {
			this(memories, SensorType.DUMMY);
		}

		TestBrain(MemoryMap memories, SensorType<DummySensor> sensor) {
			super(List.of(MemoryModuleType.ATTACK_COOLING_DOWN, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH, MemoryModuleType.LOOK_TARGET, MemoryModuleType.WALK_TARGET, MemoryModuleType.NEAREST_LIVING_ENTITIES), List.of(sensor), List.of(), memories, RandomSource.create(0));
		}
	}
}
