package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncWorldHave;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncWorldPart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.WorldManifest;
import gladiatorsarius.coworld.common.protocol.SyncPackets.WorldManifestEntry;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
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

	/** A have-list naming every index in full, which is what a client that holds those entries sends. */
	private static SyncWorldHave have(int... indexes) {
		long[] bytes = new long[indexes.length];
		for (int position = 0; position < indexes.length; position++) {
			bytes[position] = 64L + position;
		}
		return new SyncWorldHave(SESSION, REVISION, indexes, bytes);
	}

	@Test
	void aHaveListSurvivesTheWireInAscendingOrder() {
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, have(0, 3, 11));

		SyncWorldHave received = SyncWorldHave.CODEC.decode(buf);

		assertEquals(SESSION, received.sessionId());
		assertArrayEquals(REVISION, received.revisionId());
		assertArrayEquals(new int[] {0, 3, 11}, received.entryIndexes());
		assertArrayEquals(new long[] {64L, 65L, 66L}, received.heldBytes(),
			"each entry keeps its own byte count, not just the fact that it was named");
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void aHaveListCarriesTheBytesOfAnEntryThatArrivedInPart() {
		// The count is what a resumed transfer starts at: an entry cut by one answer's byte budget is named with the
		// bytes that did arrive, so the next answer starts there instead of at the entry's first byte.
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, new SyncWorldHave(SESSION, REVISION, new int[] {2, 9},
			new long[] {0L, 3_000_000_000L}));

		SyncWorldHave received = SyncWorldHave.CODEC.decode(buf);

		assertArrayEquals(new long[] {0L, 3_000_000_000L}, received.heldBytes(),
			"a byte count larger than an int keeps its value");
		assertEquals(0L, received.have().bytesOf(2));
		assertEquals(3_000_000_000L, received.have().bytesOf(9));
		assertEquals(0L, received.have().bytesOf(4), "an entry the answer does not name has no bytes here");
	}

	@Test
	void aHaveListRefusesAnAnswerWithoutByteCounts() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {1}, null));
		assertThrows(IllegalArgumentException.class, () -> new SyncWorldHave(SESSION, REVISION, null, new long[0]));
	}

	@Test
	void aHaveListDecoderRefusesACountItsBytesCannotCover() {
		// One entry is two varints, so a count of three cannot be read out of three bytes: the count is what refuses
		// it, rather than the buffer running out inside an entry.
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeBytes(REVISION);
		buf.writeVarInt(3);
		buf.writeVarInt(0);
		buf.writeVarInt(1);
		buf.writeVarInt(2);

		assertThrows(IllegalArgumentException.class, () -> SyncWorldHave.CODEC.decode(buf));
	}

	@Test
	void aHaveListRefusesByteCountsThatDoNotMatchItsIndexes() {
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {1, 2}, new long[] {4L}));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {1}, new long[] {4L, 5L}));
		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, new int[] {1}, new long[] {-1L}));
	}

	@Test
	void anEmptyHaveListIsTheClientHoldingNothing() {
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, have());

		assertEquals(0, SyncWorldHave.CODEC.decode(buf).entryIndexes().length);
	}

	@Test
	void aHaveListRefusesOutOfOrderAndRepeatedIndexes() {
		assertThrows(IllegalArgumentException.class,
			() -> have(4, 2));
		assertThrows(IllegalArgumentException.class,
			() -> have(2, 2));
	}

	@Test
	void aHaveListRefusesAnIndexOutsideTheManifestRange() {
		assertThrows(IllegalArgumentException.class,
			() -> have(-1));
		assertThrows(IllegalArgumentException.class,
			() -> have(CoWorldPackets.MAX_MANIFEST_ENTRIES));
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

		SyncWorldHave have = new SyncWorldHave(SESSION, REVISION, indexes, new long[indexes.length]);

		assertEquals(limit, have.entryIndexes().length);
	}

	@Test
	void aHaveListOneLongerThanTheEntryLimitIsRefused() {
		int limit = CoWorldPackets.MAX_MANIFEST_ENTRIES;
		int[] indexes = new int[limit + 1];
		for (int i = 0; i <= limit; i++) {
			indexes[i] = i % limit;
		}

		assertThrows(IllegalArgumentException.class,
			() -> new SyncWorldHave(SESSION, REVISION, indexes, new long[indexes.length]));
	}

	@Test
	void aHaveListRefusesATrailingByte() {
		var buf = Wire.buffer();
		SyncWorldHave.CODEC.encode(buf, have(1));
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
		// Enough bytes that the count, not the buffer, is what refuses it: two varints per entry.
		for (int i = 0; i <= limit; i++) {
			buf.writeVarInt(0);
			buf.writeVarLong(0L);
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
			buf.writeVarLong(7L);
		}

		SyncWorldHave decoded = SyncWorldHave.CODEC.decode(buf);

		assertEquals(limit, decoded.entryIndexes().length);
		assertEquals(limit - 1, decoded.entryIndexes()[limit - 1]);
		assertEquals(7L, decoded.heldBytes()[limit - 1]);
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
		var have = have(1);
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

	@Test
	void aWorldRevisionIdIsTheDigestOfItsOwnLayout() throws Exception {
		var entries = List.of(
			new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD, "world/level.dat", 1234L, filled((byte) 3)),
			new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD + 1, "world/data/raids.dat", 99L, filled((byte) 4)));

		byte[] id = SyncPackets.revisionIdOf(SERVER, WORLD, 5L, entries);

		assertArrayEquals(expectedWorldRevisionId(SERVER, WORLD, 5L, entries), id,
			"the revision id is the digest of the documented layout, so a part of the layout that stops being "
				+ "hashed changes it");
	}

	@Test
	void aWorldRevisionIdMovesWithEveryPartOfItsLayout() throws Exception {
		var entry = new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD, "world/level.dat", 1L, filled((byte) 1));
		var other = new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD, "world/level_old.dat", 1L, filled((byte) 1));
		String base = java.util.HexFormat.of().formatHex(SyncPackets.revisionIdOf(SERVER, WORLD, 5L, List.of(entry)));

		assertNotEquals(base,
			java.util.HexFormat.of().formatHex(SyncPackets.revisionIdOf(SERVER, WORLD, 6L, List.of(entry))),
			"the save generation is part of the identity");
		assertNotEquals(base,
			java.util.HexFormat.of().formatHex(SyncPackets.revisionIdOf(SESSION, WORLD, 5L, List.of(entry))),
			"the server identity is part of the identity");
		assertNotEquals(base,
			java.util.HexFormat.of().formatHex(SyncPackets.revisionIdOf(SERVER, SESSION, 5L, List.of(entry))),
			"the world identity is part of the identity");
		assertNotEquals(base,
			java.util.HexFormat.of().formatHex(SyncPackets.revisionIdOf(SERVER, WORLD, 5L, List.of(other))),
			"the entry paths are part of the identity");
	}

	@Test
	void theManifestCountBoundAcceptsBothEdges() {
		SyncPackets.checkEntryCount(0);
		SyncPackets.checkEntryCount(CoWorldPackets.MAX_MANIFEST_ENTRIES);

		assertThrows(IllegalArgumentException.class, () -> SyncPackets.checkEntryCount(-1));
		assertThrows(IllegalArgumentException.class,
			() -> SyncPackets.checkEntryCount(CoWorldPackets.MAX_MANIFEST_ENTRIES + 1));
	}

	@Test
	void aWorldManifestDecoderRefusesAnEntryCountOverTheBound() {
		var buf = Wire.buffer();
		buf.writeUUID(SESSION);
		buf.writeUUID(SERVER);
		buf.writeUUID(WORLD);
		buf.writeLong(1L);
		buf.writeBytes(REVISION);
		buf.writeInt(CoWorldPackets.MAX_MANIFEST_ENTRIES + 1);

		assertThrows(IllegalArgumentException.class, () -> WorldManifest.CODEC.decode(buf),
			"a count the writer never produces must be refused before it sizes a list, and a list that big is "
				+ "constructible, so the bound is what has to refuse");
	}

	@Test
	void aWorldManifestOrdersTwoEntriesOfOneRootByPath() {
		var first = new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD, "world/data/a.dat", 1L, filled((byte) 1));
		var second = new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD, "world/data/b.dat", 1L, filled((byte) 2));

		assertDoesNotThrow(() -> new WorldManifest(SESSION, SERVER, WORLD, 1L, List.of(first, second)));
		assertThrows(IllegalArgumentException.class,
			() -> new WorldManifest(SESSION, SERVER, WORLD, 1L, List.of(second, first)),
			"two entries of one root are ordered by path, so the reverse order is not canonical");
	}

	@Test
	void aWorldManifestAtExactlyTheSizeLimitIsAccepted() {
		var value = new WorldManifest(SESSION, SERVER, WORLD, 1L, entriesTotalling(SyncPackets.SYNC_MANIFEST_LIMIT));

		var buf = Wire.buffer();
		buf.writeInt(0x5a5a5a5a);
		assertDoesNotThrow(() -> WorldManifest.CODEC.encode(buf, value));

		assertEquals(Integer.BYTES + SyncPackets.SYNC_MANIFEST_LIMIT, buf.writerIndex(),
			"the fixture has to land on the limit itself, and the limit counts the manifest's bytes rather than the "
				+ "buffer's position, or it proves nothing about the bound");
	}

	@Test
	void aWorldManifestOneByteOverTheLimitIsRefused() {
		var value = new WorldManifest(SESSION, SERVER, WORLD, 1L,
			entriesTotalling(SyncPackets.SYNC_MANIFEST_LIMIT + 1));

		var buf = Wire.buffer();
		buf.writeInt(0x5a5a5a5a);
		assertThrows(IllegalArgumentException.class, () -> WorldManifest.CODEC.encode(buf, value));
	}

	/**
	 * Entries whose encoded packet is exactly {@code packetBytes} long: 88 bytes of identity, a 4-byte count, then 45
	 * bytes of entry overhead and its path. A manifest path is at most 4092 bytes, so the total is built from as many
	 * longest-legal paths as it takes and one that lands on the remainder.
	 */
	private static List<WorldManifestEntry> entriesTotalling(int packetBytes) {
		int fixed = 16 + 16 + 16 + 8 + SyncPackets.HASH_BYTES + Integer.BYTES;
		int overhead = 1 + Integer.BYTES + Long.BYTES + SyncPackets.HASH_BYTES;
		int budget = packetBytes - fixed;
		var entries = new java.util.ArrayList<WorldManifestEntry>();
		int index = 0;
		while (budget - overhead - 4092 >= overhead + 1) {
			entries.add(entry(index++, 4092));
			budget -= overhead + 4092;
		}
		entries.add(entry(index, budget - overhead));
		return entries;
	}

	private static WorldManifestEntry entry(int index, int pathBytes) {
		String prefix = String.format(java.util.Locale.ROOT, "world/%05d", index);
		String path = prefix + "a".repeat(pathBytes - prefix.length());
		return new WorldManifestEntry(WorldManifest.WORLD_ROOT_WORLD, path, 1L, filled((byte) 1));
	}

	/** The revision id the world manifest's layout documents, hashed here without touching the production code. */
	private static byte[] expectedWorldRevisionId(UUID server, UUID world, long generation,
			List<WorldManifestEntry> manifest) throws Exception {
		var digest = java.security.MessageDigest.getInstance("SHA-256");
		digest.update("coworld-world-manifest-v1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		var bytes = new java.io.ByteArrayOutputStream();
		var out = new java.io.DataOutputStream(bytes);
		writeDigestUuid(out, server);
		writeDigestUuid(out, world);
		out.writeLong(generation);
		out.writeInt(manifest.size());
		for (WorldManifestEntry entry : manifest) {
			out.writeByte(entry.rootKind());
			byte[] path = entry.path().getBytes(java.nio.charset.StandardCharsets.UTF_8);
			out.writeInt(path.length);
			out.write(path);
			out.writeLong(entry.storedLength());
			out.write(entry.sha256());
		}
		digest.update(bytes.toByteArray());
		return digest.digest();
	}

	private static void writeDigestUuid(java.io.DataOutputStream out, UUID value) throws java.io.IOException {
		out.writeBoolean(true);
		out.writeLong(value.getMostSignificantBits());
		out.writeLong(value.getLeastSignificantBits());
	}
}
