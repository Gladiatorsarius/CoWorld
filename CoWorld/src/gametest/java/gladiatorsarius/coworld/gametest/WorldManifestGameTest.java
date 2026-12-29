package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.SyncPackets;
import gladiatorsarius.coworld.server.sync.WorldManifestSource;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;

import java.util.UUID;

/**
 * The world manifest a child is staged from, built from the save the game test server is running.
 *
 * <p>Only the live server can answer this: the manifest is a capture of its own save directory, which a unit test
 * would have to fake entirely.
 */
public final class WorldManifestGameTest {
	@GameTest(maxTicks = 40)
	public void namesTheServersOwnSaveAndNoRegionFile(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		SyncPackets.WorldManifest manifest;
		try {
			manifest = WorldManifestSource.build(server, UUID.randomUUID());
		} catch (Exception refused) {
			throw new IllegalStateException("the world manifest could not be built: " + refused, refused);
		}

		helper.assertTrue(!manifest.manifest().isEmpty(), "the world manifest carries no entry");
		helper.assertTrue(manifest.manifest().stream().anyMatch(entry ->
				entry.rootKind() == SyncPackets.WorldManifest.WORLD_ROOT_WORLD && entry.path().equals("level.dat")),
			"the world manifest does not name the level file: " + manifest.manifest());
		helper.assertTrue(manifest.manifest().stream().noneMatch(entry ->
				entry.path().startsWith("region/") || entry.path().contains("/region/")),
			"the world manifest carries region files, which travel as snapshots: " + manifest.manifest());
		helper.assertTrue(manifest.generation() > 0, "the world manifest names no save state");
		helper.assertTrue(manifest.revisionId().length == SyncPackets.HASH_BYTES,
			"the world manifest has no revision id");
		helper.succeed();
	}
}
