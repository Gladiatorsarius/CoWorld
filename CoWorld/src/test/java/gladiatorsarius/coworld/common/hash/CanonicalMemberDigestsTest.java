package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanonicalMemberDigestsTest {
	@Test
	void namesEveryRootMemberAndTheMembersOfExtra() {
		Map<String, String> digests = CanonicalMemberDigests.of(canonical(3));

		assertEquals(java.util.List.of("blocks", "extra", "extra.chunk_status", "extra.inhabited_time", "hash_format"),
			java.util.List.copyOf(digests.keySet()));
	}

	@Test
	void oneChangedMemberMovesOnlyItsOwnDigest() {
		Map<String, String> before = CanonicalMemberDigests.of(canonical(3));
		Map<String, String> after = CanonicalMemberDigests.of(canonical(4));

		assertNotEquals(before.get("blocks"), after.get("blocks"), "the changed member has to be told apart");
		assertEquals(before.get("extra"), after.get("extra"), "a member nothing changed in keeps its digest");
		assertEquals(before.get("hash_format"), after.get("hash_format"));
	}

	@Test
	void reportsFourBytesPerMemberSoTwoLinesStayShort() {
		Map<String, String> digests = CanonicalMemberDigests.of(canonical(3));

		assertTrue(digests.values().stream().allMatch(digest -> digest.length() == 8),
			"every reported digest is four bytes, so a line naming ten members is still readable");
	}

	@Test
	void joinsTheMembersIntoOneLineInEncodingOrder() {
		String line = CanonicalMemberDigests.line(canonical(3));

		assertTrue(line.startsWith("blocks="), "the line follows the encoding, so two sides are compared by name");
		assertTrue(line.contains(",extra.chunk_status="), "extra's own members are named beside the compound");
		assertTrue(line.contains("extra.inhabited_time="), "every member is one name=value pair");
	}

	@Test
	void aValueThatDoesNotWalkReportsWhatItReached() {
		byte[] truncated = java.util.Arrays.copyOf(canonical(3), 6);

		assertTrue(CanonicalMemberDigests.of(truncated).isEmpty(),
			"a value cut before its first member names nothing rather than refusing");
	}

	@Test
	void namesEveryTagTheWalkCanStepOver() {
		// A string ends the value here, so its length is exactly what the buffer has left: the guard accepts it.
		var digests = CanonicalMemberDigests.of(encode(w -> w
			.putByte("byte", (byte) 1)
			.putShort("short", (short) 2)
			.putFloat("float", 1.5f)
			.putDouble("double", 2.5d)
			.putByteArray("bytes", new byte[] {1, 2, 3})
			.putIntArray("ints", new int[] {4, 5})
			.putLongArray("longs", new long[] {6L})
			.putString("blank", "")
			.putString("text", "abc")));

		assertEquals(List.of("blank", "byte", "bytes", "double", "float", "ints", "longs", "short", "text"),
			List.copyOf(digests.keySet()), "every tag the walk steps over is named, in the encoding's sorted order");
		assertEquals(8, digests.get("blank").length(), "a value with no bytes still has a digest of its own");
	}

	@Test
	void stepsOverAnEmptyListAnEmptyCompoundAndAnEmptyArray() {
		var digests = CanonicalMemberDigests.of(encode(w -> w
			.beginList("list").end()
			.beginCompound("compound").end()
			.putByteArray("bytes", new byte[0])));

		assertEquals(List.of("bytes", "compound", "list"), List.copyOf(digests.keySet()),
			"an empty list, compound and array are all values with nothing to step over");
	}

	@Test
	void stepsOverAListOfOneByteTags() {
		// Two byte tags leave exactly two bytes after the count, so the list guard accepts a count equal to what is left.
		var digests = CanonicalMemberDigests.of(encode(w -> {
			w.beginList("list");
			w.addByte((byte) 1);
			w.addByte((byte) 2);
			w.end();
		}));

		assertEquals(List.of("list"), List.copyOf(digests.keySet()));
	}

	@Test
	void stepsOverAnArrayThatEndsTheValue() {
		// The array is the last thing in the value, so its own bytes are exactly what the buffer has left.
		var digests = CanonicalMemberDigests.of(encode(w -> w.putLongArray("longs", new long[] {1L, 2L})));

		assertEquals(List.of("longs"), List.copyOf(digests.keySet()));
	}

	@Test
	void namesAMemberWithNoKeyAndStepsOverACompoundThatHoldsOne() {
		var digests = CanonicalMemberDigests.of(encode(w -> w
			.putInt("", 7)
			.beginCompound("nested").putInt("", 1).end()));

		assertEquals(List.of("", "nested"), List.copyOf(digests.keySet()),
			"an empty key is a key, at the root and one compound in");
	}

	/** The canonical bytes of a root the body writes, so a case can place the value it needs last. */
	private static byte[] encode(Consumer<CanonicalWriter> body) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		body.accept(writer);
		return writer.end().toByteArray();
	}

	/** A root with one list member, one nested compound and the two fields a comparison holds out. */
	private static byte[] canonical(int blockState) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginList("blocks");
		writer.addCompound();
		writer.putInt("state", blockState);
		writer.end();
		writer.end();
		writer.beginCompound("extra");
		writer.putString("chunk_status", "minecraft:full");
		writer.putLong("inhabited_time", 7L);
		writer.end();
		writer.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		writer.end();
		return writer.toByteArray();
	}
}
