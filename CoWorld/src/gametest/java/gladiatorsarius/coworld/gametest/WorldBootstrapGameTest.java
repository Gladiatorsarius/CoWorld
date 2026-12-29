package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.sync.SyncIdentity;
import gladiatorsarius.coworld.common.sync.WorldBootstrapGeneration;
import gladiatorsarius.coworld.common.sync.WorldBootstrapInstall;
import gladiatorsarius.coworld.common.sync.WorldBootstrapStaging;
import gladiatorsarius.coworld.common.sync.WorldRoot;
import gladiatorsarius.coworld.common.sync.WorldRoots;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * The world bootstrap joint against a real running server: this server's own save is captured, staged and installed
 * into a level directory a child could run, and the installed world is the server's own.
 */
public final class WorldBootstrapGameTest {
	private static final long ALLOWANCE = 512L * 1024 * 1024;

	@GameTest
	public void theRunningServersWorldIsStagedIntoALevelDirectory(GameTestHelper helper) {
		try {
			var server = helper.getLevel().getServer();
			// A save that has never been flushed has no level.dat to stage, and the staging needs an absolute path.
			server.saveEverything(true, true, true);
			Path save = server.getWorldPath(LevelResource.ROOT).toAbsolutePath();
			helper.assertTrue(Files.isRegularFile(save.resolve("level.dat")),
				"the server has no level.dat to stage at " + save);
			// A save no player has written to has neither player-data layout, and WorldRoots declines such a save;
			// the modern layout is the one a running server uses.
			if (!Files.isDirectory(save.resolve("players")) && !Files.isDirectory(save.resolve("playerdata"))) {
				Files.createDirectories(save.resolve("playerdata"));
			}
			Path store = Files.createTempDirectory("coworld-world-bootstrap");
			Path level = store.resolve("world-test");
			var roots = WorldRoots.forSave(save);
			int entries;
			long playerEntries;
			try (WorldBootstrapStaging staging = WorldBootstrapStaging.capture(roots,
					new SyncIdentity(UUID.randomUUID(), UUID.randomUUID()),
					new WorldBootstrapGeneration(roots), store, ALLOWANCE)) {
				entries = staging.manifest().entryCount();
				playerEntries = staging.manifest().entries().stream()
					.filter(entry -> entry.rootKind() == WorldRoot.PLAYERS).count();
				var installed = WorldBootstrapInstall.write(staging, level);
				helper.assertTrue(installed.entries() == entries, "every staged entry was installed");
			}
			Path installedLevel = level.resolve("level.dat");
			helper.assertTrue(Files.isRegularFile(installedLevel), "the level data was installed");
			helper.assertTrue(java.util.Arrays.equals(Files.readAllBytes(installedLevel),
				Files.readAllBytes(save.resolve("level.dat"))), "the installed level data is the server's own");
			// The install places player data at the name a server reads, whatever the client's save spells it. A game
			// test server may have no player files at all, so the check counts what this capture actually selected.
			if (playerEntries > 0) {
				Path installedPlayers = level.resolve("playerdata");
				helper.assertTrue(Files.isDirectory(installedPlayers), "player data went where a server reads it");
				// Counted the same way the staging counted the save: every file in the installed tree. A one-level list
				// would agree only with a flat player-data layout, and a save that keeps players as directories under
				// players/<uuid>/ stages several files per player, all of which are installed and all of which count.
				long installedFiles;
				try (var installed = Files.walk(installedPlayers)) {
					installedFiles = installed.filter(Files::isRegularFile).count();
				}
				helper.assertTrue(installedFiles == playerEntries,
					"every player file was installed: " + installedFiles + " written for " + playerEntries + " staged");
			}
			helper.succeed();
		} catch (Exception failure) {
			helper.fail("world bootstrap failed: " + failure);
		}
	}
}
