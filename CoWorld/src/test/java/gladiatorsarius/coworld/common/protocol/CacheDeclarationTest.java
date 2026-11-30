package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.CacheDeclaration;
import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
		Check.accepts(() -> Wire.cache(List.of()));
	}

	@Test
	void acceptsTwoDistinctPaths() {
		Check.accepts(() -> Wire.cache(List.of(
			new ManifestEntry(1, "a", 0, Wire.HASH), new ManifestEntry(1, "b", 0, Wire.HASH))));
	}

	@Test
	void rejectsNullServerUuid() {
		Check.rejects(() -> new CacheDeclaration(null, Wire.WORLD_UUID, "2.1.0", "26.3",
			1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsNullWorldUuid() {
		Check.rejects(() -> new CacheDeclaration(Wire.SERVER_UUID, null, "2.1.0", "26.3",
			1, 1, "coworld-v1", 1, List.of()));
	}

	@Test
	void rejectsInvalidCoworldVersion() {
		Check.rejects(() -> Wire.cache("", "26.3", 1, 1, "coworld-v1"));
	}

	@Test
	void rejectsInvalidMinecraftVersion() {
		Check.rejects(() -> Wire.cache("2.1.0", "", 1, 1, "coworld-v1"));
	}

	@Test
	void acceptsZeroFormatVersions() {
		Check.accepts(() -> Wire.cache("2.1.0", "26.3", 0, 0, "coworld-v1"));
	}

	@Test
	void rejectsNegativeCacheFormatVersion() {
		Check.rejects(() -> Wire.cache("2.1.0", "26.3", -1, 1, "coworld-v1"));
	}

	@Test
	void rejectsNegativeHashFormatVersion() {
		Check.rejects(() -> Wire.cache("2.1.0", "26.3", 1, -1, "coworld-v1"));
	}

	@Test
	void rejectsInvalidSchema() {
		Check.rejects(() -> Wire.cache("2.1.0", "26.3", 1, 1, null));
	}

	@Test
	void rejectsNullManifest() {
		Check.rejects(() -> Wire.cache((List<ManifestEntry>) null));
	}

	@Test
	void accepts100000Entries() {
		Check.accepts(() -> Wire.cache(Wire.entries(100_000)));
	}

	@Test
	void rejects100001Entries() {
		Check.rejects(() -> Wire.cache(Wire.entries(100_001)));
	}

	@Test
	void rejectsDuplicatePaths() {
		Check.rejects(() -> Wire.cache(List.of(
			new ManifestEntry(1, "a", 0, Wire.HASH), new ManifestEntry(1, "a", 0, Wire.HASH))));
	}

	@Test
	void rejectsCaseCollidingPaths() {
		Check.rejects(() -> Wire.cache(List.of(
			new ManifestEntry(1, "A.TXT", 0, Wire.HASH), new ManifestEntry(1, "a.txt", 0, Wire.HASH))));
	}

	@Test
	void rejectsNfkcCollidingPaths() {
		Check.rejects(() -> Wire.cache(List.of(
			new ManifestEntry(1, "ﬁ.txt", 0, Wire.HASH), new ManifestEntry(1, "fi.txt", 0, Wire.HASH))));
	}

	@Test
	void rejectsNfkcTrailingDotCollision() {
		Check.rejects(() -> Wire.cache(List.of(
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
