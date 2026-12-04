package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class BlockCaptureTest {
	@Test
	void writesBlockEntryGoldenBytes() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("blocks");
		BlockCapture.writeEntry(writer, 1, -2, 3, "minecraft:stone",
			Map.of("waterlogged", "false", "facing", "north"));
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a0000000100000006626c6f636b7309000000010a000000050000000a70726f706572746965730a0000000200000006666163696e6708000000056e6f7274680000000b77617465726c6f67676564080000000566616c7365000000057374617465080000000f6d696e6563726166743a73746f6e6500000001780300000001000000017903fffffffe000000017a0300000003"),
			writer.toByteArray());
	}

	@Test
	void writesBlockEntryWithEmptyProperties() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound().beginList("blocks");
		BlockCapture.writeEntry(writer, 0, 300, 15, "minecraft:air", Map.of());
		writer.end().end();

		assertArrayEquals(HexFormat.of().parseHex(
			"0a0000000100000006626c6f636b7309000000010a000000050000000a70726f706572746965730a00000000000000057374617465080000000d6d696e6563726166743a616972000000017803000000000000000179030000012c000000017a030000000f"),
			writer.toByteArray());
	}
}
