package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
	void writesEveryTypeAsListElement() {
		assertEncodes("0a000000010000000176090000000c"
			+ "017f"
			+ "02fffe"
			+ "0301020304"
			+ "040102030405060708"
			+ "0580000000"
			+ "063ff0000000000000"
			+ "0700000003010203"
			+ "080000000161"
			+ "0900000001080000000178"
			+ "0a0000000100000001780300000001"
			+ "0b0000000100000001"
			+ "0c000000010000000000000001", writer -> {
			writer.beginList("v");
			writer.addByte((byte) 0x7f);
			writer.addShort((short) -2);
			writer.addInt(0x01020304);
			writer.addLong(0x0102030405060708L);
			writer.addFloat(-0.0f);
			writer.addDouble(1.0);
			writer.addByteArray(new byte[] {1, 2, 3});
			writer.addString("a");
			writer.addList();
			writer.addString("x");
			writer.end();
			writer.addCompound();
			writer.putInt("x", 1);
			writer.end();
			writer.addIntArray(new int[] {1});
			writer.addLongArray(new long[] {1});
			writer.end();
		});
	}

	@Test
	void writesUuidAsSixteenByteArrayMostSignificantFirst() {
		assertEncodes("0a0000000100000001760700000010" + "000102030405060708090a0b0c0d0e0f",
			writer -> writer.putUuid("v",
				new UUID(0x0001020304050607L, 0x08090a0b0c0d0e0fL)));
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

	/**
	 * A list's elements count in the frame's member tally without passing through the member bookkeeping, so a list
	 * that already holds more elements than the tally was sized for still has to take a compound after them.
	 */
	@Test
	void writesACompoundAfterMoreThanEightListElements() {
		var writer = new CanonicalWriter().rootCompound().beginList("l");
		for (int i = 0; i < 9; i++) {
			writer.addInt(i);
		}
		writer.addCompound().putInt("a", 9).end();
		writer.end();
		writer.end();

		assertTrue(writer.toByteArray().length > 0);
	}

	/**
	 * Every member and element call returns the writer itself, so a capture can write a whole compound as one chain.
	 * A call that handed back null would break the chain at that member and nowhere else.
	 */
	@Test
	void chainsEveryKindOfMemberAndElement() {
		var writer = new CanonicalWriter().rootCompound()
			.putByte("a", (byte) 1)
			.putShort("b", (short) 2)
			.putInt("c", 3)
			.putLong("d", 4L)
			.putFloat("e", 5.5f)
			.putDouble("f", 6.5d)
			.putString("g", "seven")
			.beginList("h")
			.addByte((byte) 8)
			.addShort((short) 9)
			.addInt(10)
			.addLong(11L)
			.addFloat(12.5f)
			.addDouble(13.5d)
			.addString("fourteen")
			.end()
			.end();

		assertTrue(writer.toByteArray().length > 0);
	}

	@Test
	void chainsEveryArrayAndNestedValueCall() {
		var writer = new CanonicalWriter().rootCompound()
			.putByteArray("a", new byte[]{1})
			.putIntArray("b", new int[]{2})
			.putLongArray("c", new long[]{3L})
			.putUuid("d", new UUID(0L, 4L))
			.beginList("e")
			.addByteArray(new byte[]{5})
			.addIntArray(new int[]{6})
			.addLongArray(new long[]{7L})
			.addCompound()
			.putInt("f", 8)
			.end()
			.addList()
			.addInt(9)
			.end()
			.end()
			.end();

		assertTrue(writer.toByteArray().length > 0);
	}

	/** A value call is a member or an element of something: outside its parent it has nowhere to go. */
	@Test
	void refusesAValueOutsideACompoundOrList() {
		var outside = new CanonicalWriter();

		assertThrows(IllegalStateException.class, () -> outside.putInt("a", 1));
		assertThrows(IllegalStateException.class, () -> outside.addByte((byte) 1));
		assertThrows(IllegalStateException.class, () -> outside.addCompound());
		assertThrows(IllegalStateException.class, () -> outside.addList());
	}

	/** An element belongs to a list, not to the root compound, and a member belongs to a compound. */
	@Test
	void refusesAnElementInACompoundAndAMemberInAList() {
		assertThrows(IllegalStateException.class, () -> new CanonicalWriter().rootCompound().addInt(1));
		assertThrows(IllegalStateException.class,
			() -> new CanonicalWriter().rootCompound().beginList("a").putInt("b", 1));
	}

	/** An entry is at least one byte and never more bytes than the array holds. */
	@Test
	void refusesAnEntryLengthOutsideItsBytes() {
		var shortest = new CanonicalWriter().rootCompound().beginList("l");
		shortest.addEntry(new byte[]{7}, 1);
		shortest.end().end();
		assertTrue(shortest.toByteArray().length > 0);

		var writer = new CanonicalWriter().rootCompound().beginList("l");
		assertThrows(IllegalArgumentException.class, () -> writer.addEntry(new byte[]{1}, 0));
		assertThrows(IllegalArgumentException.class, () -> writer.addEntry(new byte[]{1}, 2));
	}

	/** Every value call is a member or an element of something, so outside its parent it has nowhere to go. */
	@Test
	void refusesEveryValueCallOutsideItsParent() {
		var calls = new java.util.LinkedHashMap<String, java.util.function.Consumer<CanonicalWriter>>();
		calls.put("beginCompound", writer -> writer.beginCompound("a"));
		calls.put("beginList", writer -> writer.beginList("a"));
		calls.put("putShort", writer -> writer.putShort("a", (short) 1));
		calls.put("putLong", writer -> writer.putLong("a", 1L));
		calls.put("putFloat", writer -> writer.putFloat("a", 1f));
		calls.put("putDouble", writer -> writer.putDouble("a", 1d));
		calls.put("putString", writer -> writer.putString("a", "b"));
		calls.put("putByteArray", writer -> writer.putByteArray("a", new byte[]{1}));
		calls.put("putIntArray", writer -> writer.putIntArray("a", new int[]{1}));
		calls.put("putLongArray", writer -> writer.putLongArray("a", new long[]{1L}));
		calls.put("addShort", writer -> writer.addShort((short) 1));
		calls.put("addLong", writer -> writer.addLong(1L));
		calls.put("addFloat", writer -> writer.addFloat(1f));
		calls.put("addDouble", writer -> writer.addDouble(1d));
		calls.put("addString", writer -> writer.addString("a"));
		calls.put("addByteArray", writer -> writer.addByteArray(new byte[]{1}));
		calls.put("addIntArray", writer -> writer.addIntArray(new int[]{1}));
		calls.put("addLongArray", writer -> writer.addLongArray(new long[]{1L}));

		calls.forEach((name, call) ->
			assertThrows(IllegalStateException.class, () -> call.accept(new CanonicalWriter()), name));
	}

	/** One writer writes one root compound, however far the first one got. */
	@Test
	void refusesASecondRootCompound() {
		var writer = new CanonicalWriter().rootCompound().putInt("a", 1).end();

		assertThrows(IllegalStateException.class, writer::rootCompound);
	}

	/** Nesting deeper than the writer's first stack is still a compound, so the stack has to grow. */
	@Test
	void writesTwelveNestedCompounds() {
		var writer = new CanonicalWriter().rootCompound();
		for (int i = 0; i < 12; i++) {
			writer.beginCompound("a" + i);
		}
		writer.putInt("leaf", 1);
		for (int i = 0; i < 13; i++) {
			writer.end();
		}

		assertTrue(writer.toByteArray().length > 0);
	}

	/** A capture writes whole arrays, which are larger than the writer's first buffer. */
	@Test
	void writesAByteArrayLargerThanTheFirstBuffers() {
		var value = new byte[200_000];
		new java.util.Random(5L).nextBytes(value);

		var writer = new CanonicalWriter().rootCompound().putByteArray("a", value).end();

		assertArrayEquals(value, lastBytes(writer.toByteArray(), value.length));
	}

	private static byte[] lastBytes(byte[] encoded, int count) {
		return java.util.Arrays.copyOfRange(encoded, encoded.length - count, encoded.length);
	}

	/**
	 * Keys that share their first eight bytes are told apart by the bytes after them, so the order does not depend on
	 * the order the members were written in.
	 */
	@Test
	void sortsKeysThatShareTheirFirstEightBytesByTheRest() {
		var writtenBackwards = new CanonicalWriter().rootCompound()
			.putInt("aaaaaaaaZ", 1)
			.putInt("aaaaaaaaA", 2)
			.end();
		var writtenForwards = new CanonicalWriter().rootCompound()
			.putInt("aaaaaaaaA", 2)
			.putInt("aaaaaaaaZ", 1)
			.end();

		assertArrayEquals(writtenForwards.toByteArray(), writtenBackwards.toByteArray());
	}

	/**
	 * A compound inside another one is written where it stands and then moved down over the space its own members
	 * took, which is the path a chunk's nested compounds take and the one no test reached.
	 */
	@Test
	void writesANestedCompoundWithTwoMembers() {
		var writer = new CanonicalWriter().rootCompound()
			.beginCompound("inner")
			.putInt("b", 2)
			.putInt("a", 1)
			.end()
			.end();

		assertArrayEquals(hex("0a00000001" + "00000005696e6e6572" + "0a00000002"
			+ "00000001610300000001" + "00000001620300000002"), writer.toByteArray());
	}

	@Test
	void writesANestedCompoundWithOneMember() {
		var writer = new CanonicalWriter().rootCompound()
			.beginCompound("inner")
			.putInt("a", 1)
			.end()
			.end();

		assertArrayEquals(hex("0a00000001" + "00000005696e6e6572" + "0a00000001"
			+ "00000001610300000001"), writer.toByteArray());
	}

	@Test
	void writesANestedEmptyCompound() {
		var writer = new CanonicalWriter().rootCompound()
			.beginCompound("inner")
			.end()
			.end();

		assertArrayEquals(hex("0a00000001" + "00000005696e6e6572" + "0a00000000"), writer.toByteArray());
	}

	/**
	 * A compound that starts after an earlier member is moved down over the space that member left behind, so its
	 * start is not the buffer's own start: the writer has to keep the two apart.
	 */
	@Test
	void writesACompoundAfterAnEarlierMember() {
		var writer = new CanonicalWriter().rootCompound()
			.putInt("a", 1)
			.beginCompound("inner")
			.putInt("b", 2)
			.end()
			.end();

		assertArrayEquals(hex("0a00000002" + "00000001610300000001"
			+ "00000005696e6e65720a0000000100000001620300000002"), writer.toByteArray());
	}

	/** A member's length is what the compound's own size is built from, so a string member has to carry its length. */
	@Test
	void writesATwoMemberCompoundWithAString() {
		var writer = new CanonicalWriter().rootCompound()
			.putString("a", "x")
			.putInt("b", 2)
			.end();

		assertArrayEquals(hex("0a00000002" + "0000000161080000000178" + "00000001620300000002"),
			writer.toByteArray());
	}

	/** An array's elements sit one element width apart, not all at the first element's offset. */
	@Test
	void writesEveryElementOfAnIntArrayAtItsOwnOffset() {
		var writer = new CanonicalWriter().rootCompound().beginList("l").addIntArray(new int[]{1, 2, 3}).end().end();

		assertArrayEquals(hex("000000010000000200000003"), lastBytes(writer.toByteArray(), 12));
	}

	@Test
	void writesEveryElementOfALongArrayAtItsOwnOffset() {
		var writer = new CanonicalWriter().rootCompound().beginList("l").addLongArray(new long[]{1L, 2L, 3L}).end().end();

		assertArrayEquals(hex("000000000000000100000000000000020000000000000003"),
			lastBytes(writer.toByteArray(), 24));
	}

	/** A compound that starts after an earlier member reports its own start, not the buffer's. */
	@Test
	void writesAnEmptyCompoundAfterAnEarlierMember() {
		var writer = new CanonicalWriter().rootCompound()
			.putInt("a", 1)
			.beginCompound("inner")
			.end()
			.end();

		assertArrayEquals(hex("0a00000002" + "00000001610300000001"
			+ "00000005696e6e65720a00000000"), writer.toByteArray());
	}

	@Test
	void writesATwoMemberCompoundAfterAnEarlierMember() {
		var writer = new CanonicalWriter().rootCompound()
			.putInt("a", 1)
			.beginCompound("inner")
			.putInt("b", 2)
			.putInt("c", 3)
			.end()
			.end();

		assertArrayEquals(hex("0a00000002" + "00000001610300000001"
			+ "00000005696e6e65720a00000002"
			+ "00000001620300000002" + "00000001630300000003"), writer.toByteArray());
	}

	/** A member's length is what a compound with more than one member is laid out from, arrays included. */
	@Test
	void writesATwoMemberCompoundWithALongArray() {
		var writer = new CanonicalWriter().rootCompound()
			.putLongArray("a", new long[]{1L, 2L, 3L})
			.putInt("b", 4)
			.end();

		assertArrayEquals(hex("0a00000002" + "00000001610c00000003"
			+ "000000000000000100000000000000020000000000000003" + "00000001620300000004"),
			writer.toByteArray());
	}

	@Test
	void writesATwoMemberCompoundWithAByteArray() {
		var writer = new CanonicalWriter().rootCompound()
			.putByteArray("a", new byte[]{1, 2})
			.putInt("b", 4)
			.end();

		assertArrayEquals(hex("0a00000002" + "000000016107000000020102" + "00000001620300000004"),
			writer.toByteArray());
	}

	/** The entry's own bytes are what the list carries, so a capture's finished value arrives whole. */
	@Test
	void writesTheEntrysOwnBytesIntoTheList() {
		var writer = new CanonicalWriter().rootCompound().beginList("l");
		writer.addEntry(new byte[]{9, 8, 7}, 3);
		writer.end().end();

		assertArrayEquals(new byte[]{9, 8, 7}, lastBytes(writer.toByteArray(), 3));
	}

	/** An entry is an element like any other, so outside a list it has nowhere to go. */
	@Test
	void refusesAnEntryOutsideAList() {
		var writer = new CanonicalWriter().rootCompound();

		assertThrows(IllegalStateException.class, () -> writer.addEntry(new byte[]{1}, 1));
	}
}
