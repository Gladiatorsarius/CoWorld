package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SnapshotArmorStandRestoreTest {
	private static final ChunkPos CAPTURED = new ChunkPos(-1, 2);

	@Test
	void acceptsFiniteStandaloneStateAtNegativeChunkBoundary() {
		assertDoesNotThrow(() -> SnapshotArmorStandRestore.checkStandaloneData(saved(-0.125, 12, 32), CAPTURED));
	}

	@Test
	void declinesAStandaloneEntityInTheAdjacentChunk() {
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotArmorStandRestore.checkStandaloneData(saved(0, 12, 32), CAPTURED));
	}

	@Test
	void declinesNonfiniteVerticalPositionEvenWhenXZMatch() {
		assertThrows(IllegalArgumentException.class,
			() -> SnapshotArmorStandRestore.checkStandaloneData(saved(-0.125, Double.POSITIVE_INFINITY, 32), CAPTURED));
	}

	@Test
	void rejectsNumericCoercionOfNativePosition() {
		var data = saved(-0.125, 12, 32);
		data.getList("Pos").orElseThrow().set(1, FloatTag.valueOf(12.0F));
		assertThrows(IllegalArgumentException.class, () -> SnapshotArmorStandRestore.checkStandaloneData(data, CAPTURED));
	}

	@Test
	void declinesLoadOnlyScoreboardTeamBeforeNativeConstruction() {
		var data = saved(-0.125, 12, 32);
		data.putString("Team", "fixture_team");
		var error = assertThrows(IllegalArgumentException.class,
			() -> SnapshotArmorStandRestore.checkStandaloneData(data, CAPTURED));
		assertEquals("snapshot armor stand contains a load-only team field", error.getMessage());
	}

	@Test
	void declinesARequiredOverlayFieldMissingBeforeNativeConstruction() {
		var data = saved(-0.125, 12, 32);
		data.remove("tick_count");
		assertThrows(IllegalStateException.class, () -> SnapshotArmorStandRestore.checkStandaloneData(data, CAPTURED));
	}

	@SuppressWarnings("removal") // Match the raw DoubleTag shape of a captured canonical root.
	private static CompoundTag saved(double x, double y, double z) {
		var data = new CompoundTag();
		var pos = new ListTag();
		pos.add(new DoubleTag(x));
		pos.add(new DoubleTag(y));
		pos.add(new DoubleTag(z));
		data.put("Pos", pos);
		var rotation = new ListTag();
		rotation.add(FloatTag.valueOf(360.0F));
		rotation.add(FloatTag.valueOf(-18.0F));
		data.put("Rotation", rotation);
		EntityCapture.writeOverlay(data, new EntityCapture.Overlay(42, 0.25F, 360F, 0.5F, false,
			false, false, false, false, new RngCapture.State(RngCapture.State.LEGACY, 13, true, 0.75)));
		return data;
	}
}
