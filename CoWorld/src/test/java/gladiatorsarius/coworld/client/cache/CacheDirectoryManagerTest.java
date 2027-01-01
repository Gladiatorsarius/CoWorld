package gladiatorsarius.coworld.client.cache;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import gladiatorsarius.coworld.common.sync.CachePins;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class CacheDirectoryManagerTest {
	private static final UUID SERVER = UUID.fromString("00000000-0000-4000-8000-000000000021");
	private static final UUID WORLD = UUID.fromString("00000000-0000-4000-8000-000000000022");

	@TempDir Path game;

	@Test
	void directoryNamesTheServerAndWorldIdentities() {
		Path root = CacheDirectoryManager.rootFor(game);

		Path directory = new CacheDirectoryManager(root).directory(new SyncIdentity(SERVER, WORLD));

		assertEquals(game.resolve(CacheDirectoryManager.CACHE_ROOT).resolve(SERVER.toString())
			.resolve(WORLD.toString()), directory);
	}

	@Test
	void rootRejectsARelativeGameDirectory() {
		assertThrows(IllegalArgumentException.class,
			() -> CacheDirectoryManager.rootFor(Path.of("relative-game-dir")));
	}

	@Test
	void rootRejectsARelativeCacheDirectory() {
		assertThrows(IllegalArgumentException.class,
			() -> new CacheDirectoryManager(Path.of(CacheDirectoryManager.CACHE_ROOT)));
	}

	@Test
	void ensureDirectoryCreatesTheRootTheServerAndTheWorld() throws Exception {
		CacheDirectoryManager manager = new CacheDirectoryManager(CacheDirectoryManager.rootFor(game));

		Path directory = manager.ensureDirectory(SERVER, WORLD);

		assertTrue(Files.isDirectory(directory));
		assertTrue(Files.isDirectory(directory.getParent()));
	}

	@Test
	void theRootIsTheOneTheManagerWasBuiltWith() {
		Path root = CacheDirectoryManager.rootFor(game);

		assertEquals(root, new CacheDirectoryManager(root).root());
	}

	@Test
	void ensureDirectoryByIdentityIsTheSameDirectoryAsByItsTwoIds() throws Exception {
		CacheDirectoryManager manager = new CacheDirectoryManager(CacheDirectoryManager.rootFor(game));

		assertEquals(manager.ensureDirectory(SERVER, WORLD),
			manager.ensureDirectory(new SyncIdentity(SERVER, WORLD)));
	}

	@Test
	void isPinnedByIdentityReportsThePinnedDirectory() {
		CacheDirectoryManager manager = new CacheDirectoryManager(CacheDirectoryManager.rootFor(game));
		var otherWorld = new SyncIdentity(SERVER, UUID.fromString("00000000-0000-4000-8000-0000000000ff"));
		manager.pin(SERVER, WORLD);

		assertTrue(manager.isPinned(new SyncIdentity(SERVER, WORLD)));
		assertFalse(manager.isPinned(otherWorld));
	}

	@Test
	void ensureDirectoryRefusesASymlinkedAncestor() throws Exception {
		Path real = Files.createDirectories(game.resolve("real"));
		Files.createSymbolicLink(game.resolve("link"), real);
		CacheDirectoryManager manager = new CacheDirectoryManager(game.resolve("link").resolve("cache"));

		SyncFailure failure = assertThrows(SyncFailure.class, () -> manager.ensureDirectory(SERVER, WORLD));

		assertTrue(failure.getMessage().contains("symbolic link"));
	}

	@Test
	void ensureDirectoryRefusesASymlinkedServerDirectory() throws Exception {
		Path root = Files.createDirectories(CacheDirectoryManager.rootFor(game));
		Files.createSymbolicLink(root.resolve(SERVER.toString()), game);
		CacheDirectoryManager manager = new CacheDirectoryManager(root);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> manager.ensureDirectory(SERVER, WORLD));

		assertTrue(failure.getMessage().contains("symbolic link"));
	}

	@Test
	void ensureDirectoryRefusesAFileWhereTheWorldDirectoryBelongs() throws Exception {
		Path root = Files.createDirectories(CacheDirectoryManager.rootFor(game));
		Path server = Files.createDirectories(root.resolve(SERVER.toString()));
		Files.write(server.resolve(WORLD.toString()), new byte[0]);
		CacheDirectoryManager manager = new CacheDirectoryManager(root);

		SyncFailure failure = assertThrows(SyncFailure.class, () -> manager.ensureDirectory(SERVER, WORLD));

		assertTrue(failure.getMessage().contains("not a directory"));
	}

	@Test
	void aPinHoldsTheDirectoryUntilEveryHolderCloses() {
		CachePins pins = new CachePins();
		CacheDirectoryManager manager = new CacheDirectoryManager(CacheDirectoryManager.rootFor(game), pins);

		CachePins.Pin first = manager.pin(SERVER, WORLD);
		CachePins.Pin second = manager.pin(new SyncIdentity(SERVER, WORLD));
		first.close();

		assertTrue(manager.isPinned(SERVER, WORLD));
		second.close();
		assertFalse(manager.isPinned(SERVER, WORLD));
	}

	@Test
	void closingAPinTwiceReleasesTheDirectoryOnce() {
		CachePins pins = new CachePins();
		CacheDirectoryManager manager = new CacheDirectoryManager(CacheDirectoryManager.rootFor(game), pins);
		CachePins.Pin held = manager.pin(SERVER, WORLD);
		CachePins.Pin other = manager.pin(SERVER, WORLD);

		held.close();
		held.close();

		assertTrue(manager.isPinned(SERVER, WORLD));
		other.close();
		assertFalse(manager.isPinned(SERVER, WORLD));
	}

	@Test
	void directoryRejectsAMissingIdentity() {
		CacheDirectoryManager manager = new CacheDirectoryManager(CacheDirectoryManager.rootFor(game));

		assertThrows(IllegalArgumentException.class, () -> manager.directory(null, WORLD));
	}

	@Test
	void ensureDirectoryRefusesASymlinkedCacheRoot() throws IOException {
		Path link = game.resolve("linked-cache");
		Files.createSymbolicLink(link, game);
		CacheDirectoryManager manager = new CacheDirectoryManager(link);

		assertThrows(SyncFailure.class, () -> manager.ensureDirectory(SERVER, WORLD));
	}
}
