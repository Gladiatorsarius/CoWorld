package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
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

	@Test
	void countsThePublishedUseIndex() throws Exception {
		Files.write(temp.resolve(CacheUseIndex.FILE), new byte[19]);

		assertEquals(19, CacheUsage.committedBytes(temp));
	}

	@Test
	void countsAnInterruptedFirstUseIndexPublication() throws Exception {
		Files.write(temp.resolve(CacheUseIndex.PENDING), new byte[7]);

		assertEquals(7, CacheUsage.committedBytes(temp));
	}

	@Test
	void addsBothCoexistingIndexFilesToStoredCacheBytes() throws Exception {
		Files.write(temp.resolve(CacheUseIndex.FILE), new byte[19]);
		Files.write(temp.resolve(CacheUseIndex.PENDING), new byte[7]);
		write(temp.resolve("server/world").resolve(CachePublisher.REVISIONS).resolve("stored.bin"), "abc");
		write(temp.resolve("server/world").resolve(CachePublisher.STAGING).resolve("partial.bin"), "de");

		assertEquals(31, CacheUsage.committedBytes(temp));
	}

	@Test
	void ignoresUseIndexLookAlikesOutsideTheExactRootPaths() throws Exception {
		Files.write(temp.resolve(CacheUseIndex.PENDING + ".backup"), new byte[9]);
		Path nested = Files.createDirectories(temp.resolve("server/world"));
		Files.write(nested.resolve(CacheUseIndex.FILE), new byte[17]);
		Files.write(nested.resolve(CacheUseIndex.PENDING), new byte[25]);

		assertEquals(0, CacheUsage.committedBytes(temp));
	}

	@Test
	void rejectsADirectoryAtThePublishedUseIndexPath() throws Exception {
		Files.createDirectory(temp.resolve(CacheUseIndex.FILE));

		assertThrows(IOException.class, () -> CacheUsage.committedBytes(temp));
	}

	@Test
	void rejectsADanglingSymlinkAtThePendingUseIndexPath() throws Exception {
		Files.createSymbolicLink(temp.resolve(CacheUseIndex.PENDING), temp.resolve("missing"));

		assertThrows(IOException.class, () -> CacheUsage.committedBytes(temp));
	}

	@Test
	void rejectsAUseIndexReachedThroughASymlinkedCacheAncestor() throws Exception {
		write(temp.resolve("real/cache").resolve(CacheUseIndex.FILE), "index");
		Path link = Files.createSymbolicLink(temp.resolve("linked"), temp.resolve("real"));

		assertThrows(IOException.class, () -> CacheUsage.committedBytes(link.resolve("cache")));
	}

	private static void write(Path path, String content) throws Exception {
		Files.createDirectories(path.getParent());
		Files.writeString(path, content);
	}

	@Test
	void countsACompatibilityRecordTwoLevelsDown() throws Exception {
		Path cache = temp.resolve("cache");
		Path world = cache.resolve("server-id").resolve("world-id");
		Files.createDirectories(world);
		Files.write(world.resolve(CachePublisher.RECORD), new byte[7]);
		Files.write(world.resolve(CachePublisher.RECORD_PENDING), new byte[3]);

		assertEquals(10, CacheUsage.committedBytes(cache),
			"both the record and an interrupted publication of it are charged to the ledger");
	}

	@Test
	void aRecordOneLevelDownIsNotAWorldDirectory() throws Exception {
		Path cache = temp.resolve("cache");
		Files.createDirectories(cache.resolve("world-id"));
		Files.write(cache.resolve("world-id").resolve(CachePublisher.RECORD), new byte[7]);

		assertEquals(0, CacheUsage.committedBytes(cache),
			"only a world directory two levels down carries a compatibility record");
	}

}
