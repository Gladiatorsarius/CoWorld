package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPartStreamTest {
	private static WorldManifestEntry entry(int rootKind, String path, long length) throws Exception {
		byte[] hash = MessageDigest.getInstance("SHA-256").digest(path.getBytes(StandardCharsets.UTF_8));
		return new WorldManifestEntry(rootKind, path, length, hash);
	}

	private static WorldManifest manifest(WorldManifestEntry... entries) {
		long total = 0;
		for (WorldManifestEntry entry : entries) {
			total += entry.storedLength();
		}
		return new WorldManifest(List.of(entries), List.of(), total);
	}

	/** A have-list naming these entries in full, which is what a client that holds them answers with. */
	private static WorldHave held(WorldManifest manifest, int... indexes) {
		long[] counts = new long[indexes.length];
		for (int position = 0; position < indexes.length; position++) {
			counts[position] = manifest.entries().get(indexes[position]).storedLength();
		}
		return new WorldHave(indexes, counts);
	}

	private static byte[] bytes(int length) {
		byte[] data = new byte[length];
		for (int i = 0; i < length; i++) {
			data[i] = (byte) ('a' + (i % 26));
		}
		return data;
	}

	@Test
	void aPartSizeAtTheWireBoundIsAcceptedAndZeroIsNot() throws Exception {
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "a.dat", 10L));
		var nothing = new WorldHave(new int[0], new long[0]);

		assertEquals("invalid part size",
			assertThrows(IllegalArgumentException.class, () -> WorldPartStream.plan(manifest, nothing, 0)).getMessage());
		assertThrows(IllegalArgumentException.class,
			() -> WorldPartStream.plan(manifest, nothing, gladiatorsarius.coworld.common.protocol.SyncPackets.MAX_PART_BYTES + 1));
		assertEquals(1, WorldPartStream.plan(manifest, nothing,
			gladiatorsarius.coworld.common.protocol.SyncPackets.MAX_PART_BYTES).size(),
			"the largest allowed part is allowed");
	}

	@Test
	void readingFromThePartsOwnOffsetReturnsItsBytes() throws Exception {
		byte[] data = "0123456789".getBytes(StandardCharsets.UTF_8);
		var part = new WorldPartStream.Part(0, 4L, 3);
		var source = new ByteArrayInputStream(data);
		assertEquals(4L, source.skip(4L));

		assertArrayEquals("456".getBytes(StandardCharsets.UTF_8), WorldPartStream.readFrom(source, 4L, part));
	}

	@Test
	void everyByteOfAnEntryIsPlannedExactlyOnce() throws Exception {
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", 100L));

		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, WorldHave.none(), 32);

		assertEquals(4, parts.size());
		assertEquals(List.of(
			new WorldPartStream.Part(0, 0L, 32),
			new WorldPartStream.Part(0, 32L, 32),
			new WorldPartStream.Part(0, 64L, 32),
			new WorldPartStream.Part(0, 96L, 4)), parts);
		assertEquals(100L, WorldPartStream.bytes(parts));
	}

	@Test
	void anEntryTheClientHoldsIsNotPlanned() throws Exception {
		WorldManifest manifest = manifest(
			entry(WorldRoot.WORLD, "level.dat", 10L),
			entry(WorldRoot.DATAPACKS, "pack.zip", 10L),
			entry(WorldRoot.STATISTICS, "player.json", 10L));

		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, held(manifest, 0, 2), 32);

		assertEquals(1, parts.size());
		assertEquals(new WorldPartStream.Part(1, 0L, 10), parts.get(0));
	}

	@Test
	void aWholeManifestHeldPlansNothing() throws Exception {
		WorldManifest manifest = manifest(
			entry(WorldRoot.WORLD, "level.dat", 10L),
			entry(WorldRoot.PLAYERS, "player.dat", 10L));

		assertTrue(WorldPartStream.plan(manifest, held(manifest, 0, 1), 32).isEmpty());
	}

	@Test
	void anEmptyEntryIsPlannedAsNoParts() throws Exception {
		// A zero-length file needs no bytes: the client creates it from the manifest, since a part never carries none.
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "empty.dat", 0L));

		assertTrue(WorldPartStream.plan(manifest, WorldHave.none(), 32).isEmpty());
	}

	@Test
	void partsFollowManifestOrderThenOffset() throws Exception {
		WorldManifest manifest = manifest(
			entry(WorldRoot.WORLD, "level.dat", 40L),
			entry(WorldRoot.DATAPACKS, "pack.zip", 5L));

		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, WorldHave.none(), 20);

		assertEquals(List.of(
			new WorldPartStream.Part(0, 0L, 20),
			new WorldPartStream.Part(0, 20L, 20),
			new WorldPartStream.Part(1, 0L, 5)), parts);
	}

	@Test
	void readingThePartsOfAnEntryRebuildsItsBytes() throws Exception {
		byte[] original = bytes(70);
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", 70L));

		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, WorldHave.none(), 32);
		byte[] rebuilt = new byte[70];
		for (WorldPartStream.Part part : parts) {
			byte[] data = WorldPartStream.read(new ByteArrayInputStream(original), part);
			System.arraycopy(data, 0, rebuilt, (int) part.offset(), data.length);
		}

		assertArrayEquals(original, rebuilt);
	}

	@Test
	void aPartReadFromItsOffsetCarriesThatSlice() throws Exception {
		byte[] original = bytes(64);
		WorldPartStream.Part part = new WorldPartStream.Part(0, 32L, 16);

		assertArrayEquals(java.util.Arrays.copyOfRange(original, 32, 48),
			WorldPartStream.read(new ByteArrayInputStream(original), part));
	}

	@Test
	void aStreamThatEndsInsideAPartIsRefused() {
		byte[] shortSource = bytes(40);
		WorldPartStream.Part part = new WorldPartStream.Part(0, 32L, 16);

		IOException failure = assertThrows(IOException.class,
			() -> WorldPartStream.read(new ByteArrayInputStream(shortSource), part));
		assertTrue(failure.getMessage().contains("inside a part"), failure.getMessage());
	}

	@Test
	void aStreamThatEndsBeforeTheOffsetIsRefused() {
		WorldPartStream.Part part = new WorldPartStream.Part(0, 100L, 8);

		IOException failure = assertThrows(IOException.class,
			() -> WorldPartStream.read(new ByteArrayInputStream(bytes(40)), part));
		assertTrue(failure.getMessage().contains("before part offset"), failure.getMessage());
	}

	@Test
	void aPlanRefusesAHeldListItCouldNotHaveReceived() throws Exception {
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", 10L));

		assertThrows(IllegalArgumentException.class,
			() -> WorldPartStream.plan(manifest, new WorldHave(new int[] {1}, new long[] {0L}), 32));
		assertThrows(IllegalArgumentException.class, () -> WorldPartStream.plan(manifest, new WorldHave(new int[] {-1}, new long[] {0L}), 32));
	}

	@Test
	void aPlanRefusesAPartSizeTheWireCannotCarry() throws Exception {
		WorldManifest manifest = manifest(entry(WorldRoot.WORLD, "level.dat", 10L));

		assertThrows(IllegalArgumentException.class, () -> WorldPartStream.plan(manifest, WorldHave.none(), 0));
		assertThrows(IllegalArgumentException.class,
			() -> WorldPartStream.plan(manifest, WorldHave.none(),
				gladiatorsarius.coworld.common.protocol.SyncPackets.MAX_PART_BYTES + 1));
	}

	@Test
	void aPlannedManifestOfManyEntriesStaysInOrder() throws Exception {
		List<WorldManifestEntry> entries = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			entries.add(entry(WorldRoot.WORLD, "data/file-" + i + ".dat", 4L));
		}
		WorldManifest manifest = new WorldManifest(List.copyOf(entries), List.of(), 24L);

		List<WorldPartStream.Part> parts = WorldPartStream.plan(manifest, held(manifest, 1, 4), 4);

		assertEquals(List.of(
			new WorldPartStream.Part(0, 0L, 4),
			new WorldPartStream.Part(2, 0L, 4),
			new WorldPartStream.Part(3, 0L, 4),
			new WorldPartStream.Part(5, 0L, 4)), parts);
	}
}
