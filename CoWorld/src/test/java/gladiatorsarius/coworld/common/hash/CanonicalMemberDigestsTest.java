package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.Map;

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
