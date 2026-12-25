package gladiatorsarius.coworld.common.protocol;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncAdmissionResult;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncFilePart;
import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncCacheStatus;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SyncWireTest {
	private static final UUID SESSION = new UUID(0L, 9L);
	private static final byte[] REVISION = SyncManifestTest.hash(0x55);

	@Test
	void cacheStatusRoundTripsHitAndMiss() {
		for (boolean cached : new boolean[]{true, false}) {
			FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
			SyncCacheStatus.CODEC.encode(buffer, new SyncCacheStatus(SESSION, REVISION, cached));
			SyncCacheStatus decoded = SyncCacheStatus.CODEC.decode(buffer);
			assertEquals(SESSION, decoded.sessionId());
			assertArrayEquals(REVISION, decoded.revisionId());
			assertEquals(cached, decoded.cached());
			assertEquals(SyncCacheStatus.TYPE, decoded.type());
			assertEquals(0, buffer.readableBytes());
		}
	}

	@Test
	void cacheStatusRejectsTrailingBytesAndInvalidFlags() {
		FriendlyByteBuf invalidFlag = new FriendlyByteBuf(Unpooled.buffer());
		invalidFlag.writeUUID(SESSION).writeBytes(REVISION).writeByte(2);
		Check.rejects(() -> SyncCacheStatus.CODEC.decode(invalidFlag));
		FriendlyByteBuf trailing = new FriendlyByteBuf(Unpooled.buffer());
		SyncCacheStatus.CODEC.encode(trailing, new SyncCacheStatus(SESSION, REVISION, true));
		trailing.writeByte(0);
		Check.rejects(() -> SyncCacheStatus.CODEC.decode(trailing));
	}

	@Test
	void cacheStatusChecksItsScopeAndCopiesRevisionBytes() {
		Check.rejects(() -> new SyncCacheStatus(null, REVISION, true));
		Check.rejects(() -> new SyncCacheStatus(SESSION, null, true));
		Check.rejects(() -> new SyncCacheStatus(SESSION, new byte[31], true));
		byte[] input = REVISION.clone();
		SyncCacheStatus status = new SyncCacheStatus(SESSION, input, true);
		input[0] = 0;
		status.revisionId()[1] = 0;
		assertArrayEquals(REVISION, status.revisionId());
	}

	@Test
	void partRoundTrips() {
		byte[] data = {1, 2, 3};
		SyncFilePart part = new SyncFilePart(SESSION, REVISION, 2, 4, 9, data);
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncFilePart.CODEC.encode(buffer, part);
		assertEquals(buffer.readableBytes(), SyncPackets.PART_HEADER_BYTES + part.length());

		SyncFilePart decoded = SyncFilePart.CODEC.decode(buffer);

		assertEquals(SESSION, decoded.sessionId());
		assertArrayEquals(REVISION, decoded.revisionId());
		assertEquals(2, decoded.entryIndex());
		assertEquals(4L, decoded.offset());
		assertEquals(9L, decoded.totalLength());
		assertArrayEquals(data, decoded.data());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void partRejectsInvalidFields() {
		Check.rejects(() -> new SyncFilePart(null, REVISION, 0, 0, 1, new byte[]{1}));
		Check.rejects(() -> new SyncFilePart(SESSION, new byte[31], 0, 0, 1, new byte[]{1}));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, -1, 0, 1, new byte[]{1}));
		Check.accepts(() -> new SyncFilePart(SESSION, REVISION, CoWorldPackets.MAX_MANIFEST_ENTRIES, 0, 1, new byte[]{1}));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, CoWorldPackets.MAX_MANIFEST_ENTRIES + 1, 0, 1, new byte[]{1}));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, 0, -1, 1, new byte[]{1}));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, 0, 0, -1, new byte[]{1}));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, 0, 0, 1, new byte[0]));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, 0, 0, 1, new byte[SyncPackets.MAX_PART_BYTES + 1]));
		Check.rejects(() -> new SyncFilePart(SESSION, REVISION, 0, 1, 1, new byte[]{1}));
	}

	@Test
	void partAcceptsTheLargestPartAndHighestIndex() {
		byte[] data = new byte[SyncPackets.MAX_PART_BYTES];

		SyncFilePart part = new SyncFilePart(SESSION, REVISION,
			CoWorldPackets.MAX_MANIFEST_ENTRIES - 1, 0, SyncPackets.MAX_PART_BYTES, data);

		assertEquals(SyncPackets.MAX_PART_BYTES, part.data().length);
	}

	@Test
	void partDecodeRejectsBadLengths() {
		FriendlyByteBuf zeroLength = partHeader(0);
		Check.rejects(() -> SyncFilePart.CODEC.decode(zeroLength));
		FriendlyByteBuf tooLarge = partHeader(SyncPackets.MAX_PART_BYTES + 1);
		Check.rejects(() -> SyncFilePart.CODEC.decode(tooLarge));
		FriendlyByteBuf shortBuffer = partHeader(5);
		shortBuffer.writeByte(1);
		Check.rejects(() -> SyncFilePart.CODEC.decode(shortBuffer));
	}

	@Test
	void partDecodeRejectsTrailingBytes() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncFilePart.CODEC.encode(buffer, new SyncFilePart(SESSION, REVISION, 0, 0, 1, new byte[]{7}));
		buffer.writeByte(0);

		Check.rejects(() -> SyncFilePart.CODEC.decode(buffer));
	}

	@Test
	void partReportsItsPayloadLengthWithoutCopying() {
		SyncFilePart part = new SyncFilePart(SESSION, REVISION, 0, 0, 5, new byte[]{1, 2, 3, 4, 5});

		assertEquals(5, part.length());
	}

	@Test
	void partCopiesArrays() {
		byte[] revision = SyncManifestTest.hash(0x55);
		byte[] data = {1, 2};
		SyncFilePart part = new SyncFilePart(SESSION, revision, 0, 0, 2, data);
		revision[0] = 0;
		data[0] = 0;

		assertEquals(0x55, part.revisionId()[0] & 0xFF);
		assertEquals(1, part.data()[0]);
	}

	@Test
	void admissionResultRoundTrips() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncAdmissionResult.CODEC.encode(buffer, SyncAdmissionResult.reject(SESSION, REVISION,
			SyncPackets.REJECT_HASH_MISMATCH));

		SyncAdmissionResult decoded = SyncAdmissionResult.CODEC.decode(buffer);

		assertEquals(SESSION, decoded.sessionId());
		assertArrayEquals(REVISION, decoded.revisionId());
		assertEquals(false, decoded.accepted());
		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, decoded.reason());
		assertEquals("hash mismatch", decoded.reasonName());
		assertEquals(0, buffer.readableBytes());
	}

	@Test
	void admissionResultAcceptsOnlyZeroReason() {
		SyncAdmissionResult accepted = SyncAdmissionResult.accept(SESSION, REVISION);

		assertEquals(true, accepted.accepted());
		assertEquals(0, accepted.reason());
		assertEquals("accepted", accepted.reasonName());
		Check.rejects(() -> new SyncAdmissionResult(SESSION, REVISION, true, 1));
		Check.rejects(() -> new SyncAdmissionResult(SESSION, REVISION, false, 0));
		Check.rejects(() -> new SyncAdmissionResult(SESSION, REVISION, false, 7));
		Check.rejects(() -> new SyncAdmissionResult(null, REVISION, true, 0));
		Check.rejects(() -> new SyncAdmissionResult(SESSION, new byte[1], true, 0));
	}

	@Test
	void admissionReasonNamesCoverEveryReason() {
		assertEquals("insufficient allowance", SyncAdmissionResult.reject(SESSION, REVISION,
			SyncPackets.REJECT_INSUFFICIENT_ALLOWANCE).reasonName());
		assertEquals("write failure", SyncAdmissionResult.reject(SESSION, REVISION,
			SyncPackets.REJECT_WRITE_FAILURE).reasonName());
		assertEquals("unsupported", SyncAdmissionResult.reject(SESSION, REVISION,
			SyncPackets.REJECT_UNSUPPORTED).reasonName());
		assertEquals("protocol violation", SyncAdmissionResult.reject(SESSION, REVISION,
			SyncPackets.REJECT_PROTOCOL_VIOLATION).reasonName());
		assertEquals("revision changed", SyncAdmissionResult.reject(SESSION, REVISION,
			SyncPackets.REJECT_REVISION_CHANGED).reasonName());
	}

	@Test
	void admissionResultDecodeRejectsTrailingBytes() {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		SyncAdmissionResult.CODEC.encode(buffer, SyncAdmissionResult.accept(SESSION, REVISION));
		buffer.writeByte(0);

		Check.rejects(() -> SyncAdmissionResult.CODEC.decode(buffer));
	}

	@Test
	void exposesItsPayloadTypes() {
		assertEquals(SyncPackets.SyncFilePart.TYPE,
			new SyncFilePart(SESSION, REVISION, 0, 0, 1, new byte[]{1}).type());
		assertEquals(SyncPackets.SyncAdmissionResult.TYPE,
			SyncAdmissionResult.accept(SESSION, REVISION).type());
	}

	@Test
	void runtimeArtifactAcceptsTheLongestName() {
		String name = "a".repeat(SyncPackets.RUNTIME_NAME_BYTES);

		assertEquals(name, new RuntimeArtifact(name, 1, SyncManifestTest.hash(1)).name());
		Check.rejects(() -> new RuntimeArtifact(name + "a", 0, SyncManifestTest.hash(1)));
	}

	@Test
	void runtimeArtifactRejectsPathsAndReservedNames() {
		Check.rejects(() -> new RuntimeArtifact("a:b", 1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("CON", 1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("a.", 1, SyncManifestTest.hash(1)));
	}

	@Test
	void runtimeArtifactRejectsUnsafeNames() {
		Check.rejects(() -> new RuntimeArtifact("", 1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact(null, 1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("dir/server.jar", 1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("dir\\server.jar", 1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("x".repeat(SyncPackets.RUNTIME_NAME_BYTES + 1), 1,
			SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("server.jar", -1, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("server.jar", 0, SyncManifestTest.hash(1)));
		Check.rejects(() -> new RuntimeArtifact("server.jar", 1, new byte[31]));
	}

	@Test
	void runtimeArtifactCopiesHash() {
		byte[] hash = SyncManifestTest.hash(1);
		RuntimeArtifact artifact = new RuntimeArtifact("server.jar", 1, hash);
		hash[0] = 0;

		assertEquals(1, artifact.sha256()[0]);
	}

	@Test
	void platformAliasKeyFoldsCaseAndTrailingDots() {
		assertEquals("config/options.txt", CoWorldPackets.platformAliasKey("Config/Options.txt"));
		assertEquals("a/b", CoWorldPackets.platformAliasKey("a/b. "));
	}

	private static FriendlyByteBuf partHeader(int length) {
		FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
		buffer.writeUUID(SESSION);
		buffer.writeBytes(REVISION);
		buffer.writeInt(0);
		buffer.writeLong(0);
		buffer.writeLong(length);
		buffer.writeInt(length);
		return buffer;
	}
}
