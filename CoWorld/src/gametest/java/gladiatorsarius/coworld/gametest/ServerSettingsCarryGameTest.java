package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.CarriedServerSettings;
import gladiatorsarius.coworld.server.handshake.ServerSettings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.dedicated.DedicatedServer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The settings a running dedicated server actually simulates with are the ones it hands to a child.
 *
 * <p>Only the live server can answer this: the difficulty a dedicated server forces on every level comes from its own
 * properties, not from the world, so the test reads the server the game test is running inside rather than a
 * constructed one.
 */
public final class ServerSettingsCarryGameTest {
	@GameTest(maxTicks = 40)
	public void carriesTheLiveServersGameplaySettings(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		helper.assertTrue(server instanceof DedicatedServer,
			"a game test server is not a dedicated server, so it has no properties to carry");
		var properties = ((DedicatedServer) server).getProperties();

		Map<String, String> carried = ServerSettings.carried(properties, propertiesFile(server.getServerDirectory()),
			List.of());

		helper.assertTrue(properties.difficulty.get().getSerializedName().equals(
			carried.get(CarriedServerSettings.DIFFICULTY)),
			"the carried difficulty is not the one this server forces on its levels: " + carried);
		helper.assertTrue(Boolean.toString(properties.hardcore).equals(carried.get(CarriedServerSettings.HARDCORE)),
			"the carried hardcore flag is not this server's: " + carried);
		helper.assertTrue(Integer.toString(properties.maxChainedNeighborUpdates)
			.equals(carried.get(CarriedServerSettings.MAX_CHAINED_NEIGHBOR_UPDATES)),
			"the carried neighbor-update chain cap is not this server's: " + carried);
		helper.assertTrue(Long.toString(properties.maxTickTime).equals(carried.get(CarriedServerSettings.MAX_TICK_TIME)),
			"the carried watchdog limit is not this server's: " + carried);
		helper.assertTrue(carried.size() == CarriedServerSettings.GAMEPLAY_KEYS.size(),
			"a server with no extra keys carried more than the gameplay settings: " + carried);
	}

	@GameTest(maxTicks = 40)
	public void neverCarriesASecretOrASettingTheChildPins(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		helper.assertTrue(server instanceof DedicatedServer, "a game test server is not a dedicated server");
		var properties = ((DedicatedServer) server).getProperties();
		Properties file = propertiesFile(server.getServerDirectory());

		// Every one of these is either a secret, a listener setting or one the child derives itself.
		Map<String, String> carried = ServerSettings.carried(properties, file, List.of(
			"rcon.password", "rcon.port", "enable-rcon", "query.port", "server-ip", "server-port", "online-mode",
			"level-name", "pause-when-empty-seconds", "management-server-secret", "resource-pack-sha1"));

		for (String key : List.of("rcon.password", "rcon.port", "enable-rcon", "query.port", "server-ip",
				"server-port", "online-mode", "level-name", "pause-when-empty-seconds", "management-server-secret",
				"resource-pack-sha1")) {
			helper.assertTrue(!carried.containsKey(key), "a listed " + key + " was carried to the child: " + carried);
		}
		helper.assertTrue(CarriedServerSettings.GAMEPLAY_KEYS.stream().allMatch(carried::containsKey),
			"the gameplay settings stopped travelling when a denied key was listed: " + carried);
	}

	@GameTest(maxTicks = 40)
	public void carriesAnExtraKeyTheServerFileHolds(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		helper.assertTrue(server instanceof DedicatedServer, "a game test server is not a dedicated server");
		var properties = ((DedicatedServer) server).getProperties();
		Properties file = propertiesFile(server.getServerDirectory());
		String value = file.getProperty("spawn-protection");
		helper.assertTrue(value != null && !value.isEmpty(),
			"this server's own file holds no spawn-protection to carry, so the extra-key path cannot be shown here");

		Map<String, String> carried = ServerSettings.carried(properties, file, List.of("spawn-protection"));

		helper.assertTrue(value.equals(carried.get("spawn-protection")),
			"a configured extra key was not carried with this server's own value: " + carried);
	}

	/** The server's own {@code server.properties}, or an empty set when this server has none on disk. */
	private static Properties propertiesFile(Path serverDirectory) {
		Properties properties = new Properties();
		Path file = serverDirectory.resolve("server.properties");
		if (!Files.isRegularFile(file)) return properties;
		try (InputStream in = Files.newInputStream(file)) {
			properties.load(in);
		} catch (IOException | RuntimeException unreadable) {
			return new Properties();
		}
		return properties;
	}
}
