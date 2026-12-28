package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerSyncRootsTest {
	@TempDir Path serverDirectory;

	@Test
	void oneRootIsReadWithoutTheOthersExisting() throws Exception {
		Files.createDirectory(serverDirectory.resolve("mods"));

		var mods = ServerSyncCoordinator.executionRoot(serverDirectory, ExecutionRoot.MODS);

		assertEquals(ExecutionRoot.MODS, mods.rootKind());
		assertEquals(serverDirectory.toAbsolutePath().normalize().resolve("mods"), mods.base(),
			"a server with mods and no launcher-side versions directory still has its mods root");
	}

	@Test
	void aRootThatIsNotThereIsRefused() {
		assertThrows(SyncFailure.class,
			() -> ServerSyncCoordinator.executionRoot(serverDirectory, ExecutionRoot.VERSIONS));
	}

	@Test
	void everyMissingRootIsNamed() throws Exception {
		Files.createDirectory(serverDirectory.resolve("mods"));

		assertEquals(java.util.List.of("config", "versions", "libraries"),
			ServerSyncCoordinator.missingRoots(serverDirectory),
			"a server is told every root it does not have, not just the first one it needed");

		Files.createDirectory(serverDirectory.resolve("config"));
		Files.createDirectory(serverDirectory.resolve("versions"));
		Files.createDirectory(serverDirectory.resolve("libraries"));
		assertTrue(ServerSyncCoordinator.missingRoots(serverDirectory).isEmpty());
	}

	@Test
	void anUnknownRootKindIsRefused() {
		assertThrows(SyncFailure.class, () -> ServerSyncCoordinator.executionRoot(serverDirectory, 99));
	}
}
