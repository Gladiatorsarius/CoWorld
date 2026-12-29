package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.Hello;
import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelloTest {
	@Test
	void convenienceConstructorSetsValid() {
		assertTrue(hello().valid());
	}

	@Test
	void unvalidatedConstructorKeepsInvalidFields() {
		Hello hello = new Hello("", 99, false, -1, -1, "", -1, null, false);

		assertFalse(hello.valid());
		assertEquals("", hello.releaseVersion());
		assertEquals(99, hello.protocolVersion());
		assertEquals(-1L, hello.diskAllowance());
		assertEquals(-1, hello.simulationDistance());
		assertEquals(-1, hello.schemaVersion());
	}

	@Test
	void rejectsInvalidReleaseVersion() {
		Check.rejects(() -> new Hello("", 1, false, 0, 0, "coworld-v1", 1, null));
	}

	@Test
	void rejectsUnsupportedProtocolVersion() {
		Check.rejects(() -> new Hello("2.1.0", 4, false, 0, 0, "coworld-v1", 1, null));
	}

	@Test
	void rejectsNegativeDiskAllowance() {
		Check.rejects(() -> new Hello("2.1.0", 1, false, -1, 0, "coworld-v1", 1, null));
	}

	@Test
	void rejectsNegativeSimulationDistance() {
		Check.rejects(() -> new Hello("2.1.0", 1, false, 0, -1, "coworld-v1", 1, null));
	}

	@Test
	void acceptsZeroAllowanceAndDistance() {
		Check.accepts(() -> new Hello("2.1.0", 1, false, 0, 0, "coworld-v1", 1, null));
	}

	@Test
	void rejectsInvalidSchema() {
		Check.rejects(() -> new Hello("2.1.0", 1, false, 0, 0, null, 1, null));
	}

	@Test
	void typeReturnsHelloType() {
		assertEquals(Hello.TYPE, hello().type());
	}

	@Test
	void codecRoundTripsACurrentVersionHello() {
		// The version the build announces is the one the codec has to carry; a widened accepted set is only real if a
		// current-version Hello survives a round trip.
		Hello decoded = Wire.decode(encode(new Hello("2.1.0", ProtocolVersion.CURRENT, false, 0, 0,
			"coworld-v1", 1, null)));

		assertTrue(decoded.valid());
		assertEquals(ProtocolVersion.CURRENT, decoded.protocolVersion());
		assertEquals("coworld-v1", decoded.schemaId());
	}

	@Test
	void codecRoundTripsWithNullSchema() {
		Hello decoded = Wire.decode(encode(hello()));

		assertTrue(decoded.valid());
		assertNull(decoded.schemaId());
		assertEquals(0, decoded.schemaVersion());
	}

	@Test
	void codecRoundTripsWithSchema() {
		Hello decoded = Wire.decode(encode(new Hello("2.1.0", 1, false, 0, 0,
			"coworld-v1", 1, null)));

		assertTrue(decoded.valid());
		assertEquals("coworld-v1", decoded.schemaId());
		assertEquals(1, decoded.schemaVersion());
	}

	@Test
	void codecRoundTripsWithCache() {
		ManifestEntry entry = new ManifestEntry(1, "mods/a.jar", 7, Wire.HASH);
		Hello decoded = Wire.decode(encode(new Hello("2.1.0", 1, true, 1024, 8,
			"coworld-v1", 1, Wire.cache(List.of(entry)))));

		assertTrue(decoded.valid());
		assertEquals(Wire.SERVER_UUID, decoded.cache().serverUuid());
		assertEquals(Wire.WORLD_UUID, decoded.cache().worldUuid());
		assertEquals("2.1.0", decoded.cache().coworldVersion());
		assertEquals("26.3", decoded.cache().minecraftVersion());
		assertEquals(1, decoded.cache().cacheFormatVersion());
		assertEquals(1, decoded.cache().hashFormatVersion());
		assertEquals("coworld-v1", decoded.cache().schemaId());
		assertEquals(1, decoded.cache().schemaVersion());
		assertEquals(1, decoded.cache().manifest().size());
		assertEquals("mods/a.jar", decoded.cache().manifest().get(0).path());
		assertEquals(7L, decoded.cache().manifest().get(0).storedLength());
		assertArrayEquals(Wire.HASH, decoded.cache().manifest().get(0).sha256());
	}

	@Test
	void codecRoundTripsWithOffloadingPreference() {
		Hello decoded = Wire.decode(encode(new Hello("2.1.0", 1, true, 1024, 8,
			"coworld-v1", 1, null)));

		assertTrue(decoded.offloading());
		assertEquals(1024L, decoded.diskAllowance());
		assertEquals(8, decoded.simulationDistance());
	}

	@Test
	void encodeSortsEntriesByRootBeforePath() {
		Hello unsorted = new Hello("2.1.0", 1, false, 0, 0, "coworld-v1", 1, Wire.cache(List.of(
			new ManifestEntry(2, "a", 0, Wire.HASH), new ManifestEntry(1, "z", 0, Wire.HASH))));

		Hello decoded = Wire.decode(encode(unsorted));

		assertEquals(1, decoded.cache().manifest().get(0).rootKind());
		assertEquals("z", decoded.cache().manifest().get(0).path());
		assertEquals(2, decoded.cache().manifest().get(1).rootKind());
		assertEquals("a", decoded.cache().manifest().get(1).path());
	}

	@Test
	void decodeAcceptsUnsignedPathOrder() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(2);
		Wire.entry(buf, 1, "b", 0);
		Wire.entry(buf, 1, "é", 0);

		Hello decoded = Wire.decode(buf);

		assertTrue(decoded.valid());
		assertEquals("é", decoded.cache().manifest().get(1).path());
	}

	@Test
	void decodeFallsBackOnEmptyRelease() {
		assertFalse(Wire.decode(Wire.hello("")).valid());
	}

	@Test
	void decodeFallsBackOnNegativeReleaseLength() {
		assertFalse(Wire.decode(Wire.helloWithReleaseLength(-1)).valid());
	}

	@Test
	void decodeFallsBackOnReleaseLongerThanPayload() {
		assertFalse(Wire.decode(Wire.helloWithReleaseLength(100)).valid());
	}

	@Test
	void decodeFallsBackOnMalformedUtf8Release() {
		assertFalse(Wire.decode(Wire.helloWithReleaseBytes((byte) 0xFF)).valid());
	}

	@Test
	void decodeAccepts32ByteRelease() {
		assertTrue(Wire.decode(Wire.hello("x".repeat(32))).valid());
	}

	@Test
	void decodeFallsBackOn33ByteRelease() {
		assertFalse(Wire.decode(Wire.hello("x".repeat(33))).valid());
	}

	@Test
	void decodeFallsBackOnInvalidNullablePresence() {
		FriendlyByteBuf buf = Wire.buffer();
		Wire.utf(buf, "2.1.0");
		buf.writeInt(1);
		buf.writeBoolean(false);
		buf.writeLong(0);
		buf.writeInt(0);
		buf.writeByte(2);
		Wire.utf(buf, "x");
		buf.writeInt(0);
		buf.writeByte(0);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeFallsBackOnUnsupportedProtocol() {
		assertFalse(Wire.decode(Wire.hello("2.1.0", 4, false, 0, 0)).valid());
	}

	@Test
	void decodeFallsBackOnNegativeAllowance() {
		assertFalse(Wire.decode(Wire.hello("2.1.0", 1, false, -1, 0)).valid());
	}

	@Test
	void decodeFallsBackOnNegativeDistance() {
		assertFalse(Wire.decode(Wire.hello("2.1.0", 1, false, 0, -1)).valid());
	}

	@Test
	void decodeFallsBackOnInvalidCachePresence() {
		FriendlyByteBuf buf = Wire.buffer();
		Wire.utf(buf, "2.1.0");
		Wire.helloTail(buf, 1, false, 0, 0, null, 0, 2);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeFallsBackOnTrailingBytes() {
		assertFalse(Wire.decode(Wire.helloWithTrailingByte()).valid());
	}

	@Test
	void decodeDrainsMalformedPayload() {
		FriendlyByteBuf buf = Wire.helloWithTrailingByte();
		Wire.decode(buf);

		assertEquals(0, buf.readableBytes());
	}

	@Test
	void decodeFallbackHasExpectedFields() {
		Hello decoded = Wire.decode(Wire.helloWithTrailingByte());

		assertEquals("invalid", decoded.releaseVersion());
		assertEquals(ProtocolVersion.V1, decoded.protocolVersion());
		assertFalse(decoded.offloading());
		assertEquals(0L, decoded.diskAllowance());
		assertEquals(0, decoded.simulationDistance());
		assertNull(decoded.schemaId());
		assertEquals(0, decoded.schemaVersion());
		assertNull(decoded.cache());
		assertFalse(decoded.valid());
	}

	@Test
	void decodeAcceptsEmptyCacheManifest() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(0);

		Hello decoded = Wire.decode(buf);

		assertTrue(decoded.valid());
		assertTrue(decoded.cache().manifest().isEmpty());
	}

	@Test
	void decodeFallsBackOnNegativeManifestCount() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(-1);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeFallsBackOnManifestCountAboveLimit() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(100_001);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeAccepts100000ManifestEntries() {
		Hello decoded = Wire.decode(Wire.helloWithEntries(Wire.entries(100_000)));

		assertEquals(100_000, decoded.cache().manifest().size());
	}

	@Test
	void decodeFallsBackOnNegativeStoredLength() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(1);
		Wire.entry(buf, 1, "a", -1);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeFallsBackOnOutOfOrderRoots() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(2);
		Wire.entry(buf, 2, "a", 0);
		Wire.entry(buf, 1, "b", 0);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeFallsBackOnOutOfOrderPaths() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(2);
		Wire.entry(buf, 1, "z", 0);
		Wire.entry(buf, 1, "a", 0);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void decodeFallsBackOnDuplicatePaths() {
		FriendlyByteBuf buf = Wire.helloWithCacheHeader();
		buf.writeInt(2);
		Wire.entry(buf, 1, "a", 0);
		Wire.entry(buf, 1, "a", 0);

		assertFalse(Wire.decode(buf).valid());
	}

	@Test
	void encodeRejectsEmptyReleaseWhenUnvalidated() {
		Check.rejects(() -> encode(new Hello("", 1, false, 0, 0, "coworld-v1", 1, null, false)));
	}

	@Test
	void encodeRejects33ByteReleaseWhenUnvalidated() {
		Check.rejects(() -> encode(new Hello("x".repeat(33), 1, false, 0, 0, "coworld-v1", 1, null, false)));
	}

	@Test
	void encodeAccepts32ByteRelease() {
		Check.accepts(() -> encode(new Hello("x".repeat(32), 1, false, 0, 0, "coworld-v1", 1, null)));
	}

	@Test
	void encodeRejectsEmptySchemaWhenUnvalidated() {
		Check.rejects(() -> encode(new Hello("2.1.0", 1, false, 0, 0, "", 0, null, false)));
	}

	@Test
	void encodeRejects129ByteSchemaWhenUnvalidated() {
		Check.rejects(() -> encode(new Hello("2.1.0", 1, false, 0, 0, "x".repeat(129), 1, null, false)));
	}

	@Test
	void encodeAccepts128ByteSchema() {
		Check.accepts(() -> encode(new Hello("2.1.0", 1, false, 0, 0, "x".repeat(128), 1, null)));
	}

	@Test
	void encodeAccepts100000ManifestEntries() {
		Hello hello = new Hello("2.1.0", 1, false, 0, 0, "coworld-v1", 1,
			Wire.cache(Wire.entries(100_000)));

		Check.accepts(() -> encode(hello));
	}

	@Test
	void encodeAcceptsManifestAt32Mib() {
		Hello hello = new Hello("2.1.0", 1, false, 0, 0, "coworld-v1", 1,
			Wire.cache(Wire.entries(8192, 4051)));

		Check.accepts(() -> encode(hello));
	}

	@Test
	void encodeRejectsManifestAbove32Mib() {
		Hello hello = new Hello("2.1.0", 1, false, 0, 0, "coworld-v1", 1,
			Wire.cache(Wire.entries(8192, 4051, 1)));

		Check.rejects(() -> encode(hello));
	}

	@Test
	void decodeAcceptsManifestAt32Mib() {
		Hello decoded = Wire.decode(Wire.helloWithEntries(Wire.entries(8192, 4051)));

		assertTrue(decoded.valid());
	}

	@Test
	void decodeRejectsManifestAbove32Mib() {
		assertFalse(Wire.decode(Wire.helloWithEntries(Wire.entries(8192, 4051, 1))).valid());
	}

	private static FriendlyByteBuf encode(Hello hello) {
		FriendlyByteBuf buf = Wire.buffer();
		Hello.CODEC.encode(buf, hello);
		return buf;
	}

	private static Hello hello() {
		return new Hello("2.1.0", 1, true, 1024, 8, null, 0, null);
	}
}
