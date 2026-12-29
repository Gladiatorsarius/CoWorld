package gladiatorsarius.coworld.client.cache;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class CacheMetadataTest {
	private static final SyncIdentity IDENTITY = new SyncIdentity(
		UUID.fromString("00000000-0000-4000-8000-000000000051"),
		UUID.fromString("00000000-0000-4000-8000-000000000052"));
	private static final byte[] HASH = new byte[32];
	private static final byte[] ARTIFACT_HASH = new byte[32];

	static {
		HASH[0] = 3;
		ARTIFACT_HASH[1] = 4;
	}

	@Test
	void roundTripsThroughTheRecordEncoding() throws IOException {
		CacheMetadata metadata = metadata("example.org");

		CacheMetadata read = CacheMetadata.read(input(metadata.encoded()));

		assertEquals(metadata, read);
		assertEquals(metadata.header(), CacheMetadata.readHeader(input(metadata.encoded())));
	}

	@Test
	void theHeaderCarriesTheRevisionWithoutTheManifest() throws IOException {
		CacheMetadata metadata = metadata("example.org");

		CacheMetadata.Header header = CacheMetadata.readHeader(input(metadata.encoded()));

		assertEquals(2, header.entryCount());
		assertArrayEquals(metadata.revisionId(), header.revisionId());
		assertEquals("example.org", header.serverAddress());
	}

	@Test
	void rejectsTrailingBytes() {
		byte[] encoded = metadata("example.org").encoded();
		byte[] padded = java.util.Arrays.copyOf(encoded, encoded.length + 1);

		assertThrows(IOException.class, () -> CacheMetadata.read(input(padded)));
	}

	@Test
	void rejectsATruncatedRecord() {
		byte[] encoded = metadata("example.org").encoded();

		assertThrows(IOException.class,
			() -> CacheMetadata.read(input(java.util.Arrays.copyOf(encoded, encoded.length - 8))));
	}

	@Test
	void rejectsAnotherFormat() {
		byte[] encoded = metadata("example.org").encoded();
		encoded[3] = 9;

		assertThrows(IOException.class, () -> CacheMetadata.read(input(encoded)));
	}

	@Test
	void normalizesTheAddressForLookup() {
		assertEquals("example.org", CacheMetadata.normalizeAddress(" Example.ORG:25565 "));
		assertEquals("example.org:25566", CacheMetadata.normalizeAddress("example.org:25566"));
	}

	@Test
	void rejectsAnEmptyAddress() {
		assertThrows(IllegalArgumentException.class, () -> CacheMetadata.normalizeAddress("  "));
	}

	@Test
	void rejectsARevisionThatIsNotAHash() {
		assertThrows(IllegalArgumentException.class, () -> new CacheMetadata("example.org", IDENTITY,
			"0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, new byte[4], artifact(), entries()));
	}

	@Test
	void declaresWhatHelloReports() {
		CacheMetadata metadata = metadata("example.org");

		assertEquals(IDENTITY.serverId(), metadata.declaration().serverUuid());
		assertEquals(IDENTITY.worldId(), metadata.declaration().worldUuid());
		assertEquals(metadata.entries(), metadata.declaration().manifest());
	}

	@Test
	void aRecordWithAnotherArtifactIsNotEqual() {
		byte[] otherHash = ARTIFACT_HASH.clone();
		otherHash[2] = 5;

		assertNotEquals(metadata("example.org"),
			metadata("example.org", new RuntimeArtifact("server.jar", 7, otherHash), entries()));
	}

	@Test
	void aRecordWithAnotherManifestEntryIsNotEqual() {
		List<ManifestEntry> changed = List.of(new ManifestEntry(1, "a.jar", 5, HASH),
			new ManifestEntry(2, "server.properties", 10, HASH));

		assertNotEquals(metadata("example.org"),
			metadata("example.org", artifact(), changed));
	}

	@Test
	void aHeaderWithAnotherArtifactIsNotEqual() {
		byte[] otherHash = ARTIFACT_HASH.clone();
		otherHash[2] = 5;

		assertNotEquals(metadata("example.org").header(),
			metadata("example.org", new RuntimeArtifact("server.jar", 7, otherHash), entries()).header());
	}

	@Test
	void rejectsAnOverlongCoworldVersion() {
		assertThrows(IllegalArgumentException.class, () -> metadata("example.org", "x".repeat(65), "26.3",
			"coworld-v1"));
	}

	@Test
	void rejectsAnOverlongMinecraftVersion() {
		assertThrows(IllegalArgumentException.class, () -> metadata("example.org", "0.106.0-alpha", "x".repeat(65),
			"coworld-v1"));
	}

	@Test
	void rejectsAnOverlongSchemaId() {
		assertThrows(IllegalArgumentException.class, () -> metadata("example.org", "0.106.0-alpha", "26.3",
			"x".repeat(65)));
	}

	private static CacheMetadata metadata(String address) {
		return metadata(address, artifact(), entries());
	}

	private static CacheMetadata metadata(String address, RuntimeArtifact artifact, List<ManifestEntry> entries) {
		return new CacheMetadata(address, IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1,
			HASH, artifact, entries);
	}

	private static CacheMetadata metadata(String address, String coworldVersion, String minecraftVersion,
			String schemaId) {
		return new CacheMetadata(address, IDENTITY, coworldVersion, minecraftVersion, 1, 1, schemaId, 1,
			HASH, artifact(), entries());
	}

	private static RuntimeArtifact artifact() {
		return new RuntimeArtifact("server.jar", 7, ARTIFACT_HASH);
	}

	private static List<ManifestEntry> entries() {
		return List.of(new ManifestEntry(1, "a.jar", 5, HASH),
			new ManifestEntry(2, "server.properties", 9, HASH));
	}

	private static DataInputStream input(byte[] bytes) {
		return new DataInputStream(new ByteArrayInputStream(bytes));
	}
}
