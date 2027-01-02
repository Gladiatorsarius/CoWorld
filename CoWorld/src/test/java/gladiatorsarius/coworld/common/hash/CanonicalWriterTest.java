package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalWriterTest {
	/**
	 * An empty compound that closes over bytes an earlier one left behind still states its own count: closing moves a
	 * compound's bytes down and rewinds the write position, so the bytes it lands on are not necessarily zero.
	 */
	@Test
	void anEmptyCompoundAfterAMovedOneStatesItsOwnCount() {
		assertEncodes("0a00000002" + "0000000161"
			+ "0a000000020000000178030000000100000001790300000002"
			+ "0000000162" + "0a00000000", writer -> {
			writer.beginCompound("a");
			writer.putInt("x", 1);
			writer.putInt("y", 2);
			writer.end();
			writer.beginCompound("b");
			writer.end();
		});
	}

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

	/** Every keyed write asks for a compound parent, so none of them can be written into a list. */
	@Test
	void everyKeyedWriteRefusesAListParent() {
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putByte("k", (byte) 1));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putShort("k", (short) 1));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putInt("k", 1));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putLong("k", 1L));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putFloat("k", 1f));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putDouble("k", 1d));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putString("k", "v"));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putByteArray("k", new byte[0]));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putIntArray("k", new int[0]));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putLongArray("k", new long[0]));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").putUuid("k", new UUID(1L, 2L)));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").beginCompound("k"));
		assertThrows(IllegalStateException.class, () -> writer().beginList("l").beginList("k"));
	}

	/** Every element write asks for a list parent, so none of them can be written into a compound. */
	@Test
	void everyElementWriteRefusesACompoundParent() {
		assertThrows(IllegalStateException.class, () -> writer().addByte((byte) 1));
		assertThrows(IllegalStateException.class, () -> writer().addShort((short) 1));
		assertThrows(IllegalStateException.class, () -> writer().addInt(1));
		assertThrows(IllegalStateException.class, () -> writer().addLong(1L));
		assertThrows(IllegalStateException.class, () -> writer().addFloat(1f));
		assertThrows(IllegalStateException.class, () -> writer().addDouble(1d));
		assertThrows(IllegalStateException.class, () -> writer().addString("v"));
		assertThrows(IllegalStateException.class, () -> writer().addByteArray(new byte[0]));
		assertThrows(IllegalStateException.class, () -> writer().addIntArray(new int[0]));
		assertThrows(IllegalStateException.class, () -> writer().addLongArray(new long[0]));
		assertThrows(IllegalStateException.class, () -> writer().addCompound());
		assertThrows(IllegalStateException.class, () -> writer().addList());
	}

	/** The element writes hand the writer back, and a list of every kind is written to its known bytes. */
	@Test
	void everyElementWriteIsChainableAndWritesItsKnownBytes() {
		CanonicalWriter writer = writer().beginList("all")
			.addByte((byte) 1).addShort((short) 2).addInt(3).addLong(4L).addFloat(1.5f).addDouble(2.5)
			.addString("hi").addByteArray(new byte[]{1, 2}).addIntArray(new int[]{3}).addLongArray(new long[]{4L});
		writer.end().end();

		assertArrayEquals(hex("0a0000000100000003616c6c090000000a01010200020300000003040000000000000004053fc0000006400400000000000008000000026869070000000201020b00000001000000030c000000010000000000000004"),
			writer.toByteArray());
	}

	/** A compound inside a list is written to its known bytes, and both element forms chain. */
	@Test
	void aCompoundInsideAListWritesItsKnownBytes() {
		CanonicalWriter writer = writer().beginList("l").addCompound().putInt("x", 1).end()
			.addCompound().putInt("y", 2).end();
		writer.end().end();

		assertArrayEquals(hex("0a00000001000000016c09000000020a00000001000000017803000000010a0000000100000001790300000002"),
			writer.toByteArray());
	}

	/** A pre-encoded element is appended as it is, which is the capture's fast path. */
	@Test
	void aPreEncodedElementIsAppendedAsItIs() {
		CanonicalWriter writer = writer().beginList("l");
		writer.addEntry(new byte[]{3, 0, 0, 0, 7}, 5);
		writer.addEntry(new byte[]{1, 9}, 2);
		writer.end().end();

		assertArrayEquals(hex("0a00000001000000016c090000000203000000070109"), writer.toByteArray());
	}

	/** An element length outside the array it describes is refused before anything is appended. */
	@Test
	void aPreEncodedElementOfTheWrongLengthIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> writer().beginList("l").addEntry(new byte[]{1, 2}, 0));
		assertThrows(IllegalArgumentException.class,
			() -> writer().beginList("l").addEntry(new byte[]{1, 2}, 3));
	}

	/**
	 * A compound that is a member of another compound, not a list element: its value starts after the key that names
	 * it, so its own header, its member count and its one-member shortcut are all shifted by a non-zero start.
	 */
	@Test
	void aNestedCompoundIsWrittenAtItsOwnStart() {
		CanonicalWriter writer = writer()
			.beginCompound("a").putInt("x", 1).end()
			.beginCompound("b").putInt("y", 2).putInt("z", 3).end();
		writer.end();

		assertArrayEquals(hex("0a0000000200000001610a000000010000000178030000000100000001620a0000000200000001790300000002000000017a0300000003"),
			writer.toByteArray());
	}

	/**
	 * A compound that closes with one member moves that member's bytes up behind its own header, so the shift, the
	 * length it moves and where the closed value starts all come from a non-zero start.
	 */
	@Test
	void aSingleMemberCompoundIsShiftedBehindItsHeader() {
		assertEncodes("0a000000020000000161030000000700000001620a0000000100000001780300000001",
			writer -> {
				writer.putInt("a", 7);
				writer.beginCompound("b");
				writer.putInt("x", 1);
				writer.end();
			});
	}

	/** A nested compound with two members is ordered and moved down over its originals, with a member after it. */
	@Test
	void aTwoMemberCompoundIsMovedDownAndAnotherMemberFollowsIt() {
		assertEncodes("0a0000000200000001610a000000020000000178030000000100000001790300000002"
			+ "000000017a0300000003", writer -> {
			writer.putInt("z", 3);
			writer.beginCompound("a");
			writer.putInt("y", 2);
			writer.putInt("x", 1);
			writer.end();
		});
	}

	/** Eight members is the tally's own length, so the ninth slot is what grows every array of the frame. */
	@Test
	void writesACompoundOfEightMembers() {
		assertEncodes("0a00000008"
			+ "00000001610300000001"
			+ "00000001620300000002"
			+ "00000001630300000003"
			+ "00000001640300000004"
			+ "00000001650300000005"
			+ "00000001660300000006"
			+ "00000001670300000007"
			+ "00000001680300000008", writer -> {
			for (int value = 1; value <= 8; value++) {
				writer.putInt(String.valueOf((char) ('a' + value - 1)), value);
			}
		});
	}

	/** Past the stack's first eight levels a nested compound opens on a grown stack. */
	@Test
	void writesTwelveLevelsOfNesting() {
		CanonicalWriter writer = writer();
		for (int level = 0; level < 12; level++) {
			writer.beginCompound("k");
		}
		for (int level = 0; level < 12; level++) {
			writer.end();
		}
		writer.end();

		byte[] bytes = writer.toByteArray();
		assertEquals(125, bytes.length);
		assertArrayEquals(hex("0a00000001000000016b"),
			Arrays.copyOfRange(bytes, 0, 10));
	}

	/** Members written out of order are placed by their key, not by the order they were written in. */
	@Test
	void placesEveryMemberByItsKey() {
		assertEncodes("0a00000004"
			+ "00000001610300000001"
			+ "00000001620300000002"
			+ "00000001630300000003"
			+ "00000001640300000004", writer -> {
			writer.putInt("d", 4);
			writer.putInt("b", 2);
			writer.putInt("c", 3);
			writer.putInt("a", 1);
		});
	}

	/** Keys that share their first eight bytes order by the bytes past them, where the sort value cannot decide. */
	@Test
	void ordersKeysThatShareTheirFirstEightBytes() {
		assertEncodes("0a00000002"
			+ "000000096162636465666768310300000001"
			+ "000000096162636465666768320300000002", writer -> {
			writer.putInt("abcdefgh2", 2);
			writer.putInt("abcdefgh1", 1);
		});
	}

	/** A short key orders by its whole encoding, against a longer key that shares its first byte. */
	@Test
	void ordersKeysOfDifferentLengths() {
		assertEncodes("0a00000003"
			+ "0000000261620300000001"
			+ "00000001620300000002"
			+ "0000000262610300000003", writer -> {
			writer.putInt("ba", 3);
			writer.putInt("b", 2);
			writer.putInt("ab", 1);
		});
	}

	/** A member's length covers every element of an array, not one of them. */
	@Test
	void writesArraysOfMoreThanOneElement() {
		assertEncodes("0a0000000100000001760c0000000200000000000000010000000000000002",
			writer -> writer.putLongArray("v", new long[] {1, 2}));
		assertEncodes("0a00000001000000016c09000000010b000000020000000100000002", writer -> {
			writer.beginList("l");
			writer.addIntArray(new int[] {1, 2});
			writer.end();
		});
		assertEncodes("0a00000001000000016c09000000010c0000000200000000000000010000000000000002",
			writer -> {
				writer.beginList("l");
				writer.addLongArray(new long[] {1, 2});
				writer.end();
			});
	}

	/** Every write hands the writer back, so a value can be built in one chain. */
	@Test
	void everyWriteHandsTheWriterBack() {
		CanonicalWriter writer = writer();

		assertSame(writer, writer.putUuid("u", new UUID(1L, 2L)));
		assertSame(writer, writer.beginList("l"));
		assertSame(writer, writer.addList());
		assertSame(writer, writer.end());
		assertSame(writer, writer.end());
		assertSame(writer, writer.end());
	}

	/** A root that closed with nothing in it starts at zero, which is still a root that has been written. */
	@Test
	void rejectsASecondRootAfterAnEmptyOne() {
		CanonicalWriter writer = new CanonicalWriter();
		writer.rootCompound();
		writer.end();

		assertThrows(IllegalStateException.class, writer::rootCompound);
	}

	/** A pre-encoded element belongs to a list, and one byte is a whole element. */
	@Test
	void aPreEncodedElementBelongsToAList() {
		assertThrows(IllegalStateException.class, () -> writer().addEntry(new byte[] {1, 2}, 2));

		CanonicalWriter writer = writer().beginList("l");
		writer.addEntry(new byte[] {1}, 1);
		writer.end().end();

		assertArrayEquals(hex("0a00000001000000016c090000000101"), writer.toByteArray());
	}

	/** A value past the buffer's first capacity grows it, and the value is written whole. */
	@Test
	void aValuePastTheBuffersCapacityGrowsIt() {
		CanonicalWriter writer = writer();
		writer.putByteArray("v", new byte[20_000]);
		writer.end();

		byte[] bytes = writer.toByteArray();
		assertEquals(20_015, bytes.length);
		assertArrayEquals(hex("0a0000000100000001760700004e20"), Arrays.copyOfRange(bytes, 0, 15));
	}

	/** A single-member compound is shifted up where it stands, with a member written after it. */
	@Test
	void aSingleMemberCompoundWithAMemberAfterIt() {
		assertEncodes("0a0000000200000001610a0000000100000001780300000001"
			+ "00000001630300000009", writer -> {
			writer.beginCompound("a");
			writer.putInt("x", 1);
			writer.end();
			writer.putInt("c", 9);
		});
	}

	/** The shift of a single-member compound past a large value moves only that member's own bytes. */
	@Test
	void aSingleMemberCompoundAfterALargeValueIsShifted() {
		byte[] big = new byte[9000];
		big[0] = 1;
		CanonicalWriter writer = writer();
		writer.putByteArray("a", big);
		writer.beginCompound("b");
		writer.putInt("x", 1);
		writer.end();
		writer.end();

		assertEquals(9035, writer.toByteArray().length);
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
}
