package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VisibilityMemoryCaptureTest {
	@Test
	void roundTripsTheVanillaEmptyVisibilityMemory() {
		var empty = NearestVisibleLivingEntities.empty();

		CompoundTag snapshot = VisibilityMemoryCapture.capture(empty);

		assertEquals(new ListTag(), snapshot.get("nearby"));
		assertSame(empty, VisibilityMemoryCapture.read(snapshot, null, id -> null));
	}

	@Test
	void rejectsAVisibilityResultOutsideTheNearbyList() {
		CompoundTag snapshot = new CompoundTag();
		ListTag cached = new ListTag();
		CompoundTag entry = new CompoundTag();
		entry.put("uuid", EntityCapture.uuidTag(new UUID(0, 7)));
		entry.putBoolean("visible", true);
		cached.add(entry);
		snapshot.put("nearby", new ListTag());
		snapshot.put("cached", cached);

		assertThrows(IllegalStateException.class, () -> VisibilityMemoryCapture.read(snapshot, null, id -> null));
	}
}
