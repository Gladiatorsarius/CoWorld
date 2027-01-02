package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalChunkHasherTest {
	@Test
	void hashesSha256OfEmptyBytes() {
		assertArrayEquals(hex("e3b0c44298fc1c149afbf4c8996fb924"
			+ "27ae41e4649b934ca495991b7852b855"), CanonicalChunkHasher.hash(new byte[0]));
	}

	@Test
	void hashesCanonicalEmptyCompound() {
		byte[] canonical = hex("0a00000000");

		assertArrayEquals(hex("0e80ce166062695c598ba895934d6432"
			+ "4477022676e6e8c30e03d2d2d17c604a"), CanonicalChunkHasher.hash(canonical));
	}

	@Test
	void formatsDigestAsSixtyFourLowercaseHexCharacters() {
		String hex = CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(new byte[0]));

		assertEquals("e3b0c44298fc1c149afbf4c8996fb924"
			+ "27ae41e4649b934ca495991b7852b855", hex);
	}

	@Test
	void rejectsDigestOfWrongLength() {
		assertThrows(IllegalArgumentException.class, () -> CanonicalChunkHasher.hex(new byte[31]));
	}

	/**
	 * The counter the canonical carries is the level's own, not content of the chunk: it advances between two captures
	 * of one unchanged chunk, so the format-1 digest of that chunk moves with it. That is the measurement behind run
	 * 52950796741, where a declared chunk's digest could never equal the server's, and the comparison digest leaves the
	 * counter out.
	 */
	@Test
	void comparisonHoldsTheLevelCounterOutOfTheDigest() {
		byte[] before = canonical(11L, 7L);
		byte[] after = canonical(12L, 7L);

		assertFalse(Arrays.equals(CanonicalChunkHasher.hash(before), CanonicalChunkHasher.hash(after)),
			"the format-1 digest has to follow the level counter");
		assertArrayEquals(CanonicalChunkHasher.comparison(before), CanonicalChunkHasher.comparison(after));
	}

	/**
	 * The chunk's own loaded time is the same kind of field: the real server adds to it every tick the chunk is
	 * inhabited, so the copy a client kept across a session is behind by exactly the ticks it was away, and every
	 * declared chunk of a rejoin answered {@code REPLACEMENT} because of it (run 52955600036).
	 */
	@Test
	void comparisonHoldsTheChunksLoadedTimeOutOfTheDigest() {
		byte[] before = canonical(11L, 7L);
		byte[] after = canonical(11L, 8L);

		assertFalse(Arrays.equals(CanonicalChunkHasher.hash(before), CanonicalChunkHasher.hash(after)),
			"the format-1 digest has to follow the chunk's loaded time");
		assertArrayEquals(CanonicalChunkHasher.comparison(before), CanonicalChunkHasher.comparison(after));
	}

	/** Both held fields are left out of one digest, not only the last one the walk reaches. */
	@Test
	void comparisonHoldsBothTimeFieldsOutTogether() {
		assertArrayEquals(CanonicalChunkHasher.comparison(canonical(11L, 7L)),
			CanonicalChunkHasher.comparison(canonical(99L, 8L)));
	}

	/** Everything else in the canonical still counts: a chunk whose own state changed is not the same chunk. */
	@Test
	void comparisonStillFollowsTheChunksOwnState() {
		assertFalse(Arrays.equals(CanonicalChunkHasher.comparison(canonical(11L, 7L, "text")),
			CanonicalChunkHasher.comparison(canonical(11L, 7L, "other"))));
	}

	/** The comparison digest of a known canonical is a value of its own: both held spans are fed as zero bytes. */
	@Test
	void comparisonDigestIsTheSameValueEveryTime() {
		assertEquals("010425f25294ca94e413f6f07be66181"
			+ "78c6bf4954187fc4730676f0e89cfdd3", CanonicalChunkHasher.hex(CanonicalChunkHasher.comparison(canonical(11L, 7L))));
	}

	/** The member count is what the walk trusts: a member the count does not cover is not one of the root's. */
	@Test
	void aCountThatStopsBeforeTheCounterNamesNoHeldField() {
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra");
		writer.putLong("inhabited_time", 7L);
		writer.putLong("sub_tick_count", 11L);
		writer.end();
		writer.end();
		byte[] patched = writer.toByteArray();
		// The root's member count is the four bytes after its tag: one member becomes none, so the walk stops first.
		patched[4]--;

		assertArrayEquals(CanonicalChunkHasher.hash(patched), CanonicalChunkHasher.comparison(patched),
			"a walk that stops before the counter has no held field to leave out");
	}

	/** Only extra's own fields are left out: a root member that shares one of their names is the chunk's own content. */
	@Test
	void aRootMemberThatSharesAHeldNameStillCounts() {
		assertFalse(Arrays.equals(CanonicalChunkHasher.comparison(rootWithHeldName(11L, 7L)),
			CanonicalChunkHasher.comparison(rootWithHeldName(11L, 8L))),
			"a held name at the root is not one of extra's fields");
	}

	private static byte[] rootWithHeldName(long subTickCount, long rootInhabitedTime) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra");
		writer.putLong("inhabited_time", 7L);
		writer.putLong("sub_tick_count", subTickCount);
		writer.end();
		writer.putLong("inhabited_time", rootInhabitedTime);
		writer.end();
		return writer.toByteArray();
	}

	/** A value that ends the buffer is a complete value: its length is exactly what the buffer has left. */
	@Test
	void aValueThatEndsTheBufferIsSteppedOverNotRefused() {
		for (byte[] canonical : List.of(
				encode(w -> w.putString("text", "abc")),
				encode(w -> w.putLongArray("longs", new long[] {1L, 2L})),
				encode(w -> w.putByteArray("bytes", new byte[] {1, 2})))) {
			assertArrayEquals(CanonicalChunkHasher.hash(canonical), CanonicalChunkHasher.comparison(canonical),
				"a value that ends the buffer walks cleanly and has no counter to leave out");
		}
	}

	/** An empty value, a list of one-byte tags and an empty array are all shapes the walk steps over to reach extra. */
	@Test
	void anEmptyStringAListOfByteTagsAndAnEmptyArrayAreSteppedOver() {
		assertArrayEquals(CanonicalChunkHasher.comparison(withShapesBefore(1L)),
			CanonicalChunkHasher.comparison(withShapesBefore(2L)),
			"the walk reaches the counter behind an empty string, a list of byte tags and an empty array");
	}

	private static byte[] withShapesBefore(long subTickCount) {
		return encode(w -> {
			w.putString("aab", "");
			w.beginList("aac");
			w.addByte((byte) 1);
			w.addByte((byte) 2);
			w.end();
			w.putByteArray("aad", new byte[0]);
			w.beginList("aae");
			w.end();
			w.beginCompound("extra");
			w.putLong("sub_tick_count", subTickCount);
			w.end();
		});
	}

	/** The canonical bytes of a root the body writes, so a case can place the value it needs last. */
	private static byte[] encode(java.util.function.Consumer<CanonicalWriter> body) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		body.accept(writer);
		return writer.end().toByteArray();
	}

	/** A value inside extra that ends the buffer: its length is exactly what the buffer has left, and extra is last. */
	@Test
	void aValueInsideTheCounterThatEndsTheBufferIsSteppedOver() {
		assertArrayEquals(
			CanonicalChunkHasher.comparison(withShapeInsideExtra(1L, w -> w.putString("text", "abc"))),
			CanonicalChunkHasher.comparison(withShapeInsideExtra(2L, w -> w.putString("text", "abc"))),
			"a string that ends the buffer inside extra is stepped over and the counter is still held out");

		assertArrayEquals(
			CanonicalChunkHasher.comparison(withShapeInsideExtra(1L, w -> {
				w.beginList("zzz");
				w.addByte((byte) 1);
				w.addByte((byte) 2);
				w.end();
			})),
			CanonicalChunkHasher.comparison(withShapeInsideExtra(2L, w -> {
				w.beginList("zzz");
				w.addByte((byte) 1);
				w.addByte((byte) 2);
				w.end();
			})),
			"a list of byte tags whose count is the bytes left is stepped over too");

		assertArrayEquals(
			CanonicalChunkHasher.comparison(withShapeInsideExtra(1L, w -> w.putLongArray("zzz", new long[] {1L, 2L}))),
			CanonicalChunkHasher.comparison(withShapeInsideExtra(2L, w -> w.putLongArray("zzz", new long[] {1L, 2L}))),
			"and so is an array that ends the buffer");
	}


	/** An empty list that ends the buffer is stepped over; a refusal there would cost the counter it was walking to. */
	@Test
	void anEmptyListThatEndsTheBufferIsWalkedAndTheCounterIsStillHeldOut() {
		var one = withShapeInsideExtra(1L, w -> {
			w.beginList("zzz");
			w.end();
		});
		var two = withShapeInsideExtra(2L, w -> {
			w.beginList("zzz");
			w.end();
		});

		assertArrayEquals(CanonicalChunkHasher.comparison(one), CanonicalChunkHasher.comparison(two),
			"an empty list that ends the buffer is stepped over, not refused");
		assertFalse(java.util.Arrays.equals(CanonicalChunkHasher.hash(one), CanonicalChunkHasher.comparison(one)),
			"and the counter is still held out, so the walk did not fall back to hashing the whole root");
	}

	private static byte[] withShapeInsideExtra(long subTickCount, java.util.function.Consumer<CanonicalWriter> shape) {
		return encode(w -> {
			w.beginCompound("extra");
			w.putLong("sub_tick_count", subTickCount);
			shape.accept(w);
			w.end();
		});
	}

	/** A canonical with no such member has nothing to leave out, and is hashed as it stands. */
	@Test
	void comparisonHashesACanonicalWithoutTheCountersAsItStands() {
		byte[] canonical = withoutCounters();

		assertArrayEquals(CanonicalChunkHasher.hash(canonical), CanonicalChunkHasher.comparison(canonical));
	}

	/**
	 * The counter is found by walking the encoding, so the members in front of it are stepped over: a byte, a string,
	 * an int array and a list of compounds here, which is every shape the walk has to skip.
	 */
	@Test
	void comparisonFindsTheCounterBehindTheMembersBeforeIt() {
		assertArrayEquals(CanonicalChunkHasher.comparison(canonical(11L, 7L)),
			CanonicalChunkHasher.comparison(canonical(99L, 7L)));
	}

	/** A value that does not walk cleanly is hashed as it stands rather than refused: it has no counter to leave out. */
	@Test
	void comparisonHashesAValueThatDoesNotWalkAsItStands() {
		byte[] truncated = Arrays.copyOf(canonical(11L, 7L), 8);
		byte[] notACompoundRoot = {(byte) 8, 0, 0, 0, 2, 'h', 'i'};

		assertArrayEquals(CanonicalChunkHasher.hash(truncated), CanonicalChunkHasher.comparison(truncated));
		assertArrayEquals(CanonicalChunkHasher.hash(notACompoundRoot),
			CanonicalChunkHasher.comparison(notACompoundRoot));
	}

	private static byte[] canonical(long subTickCount, long inhabitedTime) {
		return canonical(subTickCount, inhabitedTime, "text");
	}

	/**
	 * The held fields sit among members of every other shape inside {@code extra}, because the walk steps over what it
	 * does not want and a walk that only ever saw longs would prove nothing about a real capture's compound.
	 */
	private static byte[] canonical(long subTickCount, long inhabitedTime, String marker) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.putByte("aaa", (byte) 1);
		writer.putString("aab", marker);
		writer.putIntArray("aac", new int[] {1, 2, 3});
		writer.putShort("aad", (short) 4);
		writer.putByteArray("aae", new byte[] {5, 6});
		writer.putLongArray("aaf", new long[] {7L});
		writer.beginCompound("aag").putInt("x", 1).end();
		writer.beginList("aad");
		writer.addCompound();
		writer.putLong("deep", 5L);
		writer.end();
		writer.end();
		writer.beginCompound("extra");
		writer.beginList("biomes");
		writer.addString("minecraft:plains");
		writer.end();
		writer.putString("chunk_status", "minecraft:full");
		// A long inside extra that the comparison does not hold: only the two named fields are left out.
		writer.putLong("order", 9L);
		writer.putLong("inhabited_time", inhabitedTime);
		writer.beginCompound("light");
		writer.putInt("sections", 0);
		writer.end();
		writer.putLong("sub_tick_count", subTickCount);
		writer.end();
		writer.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		writer.end();
		return writer.toByteArray();
	}

	private static byte[] withoutCounters() {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra");
		writer.putString("chunk_status", "minecraft:full");
		writer.end();
		writer.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		writer.end();
		return writer.toByteArray();
	}

	private static byte[] hex(String value) {
		return HexFormat.of().parseHex(value);
	}
}
