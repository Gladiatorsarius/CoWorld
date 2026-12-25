package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.ManifestEntry;
import gladiatorsarius.coworld.common.protocol.SyncPackets.RuntimeArtifact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CacheUsageTest {
	@TempDir
	Path temp;

	@Test
	void reportsUsableSpaceForTheCacheFilesystem() throws Exception {
		Path cache = temp.resolve("coworld-cache").resolve("server").resolve("world");

		assertTrue(CacheUsage.usableBytes(cache) > 0);
		assertTrue(Files.isDirectory(cache));
	}

	@Test
	void refusesARelativeCacheRootForTheSpaceCheck() {
		assertThrows(IllegalArgumentException.class,
			() -> CacheUsage.usableBytes(Path.of("relative-cache")));
	}

	@Test
	void countsPublishedRevisionBytes() throws Exception {
		Path cache = temp.resolve("cache");
		CachePublisher publisher = new CachePublisher(cache);
		ManifestEntry entry = CachePublisherTest.entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = CachePublisherTest.artifact("server.jar", "artifact");
		byte[] revision = new byte[32];
		publisher.beginRevision(revision);
		write(publisher.entryPath(revision, entry), "aaa");
		write(publisher.artifactPath(revision, artifact), "artifact");
		publisher.publish(revision, List.of(entry), artifact);

		assertEquals(11, CacheUsage.committedBytes(cache));
	}

	@Test
	void countsRevisionsNestedUnderServerAndWorld() throws Exception {
		Path nested = temp.resolve("coworld-cache").resolve("server").resolve("world");
		CachePublisher publisher = new CachePublisher(nested);
		ManifestEntry entry = CachePublisherTest.entry(1, "a.jar", "aaa");
		RuntimeArtifact artifact = CachePublisherTest.artifact("server.jar", "artifact");
		byte[] revision = new byte[32];
		publisher.beginRevision(revision);
		write(publisher.entryPath(revision, entry), "aaa");
		write(publisher.artifactPath(revision, artifact), "artifact");
		publisher.publish(revision, List.of(entry), artifact);

		assertEquals(11, CacheUsage.committedBytes(temp.resolve("coworld-cache")));
		assertEquals(11, CacheUsage.committedBytes(nested));
	}

	@Test
	void countsAbandonedStagingBytes() throws Exception {
		Path cache = temp.resolve("cache");
		CachePublisher publisher = new CachePublisher(cache);
		ManifestEntry entry = CachePublisherTest.entry(1, "a.jar", "aaa");
		byte[] revision = new byte[32];
		publisher.beginRevision(revision);
		write(publisher.entryPath(revision, entry), "aaa");

		assertEquals(3, CacheUsage.committedBytes(cache));
	}

	@Test
	void ignoresDirectoriesOutsideTheCacheLayout() throws Exception {
		Path cache = temp.resolve("cache");
		Files.createDirectories(cache.resolve("other/revisions"));
		Files.writeString(cache.resolve("other/revisions/loose.bin"), "junk");

		assertEquals(0, CacheUsage.committedBytes(cache));
	}

	@Test
	void countsNothingWithoutPublishedRevisions() throws Exception {
		Files.createDirectory(temp.resolve("cache"));

		assertEquals(0, CacheUsage.committedBytes(temp.resolve("cache")));
		assertEquals(0, CacheUsage.committedBytes(temp.resolve("missing")));
	}

	private static void write(Path path, String content) throws Exception {
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}
}
