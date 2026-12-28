package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The two pure parts of an entity restore: the passengers a saved entity lists, and the data with that list taken out.
 *
 * <p>The rest of the class creates and removes entities in a live level, which only a game test can reach.
 */
class EntityRestoreCoreTest {
	private static final UUID FIRST = new UUID(0x00000001L, 0x00000002L);
	private static final UUID SECOND = new UUID(0x00000003L, 0x00000004L);

	private static CompoundTag passenger(UUID id) {
		var tag = new CompoundTag();
		tag.putString("id", "minecraft:armor_stand");
		tag.put("UUID", new IntArrayTag(new int[]{
			(int) (id.getMostSignificantBits() >> 32), (int) id.getMostSignificantBits(),
			(int) (id.getLeastSignificantBits() >> 32), (int) id.getLeastSignificantBits()}));
		return tag;
	}

	@Test
	void thePassengerListIsReadAsIdentities() {
		var data = new CompoundTag();
		var passengers = new ListTag();
		passengers.add(passenger(FIRST));
		passengers.add(passenger(SECOND));
		data.put("Passengers", passengers);

		assertEquals(List.of(FIRST, SECOND), EntityRestoreCore.passengersOf(data));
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
	void thePassengerListIsTakenOutWithoutTouchingTheOriginal() {
		var data = new CompoundTag();
		var passengers = new ListTag();
		passengers.add(passenger(FIRST));
		data.put("Passengers", passengers);
		data.putString("id", "minecraft:oak_boat");

		var without = EntityRestoreCore.withoutPassengers(data);

		assertFalse(without.contains("Passengers"), "the entity is created without creating its passengers too");
		assertEquals("minecraft:oak_boat", without.getStringOr("id", ""));
		assertTrue(data.contains("Passengers"), "the caller's data is not changed");
	}
}
