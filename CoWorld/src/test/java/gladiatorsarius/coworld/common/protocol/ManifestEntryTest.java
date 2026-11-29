package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
		assertDoesNotThrow(() -> new ManifestEntry(1, "a", 0, Wire.HASH));
	}

	@Test
	void rejectsInvalidRootKind() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(0, "a", 0, Wire.HASH));
	}

	@Test
	void rejectsNullPath() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, null, 0, Wire.HASH));
	}

	@Test
	void rejectsEmptyPath() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, "", 0, Wire.HASH));
	}

	@Test
	void rejectsInvalidPath() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, "a\\b", 0, Wire.HASH));
	}

	@Test
	void rejectsNegativeStoredLength() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, "a", -1, Wire.HASH));
	}

	@Test
	void rejectsNullHash() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, "a", 0, null));
	}

	@Test
	void rejectsShortHash() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, "a", 0, new byte[31]));
	}

	@Test
	void rejectsLongHash() {
		assertThrows(IllegalArgumentException.class, () -> new ManifestEntry(1, "a", 0, new byte[33]));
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
