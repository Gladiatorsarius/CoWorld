package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalWriterTest {
	@Test
	void writesByteTagAndValue() {
		assertEncodes("0a000000010000000176017f", writer -> writer.putByte("v", (byte) 0x7f));
	}

	@Test
	void writesShortTagAndValue() {
		assertEncodes("0a00000001000000017602fffe", writer -> writer.putShort("v", (short) -2));
	}

	@Test
	void writesIntTagAndValue() {
		assertEncodes("0a0000000100000001760301020304", writer -> writer.putInt("v", 0x01020304));
	}

	@Test
	void writesLongTagAndValue() {
		assertEncodes("0a000000010000000176040102030405060708",
			writer -> writer.putLong("v", 0x0102030405060708L));
	}

	@Test
	void writesFloatTagAndPreservesNanPayload() {
		assertEncodes("0a000000010000000176057fc00001",
			writer -> writer.putFloat("v", Float.intBitsToFloat(0x7fc00001)));
	}

	@Test
	void writesFloatTagAndPreservesNegativeZero() {
		assertEncodes("0a0000000100000001760580000000", writer -> writer.putFloat("v", -0.0f));
	}

	@Test
	void writesDoubleTagAndPreservesNanPayload() {
		assertEncodes("0a000000010000000176067ff8000000000001",
			writer -> writer.putDouble("v", Double.longBitsToDouble(0x7ff8000000000001L)));
	}

	@Test
	void writesStringTagWithLengthPrefixAndUtf8() {
		assertEncodes("0a0000000100000001760800000002c3a9", writer -> writer.putString("v", "é"));
	}

	@Test
	void writesSupplementaryCodePointAsFourByteUtf8() {
		assertEncodes("0a0000000100000001760800000004f0908080",
			writer -> writer.putString("v", "\uD800\uDC00"));
	}

	@Test
	void writesByteArrayTagWithCountAndRawBytes() {
		assertEncodes("0a0000000100000001760700000003010203",
			writer -> writer.putByteArray("v", new byte[] {1, 2, 3}));
	}

	@Test
	void writesIntArrayTagWithCountAndElements() {
		assertEncodes("0a0000000100000001760b0000000200000001ffffffff",
			writer -> writer.putIntArray("v", new int[] {1, -1}));
	}

	@Test
	void writesLongArrayTagWithCountAndElements() {
		assertEncodes("0a0000000100000001760c000000010000000000000001",
			writer -> writer.putLongArray("v", new long[] {1}));
	}

	@Test
	void writesListTagWithCountAndElements() {
		assertEncodes("0a0000000100000001760900000002"
			+ "080000000161080000000162", writer -> {
			writer.beginList("v");
			writer.addString("a");
			writer.addString("b");
			writer.end();
		});
	}

	@Test
	void writesEmptyListWithZeroCount() {
		assertEncodes("0a0000000100000001760900000000", writer -> {
			writer.beginList("v");
			writer.end();
		});
	}

	@Test
	void writesEmptyCompoundWithZeroCount() {
		assertEncodes("0a0000000100000001760a00000000", writer -> {
			writer.beginCompound("v");
			writer.end();
		});
	}

	@Test
	void sortsCompoundKeysByUnsignedUtf8Bytes() {
		assertEncodes("0a00000002000000017a030000000100000003efbfbf0300000002", writer -> {
			writer.putInt("z", 1);
			writer.putInt("\uFFFF", 2);
		});
	}

	@Test
	void preservesListElementOrder() {
		assertEncodes("0a0000000100000001760900000002"
				+ "0a0000000100000001780300000001"
				+ "0a0000000100000001780300000002", writer -> {
			writer.beginList("v");
			writer.addCompound();
			writer.putInt("x", 1);
			writer.end();
			writer.addCompound();
			writer.putInt("x", 2);
			writer.end();
			writer.end();
		});
	}

	@Test
	void rejectsDuplicateCompoundKeys() {
		CanonicalWriter writer = writer();

		assertThrows(IllegalArgumentException.class, () -> {
			writer.putInt("a", 1);
			writer.putInt("a", 2);
		});
	}

	@Test
	void duplicateKeyRejectionKeepsFirstValue() {
		CanonicalWriter writer = writer();
		writer.putInt("a", 1);

		assertThrows(IllegalArgumentException.class, () -> writer.putInt("a", 2));
		writer.end();

		assertArrayEquals(hex("0a0000000100000001610300000001"), writer.toByteArray());
	}

	@Test
	void rejectsUnpairedHighSurrogateInString() {
		CanonicalWriter writer = writer();

		assertThrows(IllegalArgumentException.class, () -> writer.putString("v", "\uD800"));
	}

	@Test
	void rejectsUnpairedLowSurrogateInString() {
		CanonicalWriter writer = writer();

		assertThrows(IllegalArgumentException.class, () -> writer.putString("v", "\uDC00"));
	}

	@Test
	void rejectsUnpairedSurrogateInKey() {
		CanonicalWriter writer = writer();

		assertThrows(IllegalArgumentException.class, () -> writer.putInt("\uD800", 1));
	}

	@Test
	void rejectsUnclosedRoot() {
		CanonicalWriter writer = writer();

		assertThrows(IllegalStateException.class, writer::toByteArray);
	}

	@Test
	void rejectsSecondEnd() {
		CanonicalWriter writer = writer();
		writer.end();

		assertThrows(IllegalStateException.class, writer::end);
	}

	private static CanonicalWriter writer() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		return writer;
	}

	private static void assertEncodes(String expectedHex, Consumer<CanonicalWriter> body) {
		CanonicalWriter writer = writer();
		body.accept(writer);
		writer.end();
		assertArrayEquals(hex(expectedHex), writer.toByteArray());
	}

	private static byte[] hex(String value) {
		return HexFormat.of().parseHex(value);
	}
}
