package gladiatorsarius.coworld.common.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The refusal message names the drift, and the install tail does not name the light it cannot have proved yet: the
 * install queues the light rows and the engine publishes them later, so a light-only difference at the install tail is
 * not a difference, while a root field the snapshot lacks is named at both tails.
 */
class ResidentChunkGeneralInstallDifferingFieldsTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(1 << 20, 64, 1 << 20);

	private static byte[] snapshot(byte[] light, boolean lightCorrect, boolean withModData) {
		var writer = new CanonicalWriter().rootCompound();
		writer.putInt("chunk_x", 4);
		writer.putInt("chunk_z", 5);
		writer.putInt("hash_format", 2);
		if (withModData) writer.putByteArray("mod_data", new byte[] {1, 2});
		writer.beginCompound("extra");
		writer.putByteArray("light", light);
		writer.putByte("light_correct", (byte) (lightCorrect ? 1 : 0));
		writer.putLong("sub_tick_count", 0L);
		writer.end();
		return writer.end().toByteArray();
	}

	@Test
	void aLightOnlyDifferenceIsNotNamedAtTheInstallTail() {
		var wanted = snapshot(new byte[] {1, 2, 3}, true, true);
		var after = snapshot(new byte[] {9, 9, 9}, false, true);
		assertEquals(List.of(), ResidentChunkGeneralInstall.differingFields(
			ResidentChunkGeneralInstall.withoutDeferredLight(after, LIMITS),
			ResidentChunkGeneralInstall.withoutDeferredLight(wanted, LIMITS), LIMITS),
			"the install tail compared light it has not published yet");
		assertTrue(ResidentChunkGeneralInstall.differingFields(after, wanted, LIMITS).contains("extra.light"),
			"the verdict tail did not name the light that differs");
	}

	@Test
	void aRootKeyTheSnapshotLacksIsNamed() {
		var wanted = snapshot(new byte[] {1}, true, false);
		var after = snapshot(new byte[] {1}, true, true);
		var named = ResidentChunkGeneralInstall.differingFields(after, wanted, LIMITS);
		assertTrue(named.stream().anyMatch(field -> field.startsWith("root fields") && field.contains("mod_data")),
			"the refusal did not name the root field the snapshot lacks: " + named);
	}
}
