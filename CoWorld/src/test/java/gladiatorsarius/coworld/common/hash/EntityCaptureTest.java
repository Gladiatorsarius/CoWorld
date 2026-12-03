package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityCaptureTest {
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
}
