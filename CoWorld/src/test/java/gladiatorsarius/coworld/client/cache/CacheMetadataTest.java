package gladiatorsarius.coworld.client.cache;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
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
	void aHeaderAtTheEntryBoundIsAccepted() throws IOException {
		// The bound is inclusive: a manifest with exactly the maximum number of entries is the largest the protocol
		// allows, so its header has to be readable.
		var entries = new java.util.ArrayList<ManifestEntry>(CoWorldPackets.MAX_MANIFEST_ENTRIES);
		for (int index = 0; index < CoWorldPackets.MAX_MANIFEST_ENTRIES; index++) {
			entries.add(new ManifestEntry(1, "mods/" + index + ".jar", 1, HASH));
		}
		var atBound = new CacheMetadata("example.org", IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1,
			HASH, new RuntimeArtifact("server.jar", 7, HASH), entries);

		assertEquals(CoWorldPackets.MAX_MANIFEST_ENTRIES,
			CacheMetadata.readHeader(input(atBound.encoded())).entryCount());
	}

	@Test
	void theRecordHashIsPinned() {
		// The record's hash covers the manifest entries, and no other test can see how they enter it: two records still
		// hash differently if the combination changes. The exact value is pinned so that combination cannot drift.
		assertEquals(-563683937, metadata("example.org").hashCode());
	}

	@Test
	void recordsWithDifferentEntriesDoNotShareAHash() {
		// The entry list is part of the record's hash, so two records whose manifests differ must not land in the same
		// bucket; without that the entry hash could be dropped and nothing would notice.
		List<ManifestEntry> changed = List.of(new ManifestEntry(1, "a.jar", 5, HASH),
			new ManifestEntry(2, "server.properties", 10, HASH));

		assertNotEquals(metadata("example.org").hashCode(),
			metadata("example.org", artifact(), changed).hashCode());
	}

	@Test
	void aHeaderIsEqualToItselfAndToAnEqualHeader() {
		var header = metadata("example.org").header();

		assertTrue(header.equals(header));
		assertEquals(header, metadata("example.org").header());
		assertEquals(header.hashCode(), metadata("example.org").header().hashCode());
	}

	@Test
	void headersThatDifferDoNotShareAHash() {
		// Hashing every header to the same value would still satisfy equal headers sharing a hash, so this is the
		// assertion that keeps the fields in the hash: two headers differing in the server address land in different
		// buckets.
		assertNotEquals(metadata("example.org").header().hashCode(),
			metadata("other.example").header().hashCode());
	}

	@Test
	void aHeaderIsNotEqualToAnotherKindOfObject() {
		assertFalse(metadata("example.org").header().equals("example.org"));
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

	@Test
	void twoCopiesOfTheSameMetadataAreEqualAndHashAlike() {
		CacheMetadata one = metadata("example.org");
		CacheMetadata other = metadata("example.org");

		assertEquals(one, other);
		assertEquals(one.hashCode(), other.hashCode());
	}

	@Test
	void aManifestEntryThatDiffersIsNotTheSameMetadata() {
		List<ManifestEntry> differentLength = List.of(new ManifestEntry(1, "a.jar", 6, HASH),
			new ManifestEntry(2, "server.properties", 9, HASH));
		List<ManifestEntry> differentPath = List.of(new ManifestEntry(1, "b.jar", 5, HASH),
			new ManifestEntry(2, "server.properties", 9, HASH));
		List<ManifestEntry> differentRoot = List.of(new ManifestEntry(2, "a.jar", 5, HASH),
			new ManifestEntry(2, "server.properties", 9, HASH));
		byte[] otherHash = HASH.clone();
		otherHash[1] = 9;
		List<ManifestEntry> differentHash = List.of(new ManifestEntry(1, "a.jar", 5, otherHash),
			new ManifestEntry(2, "server.properties", 9, HASH));

		assertNotEquals(metadata("example.org"), metadata("example.org", artifact(), differentLength));
		assertNotEquals(metadata("example.org"), metadata("example.org", artifact(), differentPath));
		assertNotEquals(metadata("example.org"), metadata("example.org", artifact(), differentRoot));
		assertNotEquals(metadata("example.org"), metadata("example.org", artifact(), differentHash));
	}

	@Test
	void aManifestWithOneMoreEntryIsNotTheSameMetadata() {
		List<ManifestEntry> longer = List.of(new ManifestEntry(1, "a.jar", 5, HASH),
			new ManifestEntry(2, "server.properties", 9, HASH),
			new ManifestEntry(1, "mods/c.jar", 4, HASH));

		assertNotEquals(metadata("example.org"), metadata("example.org", artifact(), longer));
	}

	@Test
	void aDifferentAddressIsNotTheSameMetadata() {
		assertNotEquals(metadata("example.org"), metadata("example.org:25566"));
	}

	@Test
	void aMetadataEqualsItself() {
		CacheMetadata metadata = metadata("example.org");

		assertEquals(metadata, metadata);
		assertFalse(metadata.equals("not metadata"));
	}

	@Test
	void everyFieldOfTheMetadataDecidesEquality() {
		byte[] otherRevision = HASH.clone();
		otherRevision[2] = 7;
		List<CacheMetadata> different = List.of(
			variant(new SyncIdentity(UUID.fromString("00000000-0000-4000-8000-000000000053"),
				UUID.fromString("00000000-0000-4000-8000-000000000054")), "0.106.0-alpha", "26.3", 1, 1,
				"coworld-v1", 1, HASH, artifact(), entries()),
			variant(IDENTITY, "0.107.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.4", 1, 1, "coworld-v1", 1, HASH, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.3", 2, 1, "coworld-v1", 1, HASH, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 2, "coworld-v1", 1, HASH, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v2", 1, HASH, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 2, HASH, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, otherRevision, artifact(), entries()),
			variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH,
				new RuntimeArtifact("server.jar", 8, ARTIFACT_HASH), entries()));

		for (CacheMetadata other : different) {
			assertNotEquals(metadata("example.org"), other);
		}
	}

	private static CacheMetadata variant(SyncIdentity identity, String coworldVersion, String minecraftVersion,
			int cacheFormatVersion, int hashFormatVersion, String schemaId, int schemaVersion, byte[] revisionId,
			RuntimeArtifact artifact, List<ManifestEntry> entries) {
		return new CacheMetadata("example.org", identity, coworldVersion, minecraftVersion, cacheFormatVersion,
			hashFormatVersion, schemaId, schemaVersion, revisionId, artifact, entries);
	}

	@Test
	void metadataThatDiffersHashesDifferently() {
		List<ManifestEntry> otherEntries = List.of(new ManifestEntry(1, "a.jar", 6, HASH),
			new ManifestEntry(2, "server.properties", 9, HASH));

		assertNotEquals(metadata("example.org").hashCode(),
			metadata("example.org", artifact(), otherEntries).hashCode());
		assertNotEquals(metadata("example.org").hashCode(), metadata("other.org").hashCode());
	}

	@Test
	void theVersionFieldsAcceptZeroAndRefuseBelowIt() {
		assertEquals(0, variant(IDENTITY, "0.106.0-alpha", "26.3", 0, 0, "coworld-v1", 0, HASH, artifact(), entries())
			.cacheFormatVersion());
		assertThrows(IllegalArgumentException.class,
			() -> variant(IDENTITY, "0.106.0-alpha", "26.3", -1, 1, "coworld-v1", 1, HASH, artifact(), entries()));
		assertThrows(IllegalArgumentException.class,
			() -> variant(IDENTITY, "0.106.0-alpha", "26.3", 1, -1, "coworld-v1", 1, HASH, artifact(), entries()));
		assertThrows(IllegalArgumentException.class,
			() -> variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", -1, HASH, artifact(), entries()));
	}

	@Test
	void anAddressAtTheByteBoundIsAcceptedAndOneMoreIsNot() {
		String atBound = "a".repeat(255);

		assertEquals(atBound, CacheMetadata.normalizeAddress(atBound));
		assertThrows(IllegalArgumentException.class, () -> CacheMetadata.normalizeAddress("a".repeat(256)));
		assertThrows(IllegalArgumentException.class, () -> CacheMetadata.normalizeAddress("   "));
	}

	@Test
	void aVersionAtTheByteBoundIsAcceptedAndOneMoreIsNot() {
		String atBound = "v".repeat(64);

		assertEquals(atBound, variant(IDENTITY, atBound, "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(), entries())
			.coworldVersion());
		assertThrows(IllegalArgumentException.class,
			() -> variant(IDENTITY, "v".repeat(65), "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(), entries()));
	}

	@Test
	void aManifestAtTheEntryBoundIsAcceptedAndOneMoreIsNot() {
		List<ManifestEntry> atBound = new java.util.ArrayList<>();
		for (int index = 0; index < CoWorldPackets.MAX_MANIFEST_ENTRIES; index++) {
			atBound.add(new ManifestEntry(1, "entry-" + index, 1, HASH));
		}

		assertEquals(CoWorldPackets.MAX_MANIFEST_ENTRIES,
			variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(), atBound)
				.entries().size());
		atBound.add(new ManifestEntry(1, "one-too-many", 1, HASH));
		assertThrows(IllegalArgumentException.class,
			() -> variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(), atBound));
	}

	@Test
	void anEmptyManifestRoundTrips() throws IOException {
		CacheMetadata empty = variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(),
			List.of());

		assertEquals(empty, CacheMetadata.read(input(empty.encoded())));
	}

	@Test
	void anEmptyManifestHeaderSaysItHoldsNoEntries() throws IOException {
		CacheMetadata empty = variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(),
			List.of());

		assertEquals(0, CacheMetadata.readHeader(input(empty.encoded())).entryCount());
	}

	@Test
	void anEmptyTextFieldRoundTrips() throws IOException {
		CacheMetadata emptySchema = variant(IDENTITY, "0.106.0-alpha", "26.3", 1, 1, "", 1, HASH, artifact(), entries());

		assertEquals(emptySchema, CacheMetadata.read(input(emptySchema.encoded())));
	}

	@Test
	void aVersionAtTheByteBoundRoundTrips() throws IOException {
		String atBound = "v".repeat(64);
		CacheMetadata metadata = variant(IDENTITY, atBound, "26.3", 1, 1, "coworld-v1", 1, HASH, artifact(), entries());

		assertEquals(metadata, CacheMetadata.read(input(metadata.encoded())));
	}
}
