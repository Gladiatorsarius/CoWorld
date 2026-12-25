package gladiatorsarius.coworld.common.protocol;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncManifestTest {
	static final UUID SESSION = new UUID(0L, 9L);
	static final UUID SERVER = new UUID(0L, 1L);
	static final UUID WORLD = new UUID(0L, 2L);

	static byte[] hash(int fill) {
		byte[] hash = new byte[32];
		Arrays.fill(hash, (byte) fill);
		return hash;
	}

	static List<ManifestEntry> entries() {
		return List.of(
			new ManifestEntry(1, "a.jar", 3, hash(0x11)),
			new ManifestEntry(1, "b.jar", 0, hash(0x22)),
			new ManifestEntry(2, "config/x.txt", 5, hash(0x33)));
	}

	static SyncManifest manifest() {
		return new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());
	}

	@Test
	void roundTripsThroughCodec() {
		SyncManifest original = manifest();
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncManifest.CODEC.encode(buffer, original);

		SyncManifest decoded = SyncManifest.CODEC.decode(buffer);

		assertEquals(SESSION, decoded.sessionId());
		assertEquals(SERVER, decoded.serverUuid());
		assertEquals(WORLD, decoded.worldUuid());
		assertEquals("0.1.0", decoded.coworldVersion());
		assertEquals("26.3", decoded.minecraftVersion());
		assertEquals(1, decoded.cacheFormatVersion());
		assertEquals(1, decoded.hashFormatVersion());
		assertEquals("coworld-v1", decoded.schemaId());
		assertEquals(1, decoded.schemaVersion());
		assertEquals("server.jar", decoded.runtimeArtifact().name());
		assertEquals(7L, decoded.runtimeArtifact().storedLength());
		assertEquals(3, decoded.manifest().size());
		assertArrayEquals(original.revisionId(), decoded.revisionId());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void acceptsNullSchema() {
		SyncManifest value = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, null, 0,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncManifest.CODEC.encode(buffer, value);
		SyncManifest decoded = SyncManifest.CODEC.decode(buffer);

		assertEquals(null, decoded.schemaId());
		assertEquals(0, decoded.schemaVersion());
	}

	@Test
	void revisionIdIsStableForEqualContent() {
		assertArrayEquals(manifest().revisionId(), manifest().revisionId());
	}

	@Test
	void revisionIdChangesWithEntryBytes() {
		SyncManifest changed = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)),
			List.of(new ManifestEntry(1, "a.jar", 3, hash(0x99)),
				new ManifestEntry(1, "b.jar", 0, hash(0x22)),
				new ManifestEntry(2, "config/x.txt", 5, hash(0x33))));
		assertNotEquals(hex(manifest().revisionId()), hex(changed.revisionId()));
	}

	@Test
	void revisionIdChangesWithIdentityVersionArtifactAndSchema() {
		String base = hex(manifest().revisionId());
		SyncManifest otherServer = new SyncManifest(SESSION, new UUID(0L, 3L), WORLD, "0.1.0", "26.3",
			1, 1, "coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());
		SyncManifest otherVersion = new SyncManifest(SESSION, SERVER, WORLD, "0.1.1", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());
		SyncManifest otherFormat = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 2, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());
		SyncManifest otherSchema = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 2, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());
		SyncManifest otherArtifact = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 8, hash(0x44)), entries());

		assertNotEquals(base, hex(otherServer.revisionId()));
		assertNotEquals(base, hex(otherVersion.revisionId()));
		assertNotEquals(base, hex(otherFormat.revisionId()));
		assertNotEquals(base, hex(otherSchema.revisionId()));
		assertNotEquals(base, hex(otherArtifact.revisionId()));
	}

	@Test
	void revisionIdMatchesThePinnedCanonicalEncoding() {
		assertEquals("96eed5cbbab398632b2446685f05a4f58ab1a58903690afb7d5810d267cb3d66",
			hex(manifest().revisionId()));
		assertEquals("b72aba7498d3acb04e6ffee89a90c9f5bd7a2ef11be1006dd2f6da115535badb",
			hex(SyncPackets.revisionIdOf(SERVER, WORLD, "0.1.0", "26.3", 1, 1, null, 0,
				new RuntimeArtifact("server.jar", 7, hash(0x44)), entries())));
		assertEquals("3f3c164b7872fff1885f17f3b2755e2d07b99a57b768672113d5eec84f2f63c2",
			hex(SyncPackets.revisionIdOf(null, null, "0.1.0", "26.3", 1, 1, null, 0, null, null)));
	}

	@Test
	void exposesItsPayloadType() {
		assertEquals(SyncPackets.SyncManifest.TYPE, manifest().type());
	}

	@Test
	void rejectsMoreThanTheMaximumEntryCount() {
		List<ManifestEntry> entries = new ArrayList<>();
		for (int i = 0; i <= CoWorldPackets.MAX_MANIFEST_ENTRIES; i++) {
			entries.add(new ManifestEntry(1, String.format("e%07d", i), 0, hash(1)));
		}

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void encodesManifestExactlyAtTheLimit() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeByte(7);

		SyncManifest.CODEC.encode(buffer, atLimit(0));

		assertEquals(7, buffer.readUnsignedByte());
		assertEquals(SyncPackets.SYNC_MANIFEST_LIMIT, buffer.readableBytes());
		assertArrayEquals(atLimit(0).revisionId(), SyncManifest.CODEC.decode(buffer).revisionId());
	}

	@Test
	void countsUtf8BytesAndTheWholeEntryHeader() {
		assertEquals(51, SyncPackets.manifestEntryBytes("ä.txt"));
	}

	@Test
	void rejectsManifestOneByteOverTheLimit() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncManifest over = atLimit(1);

		Check.rejects(() -> SyncManifest.CODEC.encode(buffer, over));
	}

	private static SyncManifest AT_LIMIT;

	private static SyncManifest atLimit(int extra) {
		if (extra == 0 && AT_LIMIT != null) {
			return AT_LIMIT;
		}
		List<ManifestEntry> entries = new ArrayList<>();
		for (int i = 0; i < 2073; i++) {
			entries.add(new ManifestEntry(1, String.format("%06d", i) + "a".repeat(3994), 0, hash(1)));
		}
		entries.add(new ManifestEntry(1, "zz" + "a".repeat(3094 + extra), 0, hash(1)));
		SyncManifest value = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries);
		if (extra == 0) {
			AT_LIMIT = value;
		}
		return value;
	}

	@Test
	void rejectsRevisionIdThatDoesNotMatchContent() {
		byte[] wrong = new byte[32];
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, wrong, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
	}

	@Test
	void rejectsMissingIdentity() {
		Check.rejects(() -> new SyncManifest(null, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
		Check.rejects(() -> new SyncManifest(SESSION, null, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, null, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
	}

	@Test
	void rejectsInvalidVersions() {
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", -1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
	}

	@Test
	void rejectsNonCanonicalEntries() {
		List<ManifestEntry> unordered = List.of(
			new ManifestEntry(2, "config/x.txt", 5, hash(0x33)),
			new ManifestEntry(1, "a.jar", 3, hash(0x11)));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), unordered));
		List<ManifestEntry> duplicated = List.of(
			new ManifestEntry(1, "a.jar", 3, hash(0x11)),
			new ManifestEntry(1, "a.jar", 3, hash(0x11)));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), duplicated));
	}

	@Test
	void rejectsInvalidMinecraftVersionAndSchema() {
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, null, 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
	}

	@Test
	void rejectsNegativeHashFormatVersion() {
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, -1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), entries()));
	}

	@Test
	void acceptsTheMaximumEntryCount() {
		Check.accepts(() -> SyncPackets.checkEntryCount(CoWorldPackets.MAX_MANIFEST_ENTRIES));
	}

	@Test
	void rejectsEntryCountsOutsideTheBound() {
		Check.rejects(() -> SyncPackets.checkEntryCount(CoWorldPackets.MAX_MANIFEST_ENTRIES + 1));
		Check.rejects(() -> SyncPackets.checkEntryCount(-1));
	}

	@Test
	void acceptsZeroFormatVersions() {
		SyncManifest value = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 0, 0,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries());

		assertEquals(0, value.cacheFormatVersion());
		assertEquals(0, value.hashFormatVersion());
	}

	@Test
	void decodesAnEmptyManifest() {
		RuntimeArtifact artifact = new RuntimeArtifact("server.jar", 7, hash(0x44));
		byte[] revision = SyncPackets.revisionIdOf(SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, artifact, List.of());
		FriendlyByteBuf buffer = manifestHeader(revision);
		buffer.writeInt(0);

		SyncManifest decoded = SyncManifest.CODEC.decode(buffer);

		assertEquals(0, decoded.manifest().size());
	}

	@Test
	void rejectsAFileThatIsAlsoADirectory() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "a", 1, hash(0x11)),
			new ManifestEntry(1, "a/b.jar", 1, hash(0x22)));

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void rejectsADirectoryThatIsAlsoAFile() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "a/b.jar", 1, hash(0x11)),
			new ManifestEntry(1, "a", 1, hash(0x22)));

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void rejectsTwoDirectorySpellingsForOneAlias() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "A/x.jar", 1, hash(0x11)),
			new ManifestEntry(1, "a/y.jar", 1, hash(0x22)));

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void acceptsSiblingFilesInTheSameDirectory() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "a/b.jar", 1, hash(0x11)),
			new ManifestEntry(1, "a/c.jar", 1, hash(0x22)));

		Check.accepts(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void rejectsDescendingPathsWithinOneRootKind() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "b.jar", 1, hash(0x11)),
			new ManifestEntry(1, "a.jar", 1, hash(0x22)));

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void rejectsDescendingRootKindsWhenPathsAscend() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(2, "a.jar", 1, hash(0x11)),
			new ManifestEntry(1, "b.jar", 1, hash(0x22)));

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void acceptsAscendingRootKindsWithDescendingPaths() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "z.jar", 1, hash(0x11)),
			new ManifestEntry(2, "a.txt", 1, hash(0x22)));

		Check.accepts(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void rejectsPlatformAliasCollision() {
		List<ManifestEntry> entries = List.of(
			new ManifestEntry(1, "A.jar", 3, hash(0x11)),
			new ManifestEntry(1, "a.jar", 3, hash(0x22)));

		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), entries));
	}

	@Test
	void rejectsMissingArtifactOrManifest() {
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			null, entries()));
		Check.rejects(() -> new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			new RuntimeArtifact("server.jar", 7, hash(0x44)), null));
	}

	@Test
	void decodeRejectsTrailingBytes() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncManifest.CODEC.encode(buffer, manifest());
		buffer.writeByte(0);

		Check.rejects(() -> SyncManifest.CODEC.decode(buffer));
	}

	@Test
	void decodeRejectsNonCanonicalOrder() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeUUID(SESSION);
		buffer.writeUUID(SERVER);
		buffer.writeUUID(WORLD);
		buffer.writeBytes(new byte[32]);
		Wire.utf(buffer, "0.1.0");
		Wire.utf(buffer, "26.3");
		buffer.writeInt(1);
		buffer.writeInt(1);
		Wire.nullableUtf(buffer, "coworld-v1");
		buffer.writeInt(1);
		Wire.utf(buffer, "server.jar");
		buffer.writeLong(7);
		buffer.writeBytes(hash(0x44));
		buffer.writeInt(2);
		writeEntry(buffer, 2, "config/x.txt", 5, hash(0x33));
		writeEntry(buffer, 1, "a.jar", 3, hash(0x11));

		Check.rejects(() -> SyncManifest.CODEC.decode(buffer));
	}

	@Test
	void decodeRejectsOversizePayload() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeBytes(new byte[SyncPackets.SYNC_MANIFEST_LIMIT + 1]);

		Check.rejects(() -> SyncManifest.CODEC.decode(buffer));
	}

	@Test
	void decodeRejectsMalformedManifestCount() {
		FriendlyByteBuf buffer = manifestHeader();
		buffer.writeInt(CoWorldPackets.MAX_MANIFEST_ENTRIES + 1);

		Check.rejects(() -> SyncManifest.CODEC.decode(buffer));
	}

	@Test
	void decodeRejectsNegativeManifestCount() {
		FriendlyByteBuf buffer = manifestHeader();
		buffer.writeInt(-1);

		Check.rejects(() -> SyncManifest.CODEC.decode(buffer));
	}

	@Test
	void decodeRejectsInvalidUtf8() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeUUID(SESSION);
		buffer.writeUUID(SERVER);
		buffer.writeUUID(WORLD);
		buffer.writeBytes(new byte[32]);
		buffer.writeInt(1);
		buffer.writeByte(0xFF);

		Check.rejects(() -> SyncManifest.CODEC.decode(buffer));
	}

	@Test
	void manifestIsImmutable() {
		List<ManifestEntry> mutable = new ArrayList<>(entries());
		SyncManifest value = new SyncManifest(SESSION, SERVER, WORLD, "0.1.0", "26.3", 1, 1,
			"coworld-v1", 1, new RuntimeArtifact("server.jar", 7, hash(0x44)), mutable);
		mutable.clear();

		assertEquals(3, value.manifest().size());
		assertTrue(Arrays.equals(hash(0x11), value.manifest().get(0).sha256()));
	}

	private static FriendlyByteBuf manifestHeader() {
		return manifestHeader(new byte[32]);
	}

	private static FriendlyByteBuf manifestHeader(byte[] revision) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeUUID(SESSION);
		buffer.writeUUID(SERVER);
		buffer.writeUUID(WORLD);
		buffer.writeBytes(revision);
		Wire.utf(buffer, "0.1.0");
		Wire.utf(buffer, "26.3");
		buffer.writeInt(1);
		buffer.writeInt(1);
		Wire.nullableUtf(buffer, "coworld-v1");
		buffer.writeInt(1);
		Wire.utf(buffer, "server.jar");
		buffer.writeLong(7);
		buffer.writeBytes(hash(0x44));
		return buffer;
	}

	private static void writeEntry(FriendlyByteBuf buffer, int rootKind, String path, long length, byte[] hash) {
		buffer.writeByte(rootKind);
		Wire.utf(buffer, path);
		buffer.writeLong(length);
		buffer.writeBytes(hash);
	}

	private static String hex(byte[] bytes) {
		return java.util.HexFormat.of().formatHex(bytes);
	}
}
