package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CacheDeclarationTest {
	@Test
	void exposesConstructorArguments() {
		ManifestEntry entry = new ManifestEntry(1, "a", 0, Wire.HASH);
		CacheDeclaration declaration = Wire.cache(List.of(entry));

		assertEquals(Wire.SERVER_UUID, declaration.serverUuid());
		assertEquals(Wire.WORLD_UUID, declaration.worldUuid());
		assertEquals("2.1.0", declaration.coworldVersion());
		assertEquals("26.3", declaration.minecraftVersion());
		assertEquals(1, declaration.cacheFormatVersion());
		assertEquals(1, declaration.hashFormatVersion());
		assertEquals("coworld-v1", declaration.schemaId());
		assertEquals(1, declaration.schemaVersion());
		assertEquals(List.of(entry), declaration.manifest());
	}

	@Test
	void acceptsEmptyManifest() {
		assertDoesNotThrow(() -> Wire.cache(List.of()));
	}

	@Test
	void acceptsTwoDistinctPaths() {
		assertDoesNotThrow(() -> Wire.cache(List.of(
			new ManifestEntry(1, "a", 0, Wire.HASH), new ManifestEntry(1, "b", 0, Wire.HASH))));
	}

	@Test
	void rejectsNullServerUuid() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(null, Wire.WORLD_UUID,
			"2.1.0", "26.3", 1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsNullWorldUuid() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, null,
			"2.1.0", "26.3", 1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsInvalidCoworldVersion() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"", "26.3", 1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsInvalidMinecraftVersion() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"2.1.0", "", 1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void acceptsZeroFormatVersions() {
		assertDoesNotThrow(() -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"2.1.0", "26.3", 0, 0, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsNegativeCacheFormatVersion() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"2.1.0", "26.3", -1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsNegativeHashFormatVersion() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"2.1.0", "26.3", 1, -1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsInvalidSchema() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"2.1.0", "26.3", 1, 1, null, 1, List.of()));
	}

	@Test
	void rejectsNullManifest() {
		assertThrows(IllegalArgumentException.class, () -> new CacheDeclaration(Wire.SERVER_UUID, Wire.WORLD_UUID,
			"2.1.0", "26.3", 1, 1, "coworld-v1", 1, null));
	}

	@Test
	void accepts100000Entries() {
		assertDoesNotThrow(() -> Wire.cache(Wire.entries(100_000)));
	}

	@Test
	void rejects100001Entries() {
		assertThrows(IllegalArgumentException.class, () -> Wire.cache(Wire.entries(100_001)));
	}

	@Test
	void rejectsDuplicatePaths() {
		assertThrows(IllegalArgumentException.class, () -> Wire.cache(List.of(
			new ManifestEntry(1, "a", 0, Wire.HASH), new ManifestEntry(1, "a", 0, Wire.HASH))));
	}

	@Test
	void rejectsCaseCollidingPaths() {
		assertThrows(IllegalArgumentException.class, () -> Wire.cache(List.of(
			new ManifestEntry(1, "A.TXT", 0, Wire.HASH), new ManifestEntry(1, "a.txt", 0, Wire.HASH))));
	}

	@Test
	void rejectsNfkcCollidingPaths() {
		assertThrows(IllegalArgumentException.class, () -> Wire.cache(List.of(
			new ManifestEntry(1, "ﬁ.txt", 0, Wire.HASH), new ManifestEntry(1, "fi.txt", 0, Wire.HASH))));
	}

	@Test
	void rejectsNfkcTrailingDotCollision() {
		assertThrows(IllegalArgumentException.class, () -> Wire.cache(List.of(
			new ManifestEntry(1, "a", 0, Wire.HASH), new ManifestEntry(1, "a﹒", 0, Wire.HASH))));
	}

	@Test
	void copiesManifestList() {
		List<ManifestEntry> input = new ArrayList<>();
		input.add(new ManifestEntry(1, "a", 0, Wire.HASH));
		CacheDeclaration declaration = Wire.cache(input);
		input.clear();

		assertEquals(1, declaration.manifest().size());
	}

}
