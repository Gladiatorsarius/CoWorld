package gladiatorsarius.coworld.common.hash;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The adapter's capture lines, in the shape docs/adapter.md's logging plan states.
 *
 * <p>The plan fixes the tag, the field order and that only counts travel; it also forbids logging positions. This
 * pins the exact line, so a later change to the format has to change the plan in the same commit, and it fails if a
 * chunk coordinate ever reaches the message.
 */
class AdapterLogTest {
	private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");

	@Test
	void captureStartNamesTheUnitAndTickOnly() {
		assertEquals("[adapter] capture start unit=minecraft:overworld tick=42",
			AdapterLog.captureStart(OVERWORLD, 42));
	}

	@Test
	void captureEndCarriesEveryCountAndTheElapsedMicros() {
		assertEquals("[adapter] capture end unit=minecraft:overworld tick=42 blocks=3 block_entities=2 entities=1"
				+ " block_ticks=4 fluid_ticks=0 elapsed_us=7",
			AdapterLog.captureEnd(OVERWORLD, 42, 3, 2, 1, 4, 0, 7));
	}

	@Test
	void captureLinesNeverCarryAChunkCoordinate() {
		String line = AdapterLog.captureEnd(OVERWORLD, 42, 3, 2, 1, 4, 0, 7);
		assertFalse(line.contains("chunk_x") || line.contains("chunk_z") || line.contains("pos="),
			"adapter.md forbids logging positions: " + line);
		assertTrue(line.startsWith("[adapter] "), "every adapter line carries the tag: " + line);
	}
}
