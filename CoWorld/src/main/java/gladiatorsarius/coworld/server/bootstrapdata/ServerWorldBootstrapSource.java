package gladiatorsarius.coworld.server.bootstrapdata;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import gladiatorsarius.coworld.common.bootstrapdata.WorldBootstrapBundle;
import gladiatorsarius.coworld.common.sync.IdentityStore;
import gladiatorsarius.coworld.common.sync.SyncIdentity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Uses the world root and persisted identities selected by server sync, without changing them. */
public final class ServerWorldBootstrapSource {
	private final Path world;
	private final IdentityStore identities;
	private final Set<String> dimensions;

	private ServerWorldBootstrapSource(MinecraftServer server) {
		world = server.getWorldPath(LevelResource.ROOT);
		identities = new IdentityStore(server.getServerDirectory(), world);
		dimensions = server.levelKeys().stream().map(key -> key.identifier().toString())
			.collect(Collectors.toUnmodifiableSet());
	}

	/** Bind the live dimension IDs on the server thread, for the same generation used by capture. */
	public static ServerWorldBootstrapSource select(MinecraftServer server) {
		if (!server.isSameThread()) throw new IllegalStateException("select world bootstrap source on the server thread");
		return new ServerWorldBootstrapSource(server);
	}

	/**
	 * Call from a file worker only with a save boundary that covers the selected files, including
	 * datapacks, and invalidates if the selected dimensions change. This neither saves/flushes the
	 * running game nor pretends its current tick is saved.
	 */
	public WorldBootstrapBundle capture(SyncIdentity acceptedIdentity, WorldBootstrapBundle.SaveBoundary boundary,
		Path bundleRoot, long allowanceBytes) throws IOException {
		return WorldBootstrapBundle.capture(world, acceptedIdentity, () -> {
			long generation = boundary.generation();
			if (generation >= 0 && (!matches(identities.installRecord(), acceptedIdentity.serverId())
				|| !matches(identities.worldRecord(), acceptedIdentity.worldId()))) {
				throw new IOException("persisted world bootstrap source identity differs from the accepted identity");
			}
			return generation;
		}, dimensions, bundleRoot, allowanceBytes);
	}

	private static boolean matches(Path record, UUID uuid) throws IOException {
		if (!Files.isRegularFile(record, LinkOption.NOFOLLOW_LINKS)) return false;
		try (var input = Files.newInputStream(record, LinkOption.NOFOLLOW_LINKS)) {
			return uuid.toString().equalsIgnoreCase(new String(input.readNBytes(64), StandardCharsets.UTF_8).trim())
				&& input.read() == -1;
		}
	}
}
