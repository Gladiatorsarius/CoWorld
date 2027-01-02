package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachePublisherTest {
	private static final byte[] REVISION = new byte[32];

	@TempDir
	Path temp;

	@Test
	void openingForVerificationDoesNotCreateDirectories() throws Exception {
		CachePublisher publisher = publisher();

		assertFalse(Files.exists(publisher.cacheRoot()));
	}

	@Test
	void publishesVerifiedRevisionAtomically() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");

		Path published = publisher.publish(REVISION, List.of(entry), artifact);

		assertTrue(Files.isDirectory(published));
		assertEquals("aaa", Files.readString(published.resolve("mods/a.jar")));
		assertEquals("artifact", Files.readString(published.resolve("runtime/server.jar")));
		assertFalse(Files.exists(publisher.stagingPath(REVISION)));
	}

	@Test
	void retirementAtTheCommitPointPreventsPublication() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");

		Path published = publisher.publishIf(REVISION, List.of(entry), artifact, () -> {
			assertTrue(Files.isDirectory(publisher.stagingPath(REVISION)));
			assertFalse(Files.exists(publisher.revisionPath(REVISION)));
			return false;
		});

		assertNull(published);
		assertFalse(Files.exists(publisher.revisionPath(REVISION)));
	}

	@Test
	void verifiesStagingBeforeClaimingPublication() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "bbb");
		write(publisher, artifact, "artifact");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publishIf(REVISION, List.of(entry), artifact, () -> {
				throw new AssertionError("unverified staging must not claim publication");
			}));

		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
	}

	@Test
	void rejectsHashMismatch() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "bbb");
		write(publisher, artifact, "artifact");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(entry), artifact));
		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
	}

	@Test
	void rejectsMissingEntry() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, artifact, "artifact");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(entry), artifact));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsExtraFiles() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Files.writeString(publisher.stagingPath(REVISION).resolve("smuggled.txt"), "x");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(entry), artifact));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsPublishWithoutStaging() throws Exception {
		CachePublisher publisher = publisher();

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(), artifact("server.jar", "artifact")));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void discardsInterruptedStaging() throws Exception {
		CachePublisher publisher = publisher();
		Path staging = publisher.beginRevision(REVISION);
		Files.writeString(staging.resolve("junk.bin"), "junk");

		Path fresh = publisher.beginRevision(REVISION);

		assertFalse(Files.exists(fresh.resolve("junk.bin")));
	}

	@Test
	void reusesAlreadyPublishedRevision() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Path first = publisher.publish(REVISION, List.of(entry), artifact);
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");

		Path second = publisher.publish(REVISION, List.of(entry), artifact);

		assertEquals(first, second);
		assertFalse(Files.exists(publisher.stagingPath(REVISION)));
	}

	@Test
	void verificationRejectsTamperedPublishedBytes() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Path published = publisher.publish(REVISION, List.of(entry), artifact);
		Files.writeString(published.resolve("mods/a.jar"), "bbb");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.verifyPublished(REVISION, List.of(entry), artifact));

		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
	}

	@Test
	void rejectsDamagedExistingRevision() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Path published = publisher.publish(REVISION, List.of(entry), artifact);
		Files.writeString(published.resolve("mods/a.jar"), "bbb");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(entry), artifact));
		assertEquals(SyncPackets.REJECT_HASH_MISMATCH, failure.reason());
	}

	@Test
	void rejectsSymlinkInsideStaging() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Files.createSymbolicLink(publisher.stagingPath(REVISION).resolve("extra-link"),
			publisher.stagingPath(REVISION).resolve("mods/a.jar"));

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(entry), artifact));
		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsSymlinkedCacheAncestor() throws Exception {
		Path real = Files.createDirectories(temp.resolve("real"));
		Path link = temp.resolve("linked");
		Files.createSymbolicLink(link, real);

		assertThrows(java.io.IOException.class, () -> new CachePublisher(link.resolve("cache")));
	}

	@Test
	void rejectsASymlinkedStagingRoot() throws Exception {
		Path cache = Files.createDirectories(temp.resolve("cache"));
		Files.createSymbolicLink(cache.resolve(CachePublisher.STAGING),
			Files.createDirectories(temp.resolve("elsewhere")));

		assertThrows(IOException.class, () -> new CachePublisher(cache));
	}

	@Test
	void rejectsASymlinkedRevisionsRoot() throws Exception {
		Path cache = Files.createDirectories(temp.resolve("cache"));
		Files.createSymbolicLink(cache.resolve(CachePublisher.REVISIONS),
			Files.createDirectories(temp.resolve("elsewhere")));

		assertThrows(IOException.class, () -> new CachePublisher(cache));
	}

	/** An absent revision is not a verified one; the receipt must not read it as a hit. */
	@Test
	void anAbsentRevisionIsNotVerified() throws Exception {
		CachePublisher publisher = publisher();

		assertFalse(publisher.verifyPublished(REVISION, List.of(), artifact("server.jar", "artifact")));
	}

	@Test
	void verificationRefusesASymlinkedRevisionsDirectory() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		publisher.publish(REVISION, List.of(entry), artifact);
		Path moved = Files.move(publisher.revisionsRoot(), temp.resolve("revisions-moved"));
		Files.createSymbolicLink(publisher.revisionsRoot(), moved);

		assertThrows(IOException.class, () -> publisher.verifyPublished(REVISION, List.of(entry), artifact));
	}

	@Test
	void verificationRefusesExtraFiles() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Path published = publisher.publish(REVISION, List.of(entry), artifact);
		Files.writeString(published.resolve("extra.txt"), "unexpected");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.verifyPublished(REVISION, List.of(entry), artifact));

		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void publishingOverAnExistingRevisionRefusesExtraFiles() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = artifact("server.jar", "artifact");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");
		Path published = publisher.publish(REVISION, List.of(entry), artifact);
		Files.writeString(published.resolve("extra.txt"), "unexpected");
		publisher.beginRevision(REVISION);
		write(publisher, entry, "aaa");
		write(publisher, artifact, "artifact");

		SyncFailure failure = assertThrows(SyncFailure.class,
			() -> publisher.publish(REVISION, List.of(entry), artifact));

		assertEquals(SyncPackets.REJECT_PROTOCOL_VIOLATION, failure.reason());
	}

	@Test
	void rejectsRelativeCacheRoot() {
		assertThrows(IllegalArgumentException.class, () -> new CachePublisher(Path.of("relative")));
	}

	@Test
	void keepsEntryPathsInsideStaging() throws Exception {
		CachePublisher publisher = publisher();
		ManifestEntry entry = entry(1, "deep/a.jar", "aaa");

		Path path = publisher.entryPath(REVISION, entry);

		assertTrue(path.startsWith(publisher.stagingPath(REVISION)));
		assertTrue(path.endsWith(Path.of("mods/deep/a.jar")));
	}

	@Test
	void discardsStagingOnDemand() throws Exception {
		CachePublisher publisher = publisher();
		publisher.beginRevision(REVISION);

		publisher.discard(REVISION);

		assertFalse(Files.exists(publisher.stagingPath(REVISION)));
	}

	static ManifestEntry entry(int rootKind, String path, String content) {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		return new ManifestEntry(rootKind, path, bytes.length, ManifestBuilderTest.sha256(content));
	}

	static RuntimeArtifact artifact(String name, String content) {
		return new RuntimeArtifact(name, content.length(), ManifestBuilderTest.sha256(content));
	}

	private CachePublisher publisher() throws IOException {
		return new CachePublisher(temp.resolve("cache"));
	}

	private static void write(CachePublisher publisher, ManifestEntry entry, String content) throws Exception {
		Path path = publisher.entryPath(REVISION, entry);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}

	private static void write(CachePublisher publisher, RuntimeArtifact artifact, String content) throws Exception {
		Path path = publisher.artifactPath(REVISION, artifact);
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}
}
