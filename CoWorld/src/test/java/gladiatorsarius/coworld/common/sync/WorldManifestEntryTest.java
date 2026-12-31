package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorldManifestEntryTest {
	private static final byte[] HASH = new byte[32];

	private static WorldManifestEntry entry() {
		return new WorldManifestEntry(WorldRoot.WORLD, "region/r.0.0.mca", 4096L, HASH);
	}

	/** A stored path is validated like every other manifest path, so one that could leave the root is refused. */
	@Test
	void refusesAPathThatLeavesTheWorldRoot() {
		assertThrows(IllegalArgumentException.class,
			() -> new WorldManifestEntry(WorldRoot.WORLD, "/etc/passwd", 4096L, HASH));
	}

	@Test
	void anEntryEqualsItself() {
		var entry = entry();

		assertEquals(entry, entry);
	}

	@Test
	void anEntryIsNotEqualToOneOfAnotherKind() {
		assertNotEquals(entry(), "region/r.0.0.mca");
	}

	/** Two entries for the same stored file are equal, and each field is what makes them so. */
	@Test
	void twoEntriesForTheSameFileAreEqual() {
		assertEquals(entry(), entry());
	}

	@Test
	void anEntryDiffersFromOneOfAnotherKindPathLengthOrHash() {
		assertNotEquals(entry(), new WorldManifestEntry(WorldRoot.DATAPACKS, "region/r.0.0.mca", 4096L, HASH));
		assertNotEquals(entry(), new WorldManifestEntry(WorldRoot.WORLD, "region/r.0.1.mca", 4096L, HASH));
		assertNotEquals(entry(), new WorldManifestEntry(WorldRoot.WORLD, "region/r.0.0.mca", 4097L, HASH));
		var otherHash = new byte[32];
		otherHash[31] = 1;
		assertNotEquals(entry(), new WorldManifestEntry(WorldRoot.WORLD, "region/r.0.0.mca", 4096L, otherHash));
	}

	/** The hash an entry carries is the hash it was given, byte for byte. */
	@Test
	void handsBackTheHashItCarries() {
		var hash = new byte[32];
		hash[0] = 7;

		assertArrayEquals(hash, new WorldManifestEntry(WorldRoot.WORLD, "region/r.0.0.mca", 4096L, hash).sha256());
	}

	/** The first and last world root kinds are entries, and a file of no bytes is still a file. */
	@Test
	void acceptsTheFirstAndLastRootKindAndAnEmptyFile() {
		assertEquals(WorldRoot.WORLD, new WorldManifestEntry(WorldRoot.WORLD, "level.dat", 0L, HASH).rootKind());
		assertEquals(WorldRoot.STATISTICS,
			new WorldManifestEntry(WorldRoot.STATISTICS, "stats/one.json", 0L, HASH).rootKind());
	}
}
