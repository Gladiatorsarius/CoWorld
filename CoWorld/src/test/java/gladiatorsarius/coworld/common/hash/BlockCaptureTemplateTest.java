package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BlockCaptureTemplateTest {
	@Test
	void templateEntryMatchesThePerValueEntry() {
		Map<String, String> properties = Map.of("waterlogged", "false", "facing", "north");
		BlockCapture.Template template = BlockCapture.template("minecraft:oak_stairs", properties);

		assertArrayEquals(perValue(1, -2, 3, "minecraft:oak_stairs", properties),
			fromTemplate(template, 1, -2, 3));
	}

	@Test
	void templateEntryMatchesForAStateWithoutProperties() {
		BlockCapture.Template template = BlockCapture.template("minecraft:air", Map.of());

		assertArrayEquals(perValue(0, 300, 15, "minecraft:air", Map.of()), fromTemplate(template, 0, 300, 15));
	}

	@Test
	void templateKeepsTheFullChunkCoordinateRange() {
		BlockCapture.Template template = BlockCapture.template("minecraft:stone", Map.of());

		assertArrayEquals(perValue(Integer.MIN_VALUE, Integer.MAX_VALUE, -1, "minecraft:stone", Map.of()),
			fromTemplate(template, Integer.MIN_VALUE, Integer.MAX_VALUE, -1));
	}

	@Test
	void aStateWhoseValuesCannotBeLocatedFallsBackToThePerValuePath() {
		// The sentinel bytes appear in the state name as well as in its coordinate values, so the template refuses
		// rather than poking whichever occurrence it found first.
		BlockCapture.Template template = BlockCapture.template("minecraft:\u007f\u005a\u0000\u0001", Map.of());

		assertNull(template.bytes());
	}

	private static byte[] perValue(int x, int y, int z, String state, Map<String, String> properties) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		BlockCapture.writeEntry(writer, x, y, z, state, properties);
		writer.end().end();
		return writer.toByteArray();
	}

	private static byte[] fromTemplate(BlockCapture.Template template, int x, int y, int z) {
		byte[] bytes = template.bytes().clone();
		poke(bytes, template.xOffset(), x);
		poke(bytes, template.yOffset(), y);
		poke(bytes, template.zOffset(), z);
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addEntry(bytes, bytes.length);
		writer.end().end();
		return writer.toByteArray();
	}

	private static void poke(byte[] bytes, int offset, int value) {
		bytes[offset] = (byte) (value >>> 24);
		bytes[offset + 1] = (byte) (value >>> 16);
		bytes[offset + 2] = (byte) (value >>> 8);
		bytes[offset + 3] = (byte) value;
	}
}
