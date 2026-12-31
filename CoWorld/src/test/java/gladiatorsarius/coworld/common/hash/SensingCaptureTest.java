package gladiatorsarius.coworld.common.hash;

import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.ai.sensing.Sensing;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SensingCaptureTest {
	private static final UUID TARGET = new UUID(0, 7);

	@BeforeAll
	static void verifySites() throws AdapterAccessor.Mismatch {
		SensingCapture.verifySites();
	}

	@Test
	void restoresVisibilityUsingTheDestinationEntityId() throws ReflectiveOperationException {
		Sensing source = new Sensing(null);
		cache(source, "seen").add(17);
		Sensing restored = new Sensing(null);

		CompoundTag snapshot = SensingCapture.capture(source, id -> TARGET);
		SensingCapture.prepare(restored, snapshot, id -> TARGET.equals(id) ? OptionalInt.of(99) : OptionalInt.empty()).run();

		assertEquals(IntSet.of(99), cache(restored, "seen"));
	}

	@Test
	void dropsUnresolvedCachedIdsAtCapture() throws ReflectiveOperationException {
		Sensing source = new Sensing(null);
		cache(source, "unseen").add(17);

		CompoundTag snapshot = SensingCapture.capture(source, id -> null);

		assertEquals(new ListTag(), snapshot.get("unseen"));
	}

	@Test
	void rejectsConflictingVisibilityBeforeApplying() {
		Sensing restored = new Sensing(null);
		CompoundTag snapshot = new CompoundTag();
		ListTag targets = new ListTag();
		targets.add(EntityCapture.uuidTag(TARGET));
		snapshot.put("seen", targets);
		snapshot.put("unseen", targets);

		assertThrows(IllegalStateException.class, () ->
			SensingCapture.prepare(restored, snapshot, id -> OptionalInt.empty()));
	}

	private static IntSet cache(Sensing sensing, String name) throws ReflectiveOperationException {
		var field = Sensing.class.getDeclaredField(name);
		field.setAccessible(true);
		return (IntSet) field.get(sensing);
	}
}
