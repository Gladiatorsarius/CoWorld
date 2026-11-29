package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ManifestEntryTest {
	@Test
	void exposesConstructorArguments() {
		ManifestEntry entry = new ManifestEntry(2, "config/options.txt", 42, Wire.HASH);

		assertEquals(2, entry.rootKind());
		assertEquals("config/options.txt", entry.path());
		assertEquals(42L, entry.storedLength());
		assertArrayEquals(Wire.HASH, entry.sha256());
	}

	@Test
	void acceptsZeroStoredLength() {
		Check.accepts(() -> new ManifestEntry(1, "a", 0, Wire.HASH));
	}

	@Test
	void rejectsInvalidRootKind() {
		Check.rejects(() -> new ManifestEntry(0, "a", 0, Wire.HASH));
	}

	@Test
	void rejectsNullPath() {
		Check.rejects(() -> new ManifestEntry(1, null, 0, Wire.HASH));
	}

	@Test
	void rejectsEmptyPath() {
		Check.rejects(() -> new ManifestEntry(1, "", 0, Wire.HASH));
	}

	@Test
	void rejectsInvalidPath() {
		Check.rejects(() -> new ManifestEntry(1, "a\\b", 0, Wire.HASH));
	}

	@Test
	void rejectsNegativeStoredLength() {
		Check.rejects(() -> new ManifestEntry(1, "a", -1, Wire.HASH));
	}

	@Test
	void rejectsNullHash() {
		Check.rejects(() -> new ManifestEntry(1, "a", 0, null));
	}

	@Test
	void rejectsShortHash() {
		Check.rejects(() -> new ManifestEntry(1, "a", 0, new byte[31]));
	}

	@Test
	void rejectsLongHash() {
		Check.rejects(() -> new ManifestEntry(1, "a", 0, new byte[33]));
	}

	@Test
	void copiesHashOnConstruction() {
		byte[] input = new byte[32];
		Arrays.fill(input, (byte) 7);
		ManifestEntry entry = new ManifestEntry(1, "a", 0, input);
		input[0] = 9;

		assertEquals((byte) 7, entry.sha256()[0]);
	}

	@Test
	void returnsDefensiveHashCopy() {
		ManifestEntry entry = new ManifestEntry(1, "a", 0, Wire.HASH);
		byte[] returned = entry.sha256();
		returned[0] = 9;

		assertEquals((byte) 0, entry.sha256()[0]);
	}

}
