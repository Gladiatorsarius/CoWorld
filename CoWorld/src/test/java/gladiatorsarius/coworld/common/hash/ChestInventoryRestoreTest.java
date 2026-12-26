package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChestInventoryRestoreTest {
	@Test
	void allowsChangesOnlyToSavedSlotsOfTheSameNamedPlainChest() {
		var current = chest("Same");
		var incoming = chest("Same");
		incoming.put("Items", new ListTag());
		assertDoesNotThrow(() -> ChestInventoryRestore.requireSamePlainMetadata(current, incoming));
	}

	@Test
	void refusesCaptureWithDifferentChestName() {
		assertThrows(IllegalArgumentException.class,
			() -> ChestInventoryRestore.requireSamePlainMetadata(chest("Before"), chest("After")));
	}

	@Test
	void refusesNativeLootTableWithoutTryingToUnpackIt() {
		var incoming = chest("Same");
		incoming.putString("LootTable", "minecraft:chests/simple_dungeon");
		assertThrows(IllegalArgumentException.class,
			() -> ChestInventoryRestore.requireSamePlainMetadata(chest("Same"), incoming));
	}

	@Test
	void refusesNonemptyNativeComponents() {
		var incoming = chest("Same");
		incoming.getCompound("components").orElseThrow().putInt("unexpected", 1);
		assertThrows(IllegalArgumentException.class,
			() -> ChestInventoryRestore.requireSamePlainMetadata(chest("Same"), incoming));
	}

	@Test
	void refusesComponentsWithTheWrongNativeType() {
		var incoming = chest("Same");
		incoming.putString("components", "not a compound");
		assertThrows(IllegalArgumentException.class,
			() -> ChestInventoryRestore.requireSamePlainMetadata(chest("Same"), incoming));
	}

	private static CompoundTag chest(String name) {
		var data = new CompoundTag();
		data.putString("id", "minecraft:chest");
		data.putString("CustomName", name);
		data.put("components", new CompoundTag());
		return data;
	}
}
