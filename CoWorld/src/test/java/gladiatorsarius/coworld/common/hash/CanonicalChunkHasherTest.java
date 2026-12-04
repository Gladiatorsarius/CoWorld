package gladiatorsarius.coworld.common.hash;

import org.junit.jupiter.api.Test;

import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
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

	private static byte[] hex(String value) {
		return HexFormat.of().parseHex(value);
	}
}
