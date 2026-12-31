package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.ManifestBuilder;
import gladiatorsarius.coworld.common.sync.SyncFailure;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.WorldManifest;
import gladiatorsarius.coworld.common.sync.WorldManifestWire;
import gladiatorsarius.coworld.common.sync.WorldRoots;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

/**
 * Builds the world manifest of this server's own save for one session.
 *
 * <p>The identity is the one the execution manifest already uses ({@link IdentityStore} over the server directory and
 * the world save root), so a client sees the same server and world UUIDs in both. The files are the five world roots
 * of the syncing order, captured by {@link ManifestBuilder#buildWorld}, which reads the selection twice and refuses a
 * revision that moved between the reads.
 */
public final class WorldManifestSource {
	private WorldManifestSource() {
	}

	/**
	 * One session's world manifest, as it goes on the wire and as the server keeps it: the wire form is what the client
	 * receives, and the captured form is what the transfer plans its parts from, so the two never have to be rebuilt
	 * from each other.
	 */
	public record Captured(WorldManifest manifest, SyncPackets.WorldManifest wire) {
	}

	public static SyncPackets.WorldManifest build(MinecraftServer server, UUID sessionId) throws IOException, SyncFailure {
		return capture(server, sessionId).wire();
	}

	public static Captured capture(MinecraftServer server, UUID sessionId) throws IOException, SyncFailure {
		Objects.requireNonNull(server, "server");
		Objects.requireNonNull(sessionId, "session id");
		// The server's own storage can hand back a relative path - a game test server does, and so does a dedicated
		// server started with a relative level name - and a world root selection is only meaningful absolute, because
		// every path in the manifest is resolved against it.
		Path save = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
		// The same identity the admission uses, not one read again here: a manifest that minted its own made the world
		// it handed a client look like another world to the admission that admitted it.
		SyncIdentity identity = IdentityStore.shared(server.getServerDirectory().toAbsolutePath().normalize(), save);
		WorldManifest captured = new ManifestBuilder().buildWorld(WorldRoots.forSave(save));
		return new Captured(captured, WorldManifestWire.forSession(captured, sessionId, identity.serverId(),
			identity.worldId(), generation(save)));
	}

	/**
	 * The save state this manifest was taken from: the level file's own last write, in milliseconds.
	 *
	 * <p>26.3 has no last-played accessor on its level data, only the static writer that stamps the tag, so the file's
	 * timestamp is the closest thing the running server holds. It moves exactly when the save is written, which is
	 * what "a different save state" means here; the entries' hashes are what make a moved file a new revision.
	 */
	static long generation(Path save) throws IOException {
		return Files.getLastModifiedTime(save.resolve("level.dat")).toMillis();
	}
}
