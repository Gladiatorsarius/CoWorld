package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.server.config.CoWorldConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * The server config file a running dedicated server leaves behind.
 *
 * <p>{@code CoWorldServer} loads its config in its server entrypoint, before any level exists, so the file this test
 * reads is the one that server wrote and the one it will read on its next start. A unit test can only call the loader
 * with a directory it made itself; this asks the file of the server that is actually running.
 */
public final class ServerConfigFileGameTest {
	@GameTest
	public void theRunningServersConfigFileHoldsEveryKeyAndReadsBack(GameTestHelper helper) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("coworld-server.properties");
		helper.assertTrue(Files.isRegularFile(file), "the running server wrote no config file at " + file);
		Properties properties = new Properties();
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			properties.load(reader);
		} catch (IOException unreadable) {
			throw helper.assertionException("the config file the server wrote cannot be read: " + unreadable);
		}
		CoWorldConfig loaded = CoWorldConfig.load(FabricLoader.getInstance().getConfigDir());
		for (String key : new String[] {"offload_enabled", "require_coworld", "max_ping", "max_ownership_radius",
				"disconnect_grace_ticks", "min_subserver_tps", "redstone_claim_radius_chunks",
				"forward_player_input", "offload_level"}) {
			helper.assertTrue(properties.containsKey(key), "the written config file has no " + key);
		}
		helper.assertTrue(Integer.parseInt(properties.getProperty("max_ping")) == loaded.maxPing(),
			"the loaded config does not carry the file's max_ping: file=" + properties.getProperty("max_ping")
				+ " loaded=" + loaded.maxPing());
		helper.assertTrue(Boolean.parseBoolean(properties.getProperty("offload_enabled")) == loaded.offloadEnabled(),
			"the loaded config does not carry the file's offload_enabled: file="
				+ properties.getProperty("offload_enabled") + " loaded=" + loaded.offloadEnabled());
		helper.succeed();
	}
}
