package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.FIRST;
import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.SECOND;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CacheEvictionInventoryTest {
	@TempDir Path temp;

	@Test
	void findsOnlyWholeWorldDirectoriesAtTheTwoCacheLevels() throws IOException, SyncFailure {
		Path root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		var allowance = new SyncAllowance(512);
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		Path world = Files.createDirectories(index.directory(FIRST));
		Files.createDirectories(world.resolve("revisions").resolve(SECOND.worldId().toString()));
		Files.createDirectories(world.resolve("staging"));
		Files.createDirectories(root.resolve("revisions").resolve(FIRST.worldId().toString()));
		Files.createDirectories(root.resolve("elsewhere").resolve(FIRST.serverId().toString())
			.resolve(SECOND.worldId().toString()));
		var otherServer = new SyncIdentity(UUID.fromString("00000000-0000-4000-8000-00000000000b"),
			SECOND.worldId());
		Files.createDirectories(index.directory(otherServer));

		assertEquals(Set.of(FIRST, otherServer), Set.copyOf(CacheEvictionInventory.read(root)));
	}

	@Test
	void ignoresNoncanonicalNamesAndFilesAtEitherLevel() throws IOException {
		Path root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		Path server = Files.createDirectory(root.resolve(FIRST.serverId().toString()));
		Files.createFile(server.resolve(FIRST.worldId().toString()));
		Files.createDirectory(server.resolve("00000000-0000-4000-8000-00000000000A"));
		Files.createDirectory(server.resolve("0-0-4000-8000-a"));
		Files.createDirectory(server.resolve("00000000-0000-1000-8000-00000000000a"));
		Files.createDirectories(root.resolve("00000000-0000-4000-8000-00000000000C")
			.resolve(SECOND.worldId().toString()));
		Files.createFile(root.resolve("00000000-0000-4000-8000-00000000000d"));

		assertEquals(List.of(), CacheEvictionInventory.read(root));
	}

	@Test
	void skipsWorldAndServerSymlinksWithoutEnteringTheirTargets() throws IOException {
		Path root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		Path external = Files.createDirectory(root.getParent().resolve("external"));
		Path externalWorld = Files.createDirectory(external.resolve(FIRST.worldId().toString()));
		Path server = Files.createDirectory(root.resolve(FIRST.serverId().toString()));
		Files.createSymbolicLink(server.resolve(FIRST.worldId().toString()), externalWorld);
		Files.createSymbolicLink(root.resolve("00000000-0000-4000-8000-00000000000b"), external);
		Files.createDirectory(server.resolve(SECOND.worldId().toString()));

		assertEquals(List.of(SECOND), CacheEvictionInventory.read(root));
	}

	@Test
	void rejectsSymlinkInCacheRootPath() throws IOException {
		Path real = Files.createDirectories(temp.toRealPath().resolve("real").resolve("cache"));
		Path alias = Files.createSymbolicLink(real.getParent().resolveSibling("alias"), real.getParent());

		assertThrows(IOException.class, () -> CacheEvictionInventory.read(alias.resolve("cache")));
	}

	@Test
	void missingRootIsAnErrorAndIsNotCreated() throws IOException {
		Path missing = temp.toRealPath().resolve("missing");

		assertThrows(IOException.class, () -> CacheEvictionInventory.read(missing));
		assertTrue(Files.notExists(missing));
	}

	@Test
	void failsClosedOnProviderWithoutSecureDirectoryStreams() throws IOException {
		Path archive = temp.resolve("cache.zip");
		try (var fileSystem = FileSystems.newFileSystem(archive, Map.of("create", "true"))) {
			Path root = fileSystem.getPath("/");
			Files.createDirectories(new CacheUseIndex(root).directory(FIRST));

			assertThrows(IOException.class, () -> CacheEvictionInventory.read(root));
		}
	}

	@Test
	void evictionOrderRanksOnlyInventoriedWorldsAndStillExcludesPins() throws IOException, SyncFailure {
		Path root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		var allowance = new SyncAllowance(512);
		var index = new CacheUseIndex(root);
		index.initialize(allowance);
		Files.createDirectories(index.directory(FIRST));
		Files.createDirectories(index.directory(SECOND));
		var historical = new SyncIdentity(SECOND.worldId(), SECOND.worldId());
		index.recordUse(historical, allowance);
		index.recordUse(FIRST, allowance);
		var pins = new CachePins();
		var order = new CacheEvictionOrder(index, pins);
		var inventory = CacheEvictionInventory.read(root);

		assertEquals(Set.of(FIRST, SECOND), Set.copyOf(inventory));
		assertEquals(List.of(SECOND, FIRST), order.candidates(inventory));
		try (var pin = pins.acquire(index.directory(SECOND))) {
			assertEquals(List.of(FIRST), order.candidates(inventory));
		}
	}
}
