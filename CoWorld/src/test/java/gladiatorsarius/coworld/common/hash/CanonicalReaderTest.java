package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanonicalReaderTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(4096, 64, 128);

	@Test
	void roundTripsEveryTagAndPinnedJvmQuietNanAndSignedZeroBits() {
		var source = new CanonicalWriter().rootCompound().putByte("b", (byte) -3).putShort("s", (short) -19)
			.putInt("i", -29).putLong("l", Long.MIN_VALUE).putFloat("f", Float.intBitsToFloat(0xffc10203))
			.putFloat("float_zero", -0.0f).putDouble("d", -0.0)
			.putDouble("nan", Double.longBitsToDouble(0x7ff800000001230aL))
			.putString("str", "é😀").putByteArray("ba", new byte[] {0, -1})
			.putIntArray("ia", new int[] {0, Integer.MIN_VALUE}).putLongArray("la", new long[] {Long.MAX_VALUE});
		source.beginList("mixed").addInt(12).addString("text").addCompound().end().end();
		source.beginCompound("𐀀").end().beginCompound("\ue000").end();
		byte[] input = source.end().toByteArray();
		CompoundTag root = CanonicalReader.decodeRoot(input, LIMITS);
		var rewritten = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, rewritten);
		assertArrayEquals(input, rewritten.end().toByteArray());
	}

	/** Each limit's own smallest value is valid, and the depth ceiling is 128 rather than 127. */
	@Test
	void theLimitsAcceptTheirOwnBoundaries() {
		assertDoesNotThrow(() -> new CanonicalReader.Limits(1, 1, 1));
		assertDoesNotThrow(() -> new CanonicalReader.Limits(1, 128, 1),
			"the documented depth ceiling is itself allowed");
		assertThrows(IllegalArgumentException.class, () -> new CanonicalReader.Limits(0, 1, 1));
		assertThrows(IllegalArgumentException.class, () -> new CanonicalReader.Limits(1, 0, 1));
		assertThrows(IllegalArgumentException.class, () -> new CanonicalReader.Limits(1, 129, 1));
		assertThrows(IllegalArgumentException.class, () -> new CanonicalReader.Limits(1, 1, 0));
	}

	/** A payload exactly as long as the budget allows is accepted, not refused by one byte. */
	@Test
	void aPayloadOfExactlyTheAllowedLengthIsAccepted() {
		byte[] input = new CanonicalWriter().rootCompound().putByte("b", (byte) 1).end().toByteArray();

		CompoundTag root = CanonicalReader.decodeRoot(input,
			new CanonicalReader.Limits(input.length, 8, 16));

		assertEquals((byte) 1, root.getByte("b").orElseThrow());
	}

	/** A declared count is measured against the bytes left by dividing, so an oversized one is a count fault. */
	@Test
	void aCountLargerThanTheRemainingBytesIsRefusedAsACount() {
		byte[] input = new CanonicalWriter().rootCompound().putIntArray("a", new int[]{1}).end().toByteArray();
		input[14] = 2;

		var failure = assertThrows(IllegalArgumentException.class,
			() -> CanonicalReader.decodeRoot(input, LIMITS));

		assertTrue(failure.getMessage().endsWith("invalid count"), failure.getMessage());
	}

	/** An element of a list is one level deeper than the list, so a nesting through it can pass the limit. */
	@Test
	void aCompoundInsideAListCountsTheListsLevel() {
		byte[] input = new CanonicalWriter().rootCompound().beginList("l").addCompound()
			.beginCompound("nested").end().end().end().end().toByteArray();

		assertThrows(IllegalArgumentException.class,
			() -> CanonicalReader.decodeRoot(input, new CanonicalReader.Limits(128, 3, 16)),
			"the compound inside the list is deeper than the caller allows");
		assertDoesNotThrow(() -> CanonicalReader.decodeRoot(input, new CanonicalReader.Limits(128, 4, 16)),
			"the same input is read one level deeper");
	}

	/** A list holds exactly the elements it declares, no more. */
	@Test
	void aListHoldsExactlyItsElements() {
		byte[] input = new CanonicalWriter().rootCompound().beginList("l").addInt(1).addInt(2).end().end()
			.toByteArray();

		CompoundTag root = CanonicalReader.decodeRoot(input, LIMITS);

		assertEquals(2, root.getList("l").orElseThrow().size());
	}

	@Test
	void decodedArraysDoNotAliasTheInput() {
		byte[] input = hex("0a000000010000000161070000000107");
		CompoundTag root = CanonicalReader.decodeRoot(input, LIMITS);
		input[input.length - 1] = 8;
		assertArrayEquals(new byte[] {7}, root.getByteArray("a").orElseThrow());
	}

	@Test
	void refusesDuplicateKeys() {
		assertInvalid("0a000000020000000161010100000001610101");
	}

	@Test
	void refusesUnsortedKeys() {
		assertInvalid("0a000000020000000162010100000001610101");
	}

	@Test
	void refusesMalformedUtf8() {
		assertInvalid("0a0000000100000001610800000002c080");
	}

	@Test
	void refusesTrailingBytesAndUnexpectedRootTag() {
		assertInvalid("0a0000000000");
		assertInvalid("0900000000");
	}

	@Test
	void refusesUnknownNestedTag() {
		assertInvalid("0a000000010000000161ff0000");
	}

	@Test
	void refusesArrayCountThatCannotFitTheInput() {
		assertInvalid("0a0000000100000001610c4000000000");
		assertInvalid("0a00000001000000016107ffffffff");
	}

	@Test
	void refusesTruncatedNumericValue() {
		assertInvalid("0a00000001000000016104ffffffff");
	}

	@Test
	void enforcesCallerByteLimit() {
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalReader.decodeRoot(hex("0a00000000"), new CanonicalReader.Limits(4, 1, 1)));
	}

	@Test
	void enforcesCallerDepthLimit() {
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalReader.decodeRoot(hex("0a0000000100000001610a00000000"),
				new CanonicalReader.Limits(128, 1, 3)));
	}

	@Test
	void enforcesTheHardDepthCeilingWhenCreatingPolicy() {
		assertEquals(128, new CanonicalReader.Limits(8192, 128, 1024).depth());
		assertThrows(IllegalArgumentException.class, () -> new CanonicalReader.Limits(8192, 129, 1024));
	}

	@Test
	void acceptsWriterOutputAtExactly128Levels() {
		byte[] encoded = nestedCompounds(128);
		CompoundTag decoded = CanonicalReader.decodeRoot(encoded, new CanonicalReader.Limits(4096, 128, 256));
		var rewritten = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(decoded, rewritten);
		assertArrayEquals(encoded, rewritten.end().toByteArray());
	}

	@Test
	void rejectsWriterOutputAt129LevelsDespiteOtherBudgetRemaining() {
		byte[] encoded = nestedCompounds(129);
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalReader.decodeRoot(encoded, new CanonicalReader.Limits(4096, 128, 256)));
	}

	@Test
	void enforcesCallerNodeLimitAcrossNestedCollections() {
		byte[] root = hex("0a000000010000000161090000000201ff0101");
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalReader.decodeRoot(root, new CanonicalReader.Limits(128, 3, 3)));
		assertEquals(2, CanonicalReader.decodeRoot(root, new CanonicalReader.Limits(128, 3, 4))
			.getList("a").orElseThrow().size());
	}

	private static byte[] nestedCompounds(int depth) {
		var writer = new CanonicalWriter().rootCompound();
		for (int level = 1; level < depth; level++) writer.beginCompound("nested");
		for (int level = 0; level < depth; level++) writer.end();
		return writer.toByteArray();
	}

	private static void assertInvalid(String bytes) {
		assertThrows(IllegalArgumentException.class, () -> CanonicalReader.decodeRoot(hex(bytes), LIMITS));
	}

	private static byte[] hex(String bytes) {
		return HexFormat.of().parseHex(bytes);
	}
}
