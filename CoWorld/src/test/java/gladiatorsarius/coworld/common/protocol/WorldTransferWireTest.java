package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncWorldHave;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncWorldPart;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorldTransferWireTest {
	private static final UUID SESSION = new UUID(0L, 7L);
	private static final UUID SERVER = new UUID(0L, 8L);
	private static final UUID WORLD = new UUID(0L, 9L);
	private static final byte[] REVISION = filled((byte) 9);

	private static byte[] filled(byte value) {
		byte[] bytes = new byte[SyncPackets.HASH_BYTES];
		Arrays.fill(bytes, value);
		return bytes;
	}

	private static byte[] payload(int length) {
		byte[] data = new byte[length];
		Arrays.fill(data, (byte) 0x5a);
		return data;
	}

	@Test
	void aHaveListSurvivesTheWireInAscendingOrder() {
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, new SyncWorldHave(SESSION, REVISION, new int[] {0, 3, 11}));

		SyncWorldHave received = SyncWorldHave.CODEC.decode(buf);

		assertEquals(SESSION, received.sessionId());
		assertArrayEquals(REVISION, received.revisionId());
		assertArrayEquals(new int[] {0, 3, 11}, received.entryIndexes());
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void anEmptyHaveListIsTheClientHoldingNothing() {
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, new SyncWorldHave(SESSION, REVISION, new int[0]));

		assertEquals(0, SyncWorldHave.CODEC.decode(buf).entryIndexes().length);
	}

	@Test
	void aHaveListRefusesOutOfOrderAndRepeatedIndexes() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {4, 2}));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {2, 2}));
	}

	@Test
	void aHaveListRefusesAnIndexOutsideTheManifestRange() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {-1}));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {CoWorldPackets.MAX_MANIFEST_ENTRIES}));
	}

	@Test
	void aHaveListOfExactlyTheEntryLimitIsAccepted() {
		// The count bound is a boundary, not an estimate: a list with exactly the manifest's entry limit is legal, and
		// one longer is not. Without this the bound could be off by one and no test would notice.
		int limit = CoWorldPackets.MAX_MANIFEST_ENTRIES;
		int[] indexes = new int[limit];
		for (int i = 0; i < limit; i++) {
			indexes[i] = i;
		}

		SyncWorldHave have = new SyncWorldHave(SESSION, REVISION, indexes);

		assertEquals(limit, have.entryIndexes().length);
	}

	@Test
	void aHaveListOneLongerThanTheEntryLimitIsRefused() {
		int limit = CoWorldPackets.MAX_MANIFEST_ENTRIES;
		int[] indexes = new int[limit + 1];
		for (int i = 0; i <= limit; i++) {
			indexes[i] = i % limit;
		}

		assertThrows(IllegalArgumentException.class, () -> new SyncWorldHave(SESSION, REVISION, indexes));
	}

	@Test
	void aHaveListRefusesATrailingByte() {
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, new SyncWorldHave(SESSION, REVISION, new int[] {1}));
		buf.writeByte(0);

		assertThrows(IllegalArgumentException.class, () -> SyncWorldHave.CODEC.decode(buf));
	}

	@Test
	void aHaveListRefusesACountLargerThanItsBytes() {
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeVarInt(4);
		buf.writeVarInt(0);

		assertThrows(IllegalArgumentException.class, () -> SyncWorldHave.CODEC.decode(buf));
	}

	@Test
	void aWorldPartSurvivesTheWire() {
		var buf = Wire.buffer();
		SyncWorldPart.CODEC.encode(buf, new SyncWorldPart(SESSION, REVISION, 12, 64L, 4096L, payload(64)));

		SyncWorldPart received = SyncWorldPart.CODEC.decode(buf);

		assertEquals(SESSION, received.sessionId());
		assertArrayEquals(REVISION, received.revisionId());
		assertEquals(12, received.entryIndex());
		assertEquals(64L, received.offset());
		assertEquals(4096L, received.totalLength());
		assertArrayEquals(payload(64), received.data());
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void aWorldPartIsBoundByThePartSize() {
		assertEquals(SyncPackets.MAX_PART_BYTES, new SyncWorldPart(SESSION, REVISION, 0, 0L,
			SyncPackets.MAX_PART_BYTES, payload(SyncPackets.MAX_PART_BYTES)).length());
		assertThrows(IllegalArgumentException.class, () -> new SyncWorldPart(SESSION, REVISION, 0, 0L,
			SyncPackets.MAX_PART_BYTES + 1L, payload(SyncPackets.MAX_PART_BYTES + 1)));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldPart(SESSION, REVISION, 0, 0L, 8L, new byte[0]));
	}

	@Test
	void aWorldPartCannotOverrunItsDeclaredLength() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldPart(SESSION, REVISION, 0, 4L, 8L, payload(8)));
	}

	@Test
	void aWorldPartRefusesAnEntryIndexOutsideTheManifestRange() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldPart(SESSION, REVISION, -1, 0L, 8L, payload(8)));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldPart(SESSION, REVISION, CoWorldPackets.MAX_MANIFEST_ENTRIES, 0L, 8L, payload(8)));
	}

	@Test
	void aWorldPartRefusesATrailingByte() {
		var buf = Wire.buffer();
		SyncWorldPart.CODEC.encode(buf, new SyncWorldPart(SESSION, REVISION, 0, 0L, 8L, payload(8)));
		buf.writeByte(0);

		assertThrows(IllegalArgumentException.class, () -> SyncWorldPart.CODEC.decode(buf));
	}

	@Test
	void aWorldPartRefusesANegativeOffset() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldPart(SESSION, REVISION, 0, -1L, 8L, payload(8)));
	}

	@Test
	void aWorldPartDecoderRefusesADeclaredLengthOfZero() {
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeInt(0);
		buf.writeLong(0L);
		buf.writeLong(8L);
		buf.writeInt(0);

		assertThrows(IllegalArgumentException.class, () -> SyncWorldPart.CODEC.decode(buf));
	}

	@Test
	void aWorldPartDecoderRefusesADeclaredLengthLongerThanItsBytes() {
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeInt(0);
		buf.writeLong(0L);
		buf.writeLong(8L);
		buf.writeInt(8);
		buf.writeBytes(payload(4));

		assertThrows(IllegalArgumentException.class, () -> SyncWorldPart.CODEC.decode(buf));
	}

	@Test
	void aHaveListDecoderRefusesANegativeCount() {
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeVarInt(-1);

		assertThrows(IllegalArgumentException.class, () -> SyncWorldHave.CODEC.decode(buf));
	}

	@Test
	void aHaveListDecoderRefusesACountOneOverTheEntryLimit() {
		int limit = CoWorldPackets.MAX_MANIFEST_ENTRIES;
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeVarInt(limit + 1);
		// Enough bytes that the count, not the buffer, is what refuses it.
		for (int i = 0; i <= limit; i++) {
			buf.writeVarInt(0);
		}

		assertThrows(IllegalArgumentException.class, () -> SyncWorldHave.CODEC.decode(buf));
	}

	@Test
	void aHaveListDecoderAcceptsExactlyTheEntryLimit() {
		// The same boundary on the way in: a count of exactly the limit is legal, so a decoder that refused it would
		// reject a list the payload is allowed to carry.
		int limit = CoWorldPackets.MAX_MANIFEST_ENTRIES;
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeVarInt(limit);
		for (int i = 0; i < limit; i++) {
			buf.writeVarInt(i);
		}

		SyncWorldHave decoded = SyncWorldHave.CODEC.decode(buf);

		assertEquals(limit, decoded.entryIndexes().length);
		assertEquals(limit - 1, decoded.entryIndexes()[limit - 1]);
	}

	@Test
	void aWorldManifestAtTheFirstSaveGenerationIsAccepted() {
		// Zero is a real save state, not a missing one: the boundary must accept it.
		var entry = new SyncPackets.WorldManifestEntry(5, "level.dat", 5L, REVISION);
		byte[] revision = SyncPackets.revisionIdOf(SERVER, WORLD, 0L, List.of(entry));

		var manifest = new SyncPackets.WorldManifest(SESSION, SERVER, WORLD, 0L, revision, List.of(entry));

		assertEquals(0L, manifest.generation());
	}

	@Test
	void aWorldManifestBeyondTheEntryBoundIsRefused() {
		var entries = new java.util.ArrayList<SyncPackets.WorldManifestEntry>();
		for (int index = 0; index <= CoWorldPackets.MAX_MANIFEST_ENTRIES; index++) {
			entries.add(new SyncPackets.WorldManifestEntry(5, String.format("data/file-%06d.dat", index), 1L, REVISION));
		}
		byte[] revision = SyncPackets.revisionIdOf(SERVER, WORLD, 1L, entries);

		assertThrows(IllegalArgumentException.class,
			() -> new SyncPackets.WorldManifest(SESSION, SERVER, WORLD, 1L, revision, entries));
	}

	@Test
	void aWorldManifestWithTwoEntriesForTheSamePathIsRefused() {
		// Two spellings of one file inside a root would be installed twice; the manifest refuses the collision.
		var first = new SyncPackets.WorldManifestEntry(5, "data/raids.dat", 5L, REVISION);
		var second = new SyncPackets.WorldManifestEntry(5, "data/Raids.dat", 5L, REVISION);
		var entries = List.of(first, second);
		byte[] revision = SyncPackets.revisionIdOf(SERVER, WORLD, 1L, entries);

		assertThrows(IllegalArgumentException.class,
			() -> new SyncPackets.WorldManifest(SESSION, SERVER, WORLD, 1L, revision, entries));
	}

	@Test
	void aWorldManifestKeepsItsOwnCopyOfTheEntries() {
		// The caller's list must not be able to change a manifest after it was accepted.
		var entry = new SyncPackets.WorldManifestEntry(5, "level.dat", 5L, REVISION);
		var entries = new java.util.ArrayList<SyncPackets.WorldManifestEntry>();
		entries.add(entry);
		byte[] revision = SyncPackets.revisionIdOf(SERVER, WORLD, 1L, List.copyOf(entries));

		var manifest = new SyncPackets.WorldManifest(SESSION, SERVER, WORLD, 1L, revision, entries);
		entries.clear();

		assertEquals(1, manifest.manifest().size());
	}

	@Test
	void aWorldManifestEntryAtTheLastRootKindIsAccepted() {
		var entry = new SyncPackets.WorldManifestEntry(SyncPackets.WorldManifest.WORLD_ROOT_STATISTICS,
			"player.json", 3L, REVISION);

		assertEquals(SyncPackets.WorldManifest.WORLD_ROOT_STATISTICS, entry.rootKind());
		assertThrows(IllegalArgumentException.class, () -> new SyncPackets.WorldManifestEntry(
			SyncPackets.WorldManifest.WORLD_ROOT_STATISTICS + 1, "player.json", 3L, REVISION));
	}

	@Test
	void aWorldManifestOutOfCanonicalOrderIsRefused() {
		var first = new SyncPackets.WorldManifestEntry(5, "level.dat", 5L, REVISION);
		var second = new SyncPackets.WorldManifestEntry(6, "pack.zip", 4L, REVISION);
		var reversed = List.of(second, first);
		byte[] revision = SyncPackets.revisionIdOf(SERVER, WORLD, 1L, reversed);

		assertThrows(IllegalArgumentException.class,
			() -> new SyncPackets.WorldManifest(SESSION, SERVER, WORLD, 1L, revision, reversed));
	}

	@Test
	void aWorldManifestEntryAtTheFirstRootKindIsAccepted() {
		var entry = new SyncPackets.WorldManifestEntry(SyncPackets.WorldManifest.WORLD_ROOT_WORLD, "level.dat",
			0L, REVISION);

		assertEquals(SyncPackets.WorldManifest.WORLD_ROOT_WORLD, entry.rootKind());
	}

	@Test
	void aZeroLengthWorldManifestEntryIsAccepted() {
		// An empty file in the save is an ordinary entry, not a missing one.
		var entry = new SyncPackets.WorldManifestEntry(5, "empty.dat", 0L, REVISION);

		assertEquals(0L, entry.storedLength());
	}

	@Test
	void aWorldManifestEntryWithAnInvalidPathIsRefused() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncPackets.WorldManifestEntry(5, "../escape.dat", 5L, REVISION));
	}

	@Test
	void eachWorldPayloadNamesItsOwnType() {
		// A payload whose type() is not its registered type can never be decoded on the other side, and a mutant that
		// returns null there would otherwise pass unnoticed.
		var have = new SyncWorldHave(SESSION, REVISION, new int[] {1});
		var part = new SyncWorldPart(SESSION, REVISION, 0, 0L, 8L, payload(8));

		assertSame(SyncWorldHave.TYPE, have.type());
		assertSame(SyncWorldPart.TYPE, part.type());
	}

	@Test
	void aWorldPartAndAnExecutionPartAreNeverTheSamePayload() {
		// The two transfers are keyed by different revisions, so the payload id is what keeps a world file's bytes out
		// of an execution staging directory: a decoder must never accept one in place of the other.
		assertNotEquals(SyncFilePart.ID, SyncWorldPart.ID);
		assertNotEquals(SyncWorldPart.ID, SyncWorldHave.ID);

		var buf = Wire.buffer();
		SyncWorldPart.CODEC.encode(buf, new SyncWorldPart(SESSION, REVISION, 0, 0L, 8L, payload(8)));

		// Same shape, but the wire bytes are read as the world payload only; reading them as the execution payload
		// yields the same fields, which is exactly why the ids must differ.
		assertEquals(8, SyncWorldPart.CODEC.decode(buf).length());
	}
}
