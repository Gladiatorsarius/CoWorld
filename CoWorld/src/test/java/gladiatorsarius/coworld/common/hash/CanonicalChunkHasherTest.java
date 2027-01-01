package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalChunkHasherTest {
	private static final byte TAG_COMPOUND_BYTE = 10;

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

	/** Everything else in the canonical still counts: a chunk whose own state changed is not the same chunk. */
	@Test
	void aStringThatEndsExactlyAtTheRootIsWalked() {
		// A value whose stated length is exactly the bytes that are left ends at the last byte, which is inside the
		// root. Reading it as "past the end" would refuse a canonical the writer produces.
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.putString("aaa", "end");
		byte[] canonical = writer.end().toByteArray();

		assertDoesNotThrow(() -> CanonicalChunkHasher.comparison(canonical),
			"a string that ends exactly at the root was refused");
	}

	@Test
	void theComparisonDigestIsTheDigestOfTheSameCaptureWithAZeroCounter() {
		// Holding the counter out is exactly that: the same canonical hashed with its counter written as zero. Both
		// halves of the replacement - the zeroed field and the bytes after it - have to land in the digest.
		assertArrayEquals(CanonicalChunkHasher.hash(canonical(0L, 7L)),
			CanonicalChunkHasher.comparison(canonical(11L, 7L)));
	}

	@Test
	void comparisonStillFollowsTheChunksOwnState() {
		assertFalse(Arrays.equals(CanonicalChunkHasher.comparison(canonical(11L, 7L)),
			CanonicalChunkHasher.comparison(canonical(11L, 8L))));
	}

	/** A canonical with no such member has nothing to leave out, and is hashed as it stands. */
	@Test
	void comparisonHashesACanonicalWithoutTheCounterAsItStands() {
		byte[] canonical = withoutCounter();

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

	/**
	 * The walk compares a member's key against {@code extra} by length first, so a key that runs to the last byte of
	 * the canonical is rejected before any byte of it is compared. Reading the length the other way round would step
	 * off the end of the array instead, and a canonical that merely ends early would then be refused rather than hashed.
	 */
	@Test
	void aKeyThatRunsToTheEndOfTheCanonicalIsNotTheCounterParent() {
		byte[] truncatedKey = {TAG_COMPOUND_BYTE, 0, 0, 0, 1, 0, 0, 0, 2, 'e', 'x', 't'};

		assertArrayEquals(CanonicalChunkHasher.hash(truncatedKey), CanonicalChunkHasher.comparison(truncatedKey),
			"a canonical whose last member key ends at the array end has to be hashed as it stands");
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
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.putByte("aaa", (byte) 1);
		writer.putString("aab", "text");
		writer.putIntArray("aac", new int[] {1, 2, 3});
		writer.beginList("aad");
		writer.addCompound();
		writer.putLong("deep", 5L);
		writer.end();
		writer.end();
		writer.beginCompound("extra");
		writer.putLong("inhabited_time", inhabitedTime);
		writer.putLong("sub_tick_count", subTickCount);
		writer.end();
		writer.putInt("hash_format", 3);
		writer.end();
		return writer.toByteArray();
	}

	/**
	 * A list element that is a compound is stepped over member by member, and its members are not shaped like the
	 * root's: a byte and a string here. Stopping the skip at the element's member count leaves the walk inside that
	 * compound, so the counter behind the list is never reached and the digest would keep the level counter in.
	 */
	@Test
	void aListOfCompoundsIsSteppedOverWholeOnTheWayToTheCounter() {
		assertArrayEquals(CanonicalChunkHasher.hash(deepListCanonical(0L)),
			CanonicalChunkHasher.comparison(deepListCanonical(11L)),
			"the counter behind a list of compounds has to be left out of the comparison digest");
	}

	private static byte[] deepListCanonical(long subTickCount) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginList("aad");
		writer.addCompound();
		writer.putByte("inner", (byte) 2);
		writer.putString("name", "x");
		writer.end();
		writer.end();
		writer.beginCompound("extra");
		writer.putLong("inhabited_time", 7L);
		writer.putLong("sub_tick_count", subTickCount);
		writer.end();
		writer.putInt("hash_format", 3);
		writer.end();
		return writer.toByteArray();
	}

	/**
	 * An empty member carries a stated length of zero, and the walk has to step over it like any other: zero bytes
	 * of payload, then the next member. Reading a zero length as malformed would abandon the walk on the way to the
	 * counter, and the comparison digest would keep the level counter in - the failure run 52950796741 was made of.
	 */
	@Test
	void anEmptyMemberBeforeTheCounterIsSteppedOver() {
		assertArrayEquals(CanonicalChunkHasher.hash(emptyMembersCanonical(0L)),
			CanonicalChunkHasher.comparison(emptyMembersCanonical(11L)),
			"empty members in front of the counter must not stop the walk");
	}

	private static byte[] emptyMembersCanonical(long subTickCount) {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.putString("", "x");
		writer.putString("aab", "");
		writer.beginList("aac");
		writer.end();
		writer.beginCompound("aad");
		writer.end();
		writer.putIntArray("aae", new int[] {});
		writer.beginCompound("extra");
		writer.putLong("inhabited_time", 7L);
		writer.putLong("sub_tick_count", subTickCount);
		writer.end();
		writer.putInt("hash_format", 3);
		writer.end();
		return writer.toByteArray();
	}

	private static byte[] withoutCounter() {
		CanonicalWriter writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("extra");
		writer.putLong("inhabited_time", 7L);
		writer.end();
		writer.putInt("hash_format", 3);
		writer.end();
		return writer.toByteArray();
	}

	private static byte[] hex(String value) {
		return HexFormat.of().parseHex(value);
	}
}
