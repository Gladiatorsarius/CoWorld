package gladiatorsarius.coworld.common.sync;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.SyncPackets.SyncManifest;

final class Fixtures {
	static final UUID SERVER = new UUID(0L, 1L);
	static final UUID WORLD = new UUID(0L, 2L);

	private Fixtures() {
	}

	static SelectedRoots roots(Path base) throws IOException {
		Path mods = Files.createDirectories(base.resolve("mods"));
		Path config = Files.createDirectories(base.resolve("config"));
		Path versions = Files.createDirectories(base.resolve("versions"));
		Path libraries = Files.createDirectories(base.resolve("libraries"));
		Path artifact = base.resolve("server.jar");
		Files.writeString(artifact, "artifact", StandardCharsets.UTF_8);
		return new SelectedRoots(List.of(
			new ExecutionRoot(ExecutionRoot.MODS, mods),
			new ExecutionRoot(ExecutionRoot.CONFIG, config),
			new ExecutionRoot(ExecutionRoot.VERSIONS, versions),
			new ExecutionRoot(ExecutionRoot.LIBRARIES, libraries)), artifact);
	}

	static SyncManifest manifest(ExecutionSnapshot snapshot, UUID session) {
		return new SyncManifest(session, SERVER, WORLD, "0.1.0", "26.3", 1, 1, "coworld-v1", 1,
			snapshot.artifact(), snapshot.manifest());
	}

	static void write(Path root, String path, String content) throws IOException {
		Path file = root.resolve(path);
		Files.createDirectories(file.getParent());
		Files.writeString(file, content, StandardCharsets.UTF_8);
	}
}
