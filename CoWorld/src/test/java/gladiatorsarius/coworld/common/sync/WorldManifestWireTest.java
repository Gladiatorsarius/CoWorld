package gladiatorsarius.coworld.common.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class WorldManifestWireTest {
	private static final UUID SESSION = new UUID(0L, 1L);
	private static final UUID SERVER = new UUID(0L, 2L);
	private static final UUID WORLD = new UUID(0L, 3L);

	private static WorldManifestEntry entry(int rootKind, String path, long length, byte fill) {
		byte[] hash = new byte[SyncPackets.HASH_BYTES];
		java.util.Arrays.fill(hash, fill);
		return new WorldManifestEntry(rootKind, path, length, hash);
	}

	@Test
	void carriesTheCapturedEntriesUnderTheSessionThatStagesThem() {
		var captured = new WorldManifest(List.of(
			entry(WorldRoot.WORLD, "level.dat", 128L, (byte) 1),
			entry(WorldRoot.DATAPACKS, "pack.mcmeta", 64L, (byte) 2),
			entry(WorldRoot.PLAYERS, "playerdata/00000000-0000-0000-0000-000000000001.dat", 512L, (byte) 3)),
			List.of(), 704L);

		var wire = WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, 9L);

		assertEquals(SESSION, wire.sessionId());
		assertEquals(SERVER, wire.serverUuid());
		assertEquals(WORLD, wire.worldUuid());
		assertEquals(9L, wire.generation());
		assertEquals(3, wire.manifest().size());
		assertEquals("level.dat", wire.manifest().getFirst().path());
		assertEquals(704L, wire.manifest().stream().mapToLong(SyncPackets.WorldManifestEntry::storedLength).sum());
	}

	@Test
	void sortsEntriesTheWireTypeRequires() {
		var unsorted = new WorldManifest(List.of(
			entry(WorldRoot.STATISTICS, "stats/a.json", 1L, (byte) 1),
			entry(WorldRoot.WORLD, "level.dat", 1L, (byte) 2),
			entry(WorldRoot.PLAYERS, "playerdata/a.dat", 1L, (byte) 3)), List.of(), 3L);

		var wire = WorldManifestWire.forSession(unsorted, SESSION, SERVER, WORLD, 1L);

		assertEquals(List.of(WorldRoot.WORLD, WorldRoot.PLAYERS, WorldRoot.STATISTICS),
			wire.manifest().stream().map(SyncPackets.WorldManifestEntry::rootKind).toList());
	}


	@Test
	void entriesOfOneRootKindAreSortedByTheirUnsignedPathBytes() {
		var unsorted = new WorldManifest(List.of(
			entry(WorldRoot.WORLD, "region/r.0.0.mca", 1L, (byte) 1),
			entry(WorldRoot.WORLD, "level.dat", 1L, (byte) 2)), List.of(), 2L);

		var wire = WorldManifestWire.forSession(unsorted, SESSION, SERVER, WORLD, 1L);

		assertEquals(List.of("level.dat", "region/r.0.0.mca"),
			wire.manifest().stream().map(SyncPackets.WorldManifestEntry::path).toList(),
			"two entries of one root kind are ordered by their path bytes");
	}

	@Test
	void aDifferentSaveGenerationIsADifferentRevision() {
		var captured = new WorldManifest(List.of(entry(WorldRoot.WORLD, "level.dat", 1L, (byte) 1)), List.of(), 1L);

		var first = WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, 1L);
		var second = WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, 2L);

		assertNotEquals(java.util.Arrays.toString(first.revisionId()), java.util.Arrays.toString(second.revisionId()));
	}

	@Test
	void refusesAnEmptyCapture() {
		var empty = new WorldManifest(List.of(), List.of(WorldRoot.DATAPACKS), 0L);

		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
			() -> WorldManifestWire.forSession(empty, SESSION, SERVER, WORLD, 1L));
	}
	@Test
	void aWireManifestComesBackAsTheCaptureTheTransferPlansFrom() {
		var captured = new WorldManifest(List.of(
			entry(WorldRoot.WORLD, "level.dat", 5L, (byte) 1),
			entry(WorldRoot.DATAPACKS, "pack.zip", 4L, (byte) 2)), List.of(), 9L);

		WorldManifest back = WorldManifestWire.fromWire(
			WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, 7L));

		assertEquals(2, back.entryCount());
		assertEquals(9L, back.totalStoredBytes());
		assertEquals(List.of(WorldRoot.WORLD, WorldRoot.DATAPACKS),
			back.entries().stream().map(WorldManifestEntry::rootKind).toList());
		assertEquals(captured.entries(), back.entries(), "every entry keeps its path, length and hash");
	}

	@Test
	void aWireManifestWithOneEntryComesBackWithOne() {
		var captured = new WorldManifest(List.of(entry(WorldRoot.STATISTICS, "player.json", 12L, (byte) 3)),
			List.of(), 12L);

		assertEquals(1, WorldManifestWire.fromWire(
			WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, 1L)).entryCount());
	}

	@Test
	void theEntriesThatComeBackAreTheOnesTheRevisionWasMadeOf() {
		var captured = new WorldManifest(List.of(
			entry(WorldRoot.WORLD, "level.dat", 5L, (byte) 1),
			entry(WorldRoot.DATAPACKS, "pack.zip", 4L, (byte) 2)), List.of(), 9L);
		var wire = WorldManifestWire.forSession(captured, SESSION, SERVER, WORLD, 4L);

		// The revision is a hash of the identity, the generation and the entries, so a manifest rebuilt from what came
		// back names the same revision only when nothing was lost on the way. That is what the transfer relies on.
		var rebuilt = WorldManifestWire.forSession(WorldManifestWire.fromWire(wire), SESSION, SERVER, WORLD,
			wire.generation());

		assertArrayEquals(wire.revisionId(), rebuilt.revisionId());
	}
}
