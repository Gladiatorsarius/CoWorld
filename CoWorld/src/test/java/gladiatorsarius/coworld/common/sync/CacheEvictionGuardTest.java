package gladiatorsarius.coworld.common.sync;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.FIRST;
import static gladiatorsarius.coworld.common.sync.CacheUseIndexTest.SECOND;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CacheEvictionGuardTest {
	private static final CacheEvictionGuard.Operation UNEXPECTED = world -> {
		throw new AssertionError("unadmitted eviction operation");
	};

	private static final long TEST_CAPACITY = 512;
	private final SyncAllowance allowance = new SyncAllowance(TEST_CAPACITY);

	@TempDir Path temp;
	private Path root;
	private CacheUseIndex uses;
	private CachePins pins;
	private CacheEvictionGuard guard;

	@BeforeEach
	void setUp() throws IOException, SyncFailure {
		root = Files.createDirectory(temp.toRealPath().resolve("cache"));
		uses = new CacheUseIndex(root);
		uses.initialize(allowance);
		pins = new CachePins();
		guard = new CacheEvictionGuard(root, uses, pins);
	}

	@Test
	void suppliesTheSelectedDirectoryHandleUnderBothExclusions() throws IOException {
		Path marker = Files.createDirectories(uses.directory(FIRST)).resolve("marker");
		Files.writeString(marker, "test");

		try (var candidate = guard.selectOldest().orElseThrow()) {
			assertTrue(guard.runIfCurrent(candidate, world -> {
				assertTrue(Thread.holdsLock(uses));
				assertTrue(Thread.holdsLock(pins));
				var attributes = world.getFileAttributeView(marker.getFileName(), BasicFileAttributeView.class,
					LinkOption.NOFOLLOW_LINKS).readAttributes();
				assertEquals(Files.readAttributes(marker, BasicFileAttributes.class).fileKey(), attributes.fileKey());
			}));
		}
	}

	@Test
	void refusesACandidateAnotherGuardSelected() throws IOException, SyncFailure {
		Files.createDirectories(uses.directory(FIRST));
		CacheEvictionGuard other = new CacheEvictionGuard(root, uses, pins);

		try (var candidate = guard.selectOldest().orElseThrow()) {
			assertFalse(other.runIfCurrent(candidate, UNEXPECTED),
				"a candidate belongs to the guard that selected it");
		}
	}

	@Test
	void refusesAPinAcquiredAfterSelection() throws IOException {
		Files.createDirectories(uses.directory(FIRST));
		Files.createDirectories(uses.directory(SECOND));

		try (var candidate = guard.selectOldest().orElseThrow();
			 var pin = pins.acquire(uses.directory(FIRST))) {
			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesACandidateThatIsNoLongerOldestAfterUse() throws IOException, SyncFailure {
		Files.createDirectories(uses.directory(FIRST));
		Files.createDirectories(uses.directory(SECOND));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			uses.recordUse(FIRST, allowance);

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesACandidateThatIsNoLongerOldestAfterInventoryChanges() throws IOException {
		Files.createDirectories(uses.directory(SECOND));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Files.createDirectories(uses.directory(FIRST));

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesAReplacementDirectoryAtTheSelectedName() throws IOException {
		Path world = Files.createDirectories(uses.directory(FIRST));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Files.move(world, world.resolveSibling("old"));
			Files.createDirectory(world);

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesTheSameWorldUnderAReplacedServerDirectory() throws IOException {
		Path world = Files.createDirectories(uses.directory(FIRST));
		Path server = world.getParent();

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Path oldServer = Files.move(server, server.resolveSibling("old"));
			Files.createDirectory(server);
			Files.move(oldServer.resolve(world.getFileName()), world);

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesAVanishedWorldDirectory() throws IOException {
		Path world = Files.createDirectories(uses.directory(FIRST));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Files.move(world, temp.resolve("vanished"));

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void treatsADirectoryNameThatVanishedAfterOpeningAsStale() throws IOException {
		Path world = Files.createDirectories(uses.directory(FIRST));
		Path server = world.getParent();
		Object worldKey = Files.readAttributes(world, BasicFileAttributes.class).fileKey();

		try (var rootHandle = CacheEvictionInventory.openRoot(root);
			 var serverHandle = rootHandle.newDirectoryStream(server.getFileName(), LinkOption.NOFOLLOW_LINKS)) {
			Files.move(world, temp.resolve("vanished"));

			assertFalse(CacheEvictionGuard.stillNamed(serverHandle, world.getFileName(), worldKey));
		}
	}

	@Test
	void failsClosedWhenTheSelectedNameIsNoLongerADirectory() throws IOException {
		Path world = Files.createDirectories(uses.directory(FIRST));
		Path server = world.getParent();
		Object worldKey = Files.readAttributes(world, BasicFileAttributes.class).fileKey();

		try (var rootHandle = CacheEvictionInventory.openRoot(root);
			 var serverHandle = rootHandle.newDirectoryStream(server.getFileName(), LinkOption.NOFOLLOW_LINKS)) {
			Files.move(world, temp.resolve("moved"));
			Files.createFile(world);

			assertThrows(IOException.class,
				() -> CacheEvictionGuard.stillNamed(serverHandle, world.getFileName(), worldKey));
		}
	}

	@Test
	void refusesASymlinkAtTheSelectedWorldName() throws IOException {
		Path world = Files.createDirectories(uses.directory(FIRST));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Path moved = Files.move(world, world.resolveSibling("old"));
			Files.createSymbolicLink(world, moved);

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesTheSameServerAndWorldUnderAReplacedRoot() throws IOException {
		Path server = Files.createDirectories(uses.directory(FIRST)).getParent();

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Path oldRoot = Files.move(root, root.resolveSibling("old"));
			Files.createDirectory(root);
			Files.move(oldRoot.resolve(server.getFileName()), server);
			Files.copy(oldRoot.resolve(CacheUseIndex.FILE), root.resolve(CacheUseIndex.FILE));

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesTheOriginalRootRedirectedThroughASymlink() throws IOException {
		Files.createDirectories(uses.directory(FIRST));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Path moved = Files.move(root, root.resolveSibling("moved"));
			Files.createSymbolicLink(root, moved);

			assertThrows(IOException.class, () -> guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void cannotAdmitAProviderWithoutSecureDirectoryStreams() throws IOException {
		try (var zip = FileSystems.newFileSystem(temp.resolve("cache.zip"), Map.of("create", "true"))) {
			Path zipRoot = Files.createDirectory(zip.getPath("/cache"));
			var zipUses = new CacheUseIndex(zipRoot);
			Files.createDirectories(zipUses.directory(FIRST));
			var zipGuard = new CacheEvictionGuard(zipRoot, zipUses, pins);

			assertThrows(IOException.class, () -> zipGuard.selectOldest());
		}
	}

	@Test
	void refusesRankingWithAnIndexForADifferentRoot() throws IOException, SyncFailure {
		Files.createDirectories(uses.directory(FIRST));
		var unrelatedIndex = new CacheUseIndex(Files.createDirectory(temp.toRealPath().resolve("other")));
		unrelatedIndex.initialize(new SyncAllowance(TEST_CAPACITY));
		var mismatched = new CacheEvictionGuard(root, unrelatedIndex, pins);

		assertThrows(IOException.class, () -> mismatched.selectOldest());
	}

	@Test
	void ranksUsingTheIndexInTheSameHeldRootAsTheInventory() throws IOException, SyncFailure {
		Files.createDirectories(uses.directory(FIRST));
		Files.createDirectories(uses.directory(SECOND));
		Path other = Files.createDirectory(temp.toRealPath().resolve("other"));
		var otherUses = new CacheUseIndex(other);
		var otherAllowance = new SyncAllowance(TEST_CAPACITY);
		otherUses.initialize(otherAllowance);
		otherUses.recordUse(FIRST, otherAllowance);
		var order = new CacheEvictionOrder(uses, pins);

		try (var opened = CacheEvictionInventory.openRoot(root)) {
			Files.move(root, root.resolveSibling("old"));
			Files.move(other, root);

			assertEquals(List.of(FIRST, SECOND), order.candidates(CacheEvictionInventory.read(opened), opened));
		}
	}

	@Test
	void checksUnresolvedPublicationInTheHeldRoot() throws IOException, SyncFailure {
		Files.createDirectories(uses.directory(FIRST));
		Files.createFile(root.resolve(CacheUseIndex.PENDING));
		Path other = Files.createDirectory(temp.toRealPath().resolve("other"));
		new CacheUseIndex(other).initialize(new SyncAllowance(TEST_CAPACITY));
		var order = new CacheEvictionOrder(uses, pins);

		try (var opened = CacheEvictionInventory.openRoot(root)) {
			Files.move(root, root.resolveSibling("old"));
			Files.move(other, root);
			var inventory = CacheEvictionInventory.read(opened);

			assertThrows(IOException.class, () -> order.candidates(inventory, opened));
		}
	}

	@Test
	void failsClosedWhenLastUseMetadataCannotBeRead() throws IOException {
		Files.createDirectories(uses.directory(FIRST));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			Files.writeString(root.resolve(CacheUseIndex.FILE), "invalid");

			assertThrows(IOException.class, () -> guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}

	@Test
	void refusesAnAlreadyClosedCandidate() throws IOException {
		Files.createDirectories(uses.directory(FIRST));
		var candidate = guard.selectOldest().orElseThrow();
		candidate.close();

		assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
	}

	@Test
	void doesNotRetryAnOperationThatThrew() throws IOException {
		Files.createDirectories(uses.directory(FIRST));

		try (var candidate = guard.selectOldest().orElseThrow()) {
			assertThrows(IOException.class, () -> guard.runIfCurrent(candidate, world -> {
				throw new IOException("fake operation failed");
			}));

			assertFalse(guard.runIfCurrent(candidate, UNEXPECTED));
		}
	}
}
