package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityCaptureTest {
	@Test
	void theSavedRotationAcceptsItsOwnLimits() {
		assertEquals(-90.0F, rotationPitch(-90.0F));
		assertEquals(90.0F, rotationPitch(90.0F));
		assertThrows(IllegalStateException.class, () -> rotationPitch(-90.5F));
		assertThrows(IllegalStateException.class, () -> rotationPitch(90.5F));
	}

	private static float rotationPitch(float pitch) {
		var data = new CompoundTag();
		var rotation = new ListTag();
		rotation.add(FloatTag.valueOf(0.0F));
		rotation.add(FloatTag.valueOf(pitch));
		data.put("Rotation", rotation);
		return EntityCapture.readSavedRotation(data).y;
	}

	private static final UUID UUID_A = new UUID(0x0000000000000000L, 0x0000000000000000L);
	private static final UUID UUID_B = new UUID(0x7fffffffffffffffL, 0xffffffffffffffffL);
	private static final UUID UUID_C = new UUID(0x8000000000000000L, 0x0000000000000000L);
	private static final UUID UUID_D = new UUID(0x8000000000000000L, 0x0000000000000001L);
	private static final UUID UUID_E = new UUID(0xffffffffffffffffL, 0x0000000000000000L);

	private static CompoundTag data() {
		CompoundTag tag = new CompoundTag();
		tag.putString("id", "minecraft:cow");
		return tag;
	}

	private static EntityCapture.Overlay overlay() {
		return new EntityCapture.Overlay(42, 0.5F, 0.25F, 3.5F, true, false, true, false, true,
			new RngCapture.State(RngCapture.State.SINGLE_THREADED, 7L, true, 0.75));
	}

	@Test
	void readsExactVanillaRotationAndDeclinesInvalidPitchOrYaw() {
		var data = data();
		assertThrows(IllegalStateException.class, () -> EntityCapture.readSavedRotation(data));
		var rotation = new ListTag();
		rotation.add(FloatTag.valueOf(360.0F));
		rotation.add(FloatTag.valueOf(-18.0F));
		data.put("Rotation", rotation);
		assertEquals(360.0F, EntityCapture.readSavedRotation(data).x);
		assertEquals(-18.0F, EntityCapture.readSavedRotation(data).y);
		rotation.set(1, FloatTag.valueOf(91.0F));
		assertThrows(IllegalStateException.class, () -> EntityCapture.readSavedRotation(data));
		rotation.set(1, FloatTag.valueOf(-18.0F));
		rotation.set(0, FloatTag.valueOf(Float.NaN));
		assertThrows(IllegalStateException.class, () -> EntityCapture.readSavedRotation(data));
	}

	@Test
	void preservesVillagerGossipTimestampPastIntegerRange() {
		var data = new CompoundTag();
		long timestamp = (long) Integer.MAX_VALUE + 3;
		data.putLong("last_gossip_time", timestamp);

		assertEquals(timestamp, EntityCapture.readGossipTime(data));
	}

	@Test
	void leavesBabyVillagersServerOwned() {
		assertThrows(IllegalStateException.class, () -> EntityCapture.requireSupportedVillagerAge(true));
	}

	@Test
	void rejectsMissingVillagerGossipTime() {
		assertThrows(IllegalStateException.class, () -> EntityCapture.readGossipTime(new CompoundTag()));
	}

	@Test
	void preservesArmadilloStateTicksPastIntegerRange() {
		CompoundTag snapshot = new CompoundTag();
		long ticks = (long) Integer.MAX_VALUE + 7;
		EntityCapture.writeArmadilloStateTicks(snapshot, ticks);

		assertEquals(ticks, EntityCapture.readArmadilloStateTicks(snapshot));
	}

	@Test
	void rejectsA32BitArmadilloStateTickCount() {
		CompoundTag snapshot = new CompoundTag();
		snapshot.putInt("armadillo_state_ticks", 7);

		assertThrows(IllegalStateException.class, () -> EntityCapture.readArmadilloStateTicks(snapshot));
	}

	@Test
	void rejectsWrongNavigationTimeoutTagBeforePreparingRestore() throws AdapterAccessor.Mismatch {
		NavigationCapture.verifySites();
		CompoundTag snapshot = navigationRuntime();
		snapshot.putInt("timeout_timer", 133);

		assertThrows(IllegalStateException.class, () -> NavigationCapture.prepare(snapshot,
			net.minecraft.world.entity.ai.navigation.PathNavigation.class));
	}

	@Test
	void decodesNavigationTimeoutWithoutChangingItsRawValue() throws AdapterAccessor.Mismatch {
		NavigationCapture.verifySites();

		assertEquals(133L, NavigationCapture.decode(navigationRuntime(),
			net.minecraft.world.entity.ai.navigation.PathNavigation.class).get("timeout_timer"));
	}

	@Test
	void decodesGroundNavigationSunAvoidance() throws AdapterAccessor.Mismatch {
		NavigationCapture.verifySites();
		CompoundTag snapshot = navigationRuntime();
		snapshot.putBoolean("avoid_sun", true);
		snapshot.putBoolean("can_path_to_targets_below_surface", false);

		assertEquals(true, NavigationCapture.decode(snapshot,
			net.minecraft.world.entity.ai.navigation.GroundPathNavigation.class).get("avoid_sun"));
	}

	@Test
	void decodesWallClimberFallbackTarget() throws AdapterAccessor.Mismatch {
		NavigationCapture.verifySites();
		CompoundTag snapshot = navigationRuntime();
		snapshot.putBoolean("avoid_sun", false);
		snapshot.putBoolean("can_path_to_targets_below_surface", false);
		snapshot.putIntArray("wall_climb_target", new int[]{1, 2, 3});

		assertEquals(new net.minecraft.core.BlockPos(1, 2, 3), NavigationCapture.decode(snapshot,
			net.minecraft.world.entity.ai.navigation.WallClimberNavigation.class).get("wall_climb_target"));
	}

	private static CompoundTag navigationRuntime() {
		CompoundTag snapshot = new CompoundTag();
		snapshot.putInt("tick", 77);
		snapshot.putInt("last_stuck_check", 61);
		ListTag stuck = new ListTag();
		stuck.add(net.minecraft.nbt.DoubleTag.valueOf(1.5));
		stuck.add(net.minecraft.nbt.DoubleTag.valueOf(2.5));
		stuck.add(net.minecraft.nbt.DoubleTag.valueOf(3.5));
		snapshot.put("last_stuck_check_pos", stuck);
		snapshot.putIntArray("timeout_cached_node", new int[]{5, 6, 7});
		snapshot.putLong("timeout_timer", 133L);
		snapshot.putLong("last_timeout_check", 115L);
		snapshot.putDouble("timeout_limit", 8.5);
		snapshot.putFloat("max_distance_to_waypoint", 0.5F);
		snapshot.putBoolean("has_delayed_recomputation", true);
		snapshot.putLong("time_last_recompute", 92L);
		snapshot.putInt("reach_range", 3);
		snapshot.putBoolean("is_stuck", true);
		snapshot.putFloat("required_path_length", 16F);
		snapshot.putFloat("max_visited_nodes_multiplier", 1.25F);
		return snapshot;
	}

	@Test
	void canonicalizesAttributeOrderFromVanillaSaves() {
		var speed = attribute("minecraft:movement_speed", 0.4);
		var attack = attribute("minecraft:attack_damage", 5.0);
		var before = attributes(speed, attack);
		var after = attributes(attack.copy(), speed.copy());

		EntityCapture.normalizeSavedAttributes(before);

		assertEquals(after, before);
	}

	@Test
	void rejectsDuplicateAttributeIdsBeforeNormalizing() {
		var before = attributes(attribute("minecraft:armor", 2.0), attribute("minecraft:armor", 4.0));

		assertThrows(IllegalStateException.class, () -> EntityCapture.normalizeSavedAttributes(before));
	}

	private static CompoundTag attribute(String id, double base) {
		var attr = new CompoundTag();
		attr.putString("id", id);
		attr.putDouble("base", base);
		return attr;
	}

	private static CompoundTag attributes(CompoundTag first, CompoundTag second) {
		var saved = new CompoundTag();
		var attrs = new ListTag();
		attrs.add(first);
		attrs.add(second);
		saved.put("attributes", attrs);
		return saved;
	}

	@Test
	void sortsByUnsignedUuid() {
		List<UUID> ids = new ArrayList<>(List.of(UUID_E, UUID_B, UUID_D, UUID_A, UUID_C));

		ids.sort(EntityCapture.UNSIGNED_UUID);

		assertEquals(List.of(UUID_A, UUID_B, UUID_C, UUID_D, UUID_E), ids);
	}

	@Test
	void writesEntryGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("entities");
		EntityCapture.writeEntry(writer, new UUID(0x0001020304050607L, 0x08090a0b0c0d0e0fL), data());
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a0000000100000008656e74697469657309000000010a0000000200000004646174610a00000001000000026964080000000d6d696e6563726166743a636f7700000004757569640700000010000102030405060708090a0b0c0d0e0f"),
			writer.toByteArray());
	}

	@Test
	void replacesNestedPassengerDataWithOrderedUuidReferences() {
		CompoundTag data = data();
		ListTag nested = new ListTag();
		nested.add(new CompoundTag());
		data.put("Passengers", nested);

		EntityCapture.writeRelationships(data, List.of(UUID_C, UUID_B), null, Vec3.ZERO);

		ListTag references = new ListTag();
		references.add(new ByteArrayTag(HexFormat.of().parseHex("80000000000000000000000000000000")));
		references.add(new ByteArrayTag(HexFormat.of().parseHex("7fffffffffffffffffffffffffffffff")));
		assertEquals(references, data.get("passengers"));
		assertEquals(null, data.get("Passengers"));
	}

	@Test
	void preservesPassengerPositionInsteadOfVehiclePosition() {
		CompoundTag data = data();

		EntityCapture.writeRelationships(data, List.of(), UUID_A, new Vec3(1.25, 2.5, 3.75));

		assertEquals(List.of(1.25, 2.5, 3.75), data.getList("Pos").orElseThrow().stream()
			.map(value -> value.asDouble().orElseThrow()).toList());
	}

	@Test
	void preservesNavigationSpeedBits() {
		CompoundTag data = new CompoundTag();
		EntityCapture.writeNavigationSpeed(data, -0.0);

		assertEquals(Double.doubleToRawLongBits(-0.0),
			Double.doubleToRawLongBits(EntityCapture.readNavigationSpeed(data)));
	}

	@Test
	void rejectsMissingNavigationSpeed() {
		CompoundTag data = new CompoundTag();
		data.put("navigation", new CompoundTag());

		assertThrows(IllegalStateException.class, () -> EntityCapture.readNavigationSpeed(data));
	}

	@Test
	void writesOverlayValues() {
		CompoundTag data = new CompoundTag();

		EntityCapture.writeOverlay(data, overlay());

		assertEquals(42, data.getIntOr("tick_count", -1));
		assertEquals(0.5F, data.getFloatOr("x_rot_o", -1.0F));
		assertEquals(0.25F, data.getFloatOr("y_rot_o", -1.0F));
		assertEquals(3.5F, data.getFloatOr("move_dist", -1.0F));
		assertTrue(data.getBooleanOr("horizontal_collision", false));
		assertEquals(false, data.getBooleanOr("vertical_collision", true));
		assertTrue(data.getBooleanOr("vertical_collision_below", false));
		assertEquals(false, data.getBooleanOr("minor_horizontal_collision", true));
		assertTrue(data.getBooleanOr("first_tick", false));
	}

	@Test
	void readsOverlayValues() {
		CompoundTag data = new CompoundTag();
		EntityCapture.writeOverlay(data, overlay());

		assertEquals(overlay(), EntityCapture.readOverlay(data));
	}

	@Test
	void rejectsMissingOverlayValue() {
		CompoundTag data = new CompoundTag();
		data.putInt("tick_count", 42);

		assertThrows(IllegalStateException.class, () -> EntityCapture.readOverlay(data));
	}

	@Test
	void rejectsMissingRandomState() {
		CompoundTag data = new CompoundTag();
		EntityCapture.writeOverlay(data, overlay());
		data.put("random", new CompoundTag());

		assertThrows(IllegalStateException.class, () -> EntityCapture.readOverlay(data));
	}
	@Test
	void rejectsCoercedEntityTickCount() {
		CompoundTag data = data();
		EntityCapture.writeOverlay(data, overlay());
		data.putLong("tick_count", 42);

		assertThrows(IllegalStateException.class, () -> EntityCapture.readOverlay(data));
	}

	@Test
	void rejectsInvalidEntityCollisionFlag() {
		CompoundTag data = data();
		EntityCapture.writeOverlay(data, overlay());
		data.putByte("horizontal_collision", (byte) 2);

		assertThrows(IllegalStateException.class, () -> EntityCapture.readOverlay(data));
	}

	@Test
	void preservesSignedZeroInEntityRotationOverlay() {
		CompoundTag data = data();
		var state = new EntityCapture.Overlay(42, -0.0F, 0.25F, 3.5F,
			true, false, true, false, true, overlay().random());

		EntityCapture.writeOverlay(data, state);

		assertEquals(Float.floatToRawIntBits(-0.0F),
			Float.floatToRawIntBits(EntityCapture.readOverlay(data).xRotO()));
	}

	@Test
	void writesMobTargetAsCanonicalUuid() {
		CompoundTag data = data();
		EntityCapture.writeMobTarget(data, UUID_C);

		assertEquals(new ByteArrayTag(HexFormat.of().parseHex("80000000000000000000000000000000")),
			data.get("target"));
	}

	@Test
	void rejectsUnresolvedMobTarget() {
		CompoundTag data = data();
		EntityCapture.writeMobTarget(data, UUID_C);

		assertThrows(IllegalStateException.class, () -> EntityCapture.resolveMobTarget(data, id -> null));
	}

	@Test
	void roundTripsLiveCreeperFuseProgress() {
		CompoundTag data = data();
		var state = new EntityCapture.CreeperSwelling(11, 12, 1);

		EntityCapture.writeCreeperSwelling(data, state);

		assertEquals(state, EntityCapture.readCreeperSwelling(data));
	}

	@Test
	void refusesACreeperSwellingTagWithoutItsCompound() {
		CompoundTag data = data();

		assertThrows(IllegalStateException.class, () -> EntityCapture.readCreeperSwelling(data));
	}

	@Test
	void refusesANavigationSpeedTagWithoutItsCompound() {
		CompoundTag data = data();

		assertThrows(IllegalStateException.class, () -> EntityCapture.readNavigationSpeed(data));
	}

	@Test
	void refusesToWriteANavigationPathIntoATagWithoutItsCompound() {
		CompoundTag data = data();
		var path = new Path(List.of(), BlockPos.ZERO, true);

		assertThrows(IllegalStateException.class, () -> EntityCapture.writeNavigationPath(data, path, null));
	}

	@Test
	void refusesToReadANavigationPathFromATagWithoutItsCompound() {
		CompoundTag data = data();

		assertThrows(IllegalStateException.class, () -> EntityCapture.readNavigationPath(data, null));
	}

	@Test
	void readsTheSavedNavigationPathWhenNoBrainPathIsShared() {
		CompoundTag data = data();
		var path = new Path(List.of(), BlockPos.ZERO, true);
		EntityCapture.writeNavigationSpeed(data, 1.0);
		EntityCapture.writeNavigationPath(data, path, null);

		assertNotNull(EntityCapture.readNavigationPath(data, null));
	}

	@Test
	void refusesAnOverlayTagWithoutItsRandomState() {
		CompoundTag data = new CompoundTag();
		data.putInt("tick_count", 3);
		data.putFloat("x_rot_o", 0.0F);
		data.putFloat("y_rot_o", 0.0F);
		data.putFloat("move_dist", 0.0F);
		data.putBoolean("horizontal_collision", false);
		data.putBoolean("vertical_collision", false);
		data.putBoolean("vertical_collision_below", false);
		data.putBoolean("minor_horizontal_collision", false);
		data.putBoolean("first_tick", false);

		assertThrows(IllegalStateException.class, () -> EntityCapture.readOverlay(data));
	}
}
