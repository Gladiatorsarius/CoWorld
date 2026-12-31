package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pure parts of an entity restore: the passengers a saved entity lists, the vehicle it rides, the holder it is
 * leashed to, and the data with the link lists taken out.
 *
 * <p>The rest of the class creates and removes entities in a live level, which only a game test can reach.
 */
class EntityRestoreCoreTest {
	private static final UUID FIRST = new UUID(0x00000001L, 0x00000002L);
	private static final UUID SECOND = new UUID(0x00000003L, 0x00000004L);

	private static ByteArrayTag captured(UUID id) {
		var bytes = java.nio.ByteBuffer.allocate(16);
		bytes.putLong(id.getMostSignificantBits());
		bytes.putLong(id.getLeastSignificantBits());
		return new ByteArrayTag(bytes.array());
	}

	private static IntArrayTag vanillaUuid(UUID id) {
		return new IntArrayTag(new int[]{
			(int) (id.getMostSignificantBits() >> 32), (int) id.getMostSignificantBits(),
			(int) (id.getLeastSignificantBits() >> 32), (int) id.getLeastSignificantBits()});
	}

	private static CompoundTag vanillaPassenger(UUID id) {
		var tag = new CompoundTag();
		tag.putString("id", "minecraft:armor_stand");
		tag.put("UUID", new IntArrayTag(new int[]{
			(int) (id.getMostSignificantBits() >> 32), (int) id.getMostSignificantBits(),
			(int) (id.getLeastSignificantBits() >> 32), (int) id.getLeastSignificantBits()}));
		return tag;
	}

	@Test
	void theCapturedPassengerListIsReadAsIdentities() {
		// What a capture writes: a list of sixteen-byte identities, not the vanilla passenger compounds.
		var data = new CompoundTag();
		var passengers = new ListTag();
		passengers.add(captured(FIRST));
		passengers.add(captured(SECOND));
		data.put("passengers", passengers);

		assertEquals(List.of(FIRST, SECOND), EntityRestoreCore.passengersOf(data));
	}

	@Test
	void aVanillaPassengerListIsReadToo() {
		var data = new CompoundTag();
		var passengers = new ListTag();
		passengers.add(vanillaPassenger(FIRST));
		data.put("Passengers", passengers);

		assertEquals(List.of(FIRST), EntityRestoreCore.passengersOf(data));
	}

	@Test
	void theVehicleAnEntityRidesIsRead() {
		var data = new CompoundTag();
		data.put("vehicle", captured(SECOND));

		assertEquals(java.util.Optional.of(SECOND), EntityRestoreCore.vehicleOf(data));
		assertTrue(EntityRestoreCore.vehicleOf(new CompoundTag()).isEmpty());
	}

	@Test
	void aVanillaPassengerUuidWithItsHighIntSetIsReadBackExactly() {
		// A vanilla entity UUID is four ints, and the first one carries the high half of the most significant bits.
		// A passenger whose first int is non-zero shows that the high half is shifted into place, not shifted away.
		var id = new UUID(0x0000000100000002L, 0x0000000300000004L);
		var passengers = new ListTag();
		passengers.add(vanillaPassenger(id));
		var data = new CompoundTag();
		data.put("Passengers", passengers);

		assertEquals(java.util.List.of(id), EntityRestoreCore.passengersOf(data));
	}

	@Test
	void theEntityAMemberIsLeashedToIsRead() {
		// The form Leashable writes: "leash" is a compound that names the holder's identity under the same key again.
		var holder = new CompoundTag();
		holder.put("leash", vanillaUuid(SECOND));
		var data = new CompoundTag();
		data.put("leash", holder);

		assertEquals(java.util.Optional.of(SECOND), EntityRestoreCore.leashHolderOf(data));
		assertTrue(EntityRestoreCore.leashHolderOf(new CompoundTag()).isEmpty(), "no leash, no holder");

		// The same identity with the xor's wrapper left out: the link's meaning does not depend on the nesting.
		var bare = new CompoundTag();
		bare.put("leash", vanillaUuid(FIRST));
		assertEquals(java.util.Optional.of(FIRST), EntityRestoreCore.leashHolderOf(bare));
	}

	@Test
	void aLeashOnAFenceKnotNamesNoEntity() {
		// The other side of LeashData.CODEC: a block position, three ints, which is not a holder this side can attach.
		var data = new CompoundTag();
		data.put("leash", new IntArrayTag(new int[]{12, 64, -7}));

		assertTrue(EntityRestoreCore.leashHolderOf(data).isEmpty());
	}

	@Test
	void anEntityWithNoPassengerListHasNone() {
		assertTrue(EntityRestoreCore.passengersOf(new CompoundTag()).isEmpty());
	}

	@Test
	void aPassengerWithoutAVanillaUuidIsNotAnIdentity() {
		var data = new CompoundTag();
		var passengers = new ListTag();
		passengers.add(new CompoundTag());
		data.put("Passengers", passengers);

		assertTrue(EntityRestoreCore.passengersOf(data).isEmpty());
	}

	@Test
	void theLinksAreTakenOutWithoutTouchingTheOriginal() {
		var data = new CompoundTag();
		var passengers = new ListTag();
		passengers.add(captured(FIRST));
		data.put("passengers", passengers);
		data.put("vehicle", captured(SECOND));
		data.putString("id", "minecraft:oak_boat");

		var without = EntityRestoreCore.withoutPassengers(data);

		assertFalse(without.contains("passengers"), "the entity is created without creating its passengers too");
		assertFalse(without.contains("vehicle"), "and without riding something that is not there yet");
		assertEquals("minecraft:oak_boat", without.getStringOr("id", ""));
		assertTrue(data.contains("passengers"), "the caller's data is not changed");
	}
}
