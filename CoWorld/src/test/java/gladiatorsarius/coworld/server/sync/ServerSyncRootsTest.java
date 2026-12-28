package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
	void anUnknownRootKindIsRefused() {
		assertThrows(SyncFailure.class, () -> ServerSyncCoordinator.executionRoot(serverDirectory, 99));
	}
}
