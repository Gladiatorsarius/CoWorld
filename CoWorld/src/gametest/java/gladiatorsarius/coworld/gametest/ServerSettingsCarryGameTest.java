package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.protocol.CarriedServerSettings;
import gladiatorsarius.coworld.server.handshake.ServerSettings;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.dedicated.DedicatedServerProperties;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The settings a dedicated server's own {@code server.properties} states are the ones it hands to a child.
 *
 * <p>The game test server is not a dedicated server, so it has no live properties to read. What it does have is a
 * directory to work in, so each case writes a properties file of its own there - never the real server's - and drives
 * the carry from it, which is the same code path a dedicated server's start takes.
 */
public final class ServerSettingsCarryGameTest {
	/** A name no dedicated server uses, so the file this test writes can never be mistaken for the real one. */
	private static final String TEST_FILE = "coworld-gametest-server.properties";

	@GameTest(maxTicks = 40)
	public void carriesTheGameplaySettingsTheFileStates(GameTestHelper helper) throws IOException {
		Properties file = new Properties();
		file.setProperty("difficulty", "hard");
		file.setProperty("hardcore", "true");
		file.setProperty("max-chained-neighbor-updates", "500");
		file.setProperty("max-tick-time", "-1");
		Map<String, String> carried = carry(helper, file, List.of());

		helper.assertTrue("hard".equals(carried.get(CarriedServerSettings.DIFFICULTY)),
			"the difficulty the file states is not the one carried: " + carried);
		helper.assertTrue("true".equals(carried.get(CarriedServerSettings.HARDCORE)),
			"the hardcore flag the file states is not the one carried: " + carried);
		helper.assertTrue("500".equals(carried.get(CarriedServerSettings.MAX_CHAINED_NEIGHBOR_UPDATES)),
			"the neighbor-update chain cap the file states is not the one carried: " + carried);
		helper.assertTrue("-1".equals(carried.get(CarriedServerSettings.MAX_TICK_TIME)),
			"the watchdog limit the file states is not the one carried: " + carried);
		helper.assertTrue(carried.size() == CarriedServerSettings.GAMEPLAY_KEYS.size(),
			"a file with no extra keys listed carried more than the gameplay settings: " + carried);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void neverCarriesASecretOrASettingTheChildPins(GameTestHelper helper) throws IOException {
		Properties file = new Properties();
		file.setProperty("difficulty", "normal");
		file.setProperty("rcon.password", "hunter2");
		file.setProperty("rcon.port", "25575");
		file.setProperty("enable-rcon", "true");
		file.setProperty("query.port", "25565");
		file.setProperty("server-ip", "10.0.0.5");
		file.setProperty("server-port", "25565");
		file.setProperty("online-mode", "true");
		file.setProperty("level-name", "world");
		file.setProperty("pause-when-empty-seconds", "60");
		file.setProperty("management-server-secret", "s3cret");
		file.setProperty("resource-pack-sha1", "abc");

		Map<String, String> carried = carry(helper, file, List.of("rcon.password", "rcon.port", "enable-rcon",
			"query.port", "server-ip", "server-port", "online-mode", "level-name", "pause-when-empty-seconds",
			"management-server-secret", "resource-pack-sha1"));

		for (String key : List.of("rcon.password", "rcon.port", "enable-rcon", "query.port", "server-ip",
				"server-port", "online-mode", "level-name", "pause-when-empty-seconds", "management-server-secret",
				"resource-pack-sha1")) {
			helper.assertTrue(!carried.containsKey(key), "a listed " + key + " was carried to the child: " + carried);
		}
		helper.assertTrue(CarriedServerSettings.GAMEPLAY_KEYS.stream().allMatch(carried::containsKey),
			"the gameplay settings stopped travelling when a denied key was listed: " + carried);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void carriesAnExtraKeyTheFileHolds(GameTestHelper helper) throws IOException {
		Properties file = new Properties();
		file.setProperty("difficulty", "normal");
		file.setProperty("spawn-protection", "3");
		file.setProperty("gamemode", "creative");

		Map<String, String> carried = carry(helper, file, List.of("spawn-protection", "gamemode", "absent-key"));

		helper.assertTrue("3".equals(carried.get("spawn-protection")),
			"a configured extra key was not carried with the file's own value: " + carried);
		helper.assertTrue("creative".equals(carried.get("gamemode")),
			"a second configured extra key was not carried: " + carried);
		helper.assertTrue(!carried.containsKey("absent-key"),
			"a key the file does not hold was carried: " + carried);
		helper.succeed();
	}

	/** Writes this test's own properties file beside the world, drives the carry from it, and removes it again. */
	private static Map<String, String> carry(GameTestHelper helper, Properties file, List<String> extraKeys)
		throws IOException {
		Path directory = helper.getLevel().getServer().getServerDirectory();
		Path written = directory.resolve(TEST_FILE);
		try {
			try (OutputStream out = Files.newOutputStream(written)) {
				file.store(out, "CoWorld game test; never a dedicated server's own file");
			}
			Properties reloaded = new Properties();
			try (InputStream in = Files.newInputStream(written)) {
				reloaded.load(in);
			}
			return ServerSettings.carried(new DedicatedServerProperties(reloaded), reloaded, extraKeys);
		} finally {
			Files.deleteIfExists(written);
		}
	}
}
