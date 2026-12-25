package gladiatorsarius.coworld.server.sync;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import gladiatorsarius.coworld.common.sync.ExecutionRoot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ServerSyncCoordinatorTest {
	@Test
	void selectsAbsoluteRootsWhenTheDedicatedInstallPathIsRelative(@TempDir Path install) throws Exception {
		Path mods = Files.createDirectory(install.resolve("mods"));
		Path config = Files.createDirectory(install.resolve("config"));
		Path versions = Files.createDirectory(install.resolve("versions"));
		Path libraries = Files.createDirectory(install.resolve("libraries"));
		Path relative = Path.of("").toAbsolutePath().relativize(install);

		assertEquals(List.of(new ExecutionRoot(ExecutionRoot.MODS, mods),
			new ExecutionRoot(ExecutionRoot.CONFIG, config),
			new ExecutionRoot(ExecutionRoot.VERSIONS, versions),
			new ExecutionRoot(ExecutionRoot.LIBRARIES, libraries)),
			ServerSyncCoordinator.executionRoots(relative));
	}
}
