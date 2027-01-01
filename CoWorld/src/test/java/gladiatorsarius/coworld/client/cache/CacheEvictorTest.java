package gladiatorsarius.coworld.client.cache;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.CachePublisher;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class CacheEvictorTest {
	private static final SyncIdentity FIRST = identity("00000000-0000-4000-8000-000000000041");
	private static final SyncIdentity SECOND = identity("00000000-0000-4000-8000-000000000042");
	private static final long ALLOWANCE = 1000;

	@TempDir Path temp;
	private Path root;
	private CachePins pins;

	@BeforeEach
	void setUp() throws IOException {
		root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		pins = new CachePins();
	}

	@Test
	void createPublishesAnIndexAndCountsItsOwnBytes() throws Exception {
		CacheEvictor evictor = CacheEvictor.create(root, ALLOWANCE, pins);

		assertEquals(Files.size(root.resolve(".use-index")), evictor.allowance().committed());
		assertEquals(ALLOWANCE, evictor.allowance().capacity());
	}

	@Test
	void openRefusesARootWithoutAUseIndex() {
		assertThrows(IOException.class, () -> CacheEvictor.open(root, ALLOWANCE, pins));
	}

	@Test
	void openRefusesARelativeRoot() {
		assertThrows(IllegalArgumentException.class,
			() -> CacheEvictor.open(Path.of("cache"), ALLOWANCE, pins));
	}

	@Test
	void aDeclaredAllowanceBelowTheStoredBytesStillOpens() throws Exception {
		CacheEvictor.create(root, ALLOWANCE, pins);
		write(FIRST, "revisions/rev/a.jar", 400);

		CacheEvictor evictor = CacheEvictor.open(root, 100, pins);

		assertEquals(400 + Files.size(root.resolve(".use-index")), evictor.allowance().committed());
		assertEquals(evictor.allowance().committed(), evictor.allowance().capacity());
	}

	@Test
	void recordUsePersistsAcrossReopen() throws Exception {
		CacheEvictor evictor = CacheEvictor.create(root, ALLOWANCE, pins);

		assertEquals(1, evictor.recordUse(FIRST));
		assertEquals(2, CacheEvictor.open(root, ALLOWANCE, pins).recordUse(SECOND));
	}

	@Test
	void makeRoomEvictsTheLeastRecentlyUsedUnpinnedCache() throws Exception {
		CacheEvictor.create(root, ALLOWANCE, pins);
		write(FIRST, "revisions/rev/a.jar", 400);
		write(SECOND, "revisions/rev/a.jar", 400);
		CacheEvictor evictor = CacheEvictor.open(root, ALLOWANCE, pins);
		evictor.recordUse(FIRST);
		evictor.recordUse(SECOND);
		evictor.recordUse(FIRST);

		CacheEvictor.Result result = evictor.makeRoom(500, Set.of());

		assertEquals(1, result.removedDirectories());
		assertTrue(Files.isDirectory(directory(FIRST)));
		assertFalse(Files.exists(directory(SECOND)));
	}

	@Test
	void makeRoomKeepsAPinnedCache() throws Exception {
		CacheEvictor.create(root, ALLOWANCE, pins);
		write(FIRST, "revisions/rev/a.jar", 400);
		write(SECOND, "revisions/rev/a.jar", 400);
		CacheEvictor evictor = CacheEvictor.open(root, ALLOWANCE, pins);

		try (var pin = evictor.pin(FIRST)) {
			CacheEvictor.Result result = evictor.makeRoom(500, Set.of());

			assertEquals(1, result.removedDirectories());
			assertTrue(Files.isDirectory(directory(FIRST)));
			assertFalse(Files.exists(directory(SECOND)));
		}
	}

	@Test
	void makeRoomSweepsAbandonedStagingAndKeepsTheActiveRevision() throws Exception {
		CacheEvictor.create(root, ALLOWANCE, pins);
		write(FIRST, ".staging/abandoned/mods/a.jar", 300);
		write(FIRST, ".staging/active/mods/a.jar", 300);
		CacheEvictor evictor = CacheEvictor.open(root, ALLOWANCE, pins);

		CacheEvictor.Result result = evictor.makeRoom(0, Set.of("active"));

		assertEquals(300, result.creditedBytes());
		assertEquals(300, result.reclaimedBytes());
		assertFalse(Files.exists(directory(FIRST).resolve(CachePublisher.STAGING).resolve("abandoned")));
		assertTrue(Files.isDirectory(directory(FIRST).resolve(CachePublisher.STAGING).resolve("active")));
	}

	@Test
	void makeRoomDoesNotSweepStagingOfAPinnedCache() throws Exception {
		CacheEvictor.create(root, ALLOWANCE, pins);
		write(FIRST, ".staging/abandoned/mods/a.jar", 300);
		CacheEvictor evictor = CacheEvictor.open(root, ALLOWANCE, pins);

		try (var pin = evictor.pin(FIRST)) {
			CacheEvictor.Result result = evictor.makeRoom(0, Set.of());

			assertEquals(0, result.reclaimedBytes());
			assertTrue(Files.isDirectory(directory(FIRST).resolve(CachePublisher.STAGING).resolve("abandoned")));
		}
	}

	@Test
	void makeRoomStopsWhenNothingIsEvictable() throws Exception {
		CacheEvictor.create(root, ALLOWANCE, pins);
		write(FIRST, "revisions/rev/a.jar", 400);
		CacheEvictor evictor = CacheEvictor.open(root, ALLOWANCE, pins);

		CacheEvictor.Result result;
		try (var pin = evictor.pin(FIRST)) {
			result = evictor.makeRoom(900, Set.of());
		}

		assertEquals(new CacheEvictor.Result(0, 0, 0), result);
		assertTrue(Files.isDirectory(directory(FIRST)));
	}

	@Test
	void aDirectoryIsNamedFromTheTwoIdentities() throws Exception {
		CacheEvictor evictor = CacheEvictor.create(root, ALLOWANCE, pins);

		assertEquals(root.resolve(FIRST.serverId().toString()).resolve(FIRST.worldId().toString()),
			evictor.directory(FIRST));
	}

	@Test
	void pinningTwiceHoldsUntilBothClose() throws Exception {
		CacheEvictor evictor = CacheEvictor.create(root, ALLOWANCE, pins);
		var first = evictor.pin(FIRST);
		var second = evictor.pin(FIRST);

		first.close();
		assertTrue(pins.isPinned(directory(FIRST)));
		second.close();
		assertFalse(pins.isPinned(directory(FIRST)));
	}

	private Path directory(SyncIdentity identity) {
		return root.resolve(identity.serverId().toString()).resolve(identity.worldId().toString());
	}

	private void write(SyncIdentity identity, String path, int bytes) throws IOException {
		Path file = directory(identity).resolve(path);
		Files.createDirectories(file.getParent());
		Files.write(file, new byte[bytes]);
	}

	@Test
	void rootIsTheOneTheEvictorWasBuiltWith() throws Exception {
		CacheEvictor evictor = CacheEvictor.create(root, ALLOWANCE, pins);

		assertEquals(root, evictor.root());
	}

	@Test
	void aZeroAllowanceIsNotANegativeOne() {
		SyncFailure stored = assertThrows(SyncFailure.class, () -> CacheEvictor.create(root, 0, pins));
		assertFalse(stored.getMessage().contains("negative"));
		assertThrows(IllegalArgumentException.class, () -> CacheEvictor.create(root, -1, pins));
	}

	private static SyncIdentity identity(String value) {
		return new SyncIdentity(UUID.fromString(value), UUID.fromString("00000000-0000-4000-8000-0000000000ff"));
	}
}
