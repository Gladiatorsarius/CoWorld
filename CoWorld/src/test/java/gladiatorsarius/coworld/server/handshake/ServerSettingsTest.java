package gladiatorsarius.coworld.server.handshake;

import gladiatorsarius.coworld.common.protocol.CarriedServerSettings;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Properties;

import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.DIFFICULTY;
import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.HARDCORE;
import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.MAX_CHAINED_NEIGHBOR_UPDATES;
import static gladiatorsarius.coworld.common.protocol.CarriedServerSettings.MAX_TICK_TIME;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ServerSettingsTest {
	@Test
	void carriesTheFourGameplaySettingsAndNothingElse() {
		Properties file = new Properties();
		file.setProperty("difficulty", "hard");
		file.setProperty("hardcore", "true");
		file.setProperty("max-chained-neighbor-updates", "500");
		file.setProperty("max-tick-time", "-1");
		// A real file has these; not one of them may travel.
		file.setProperty("rcon.password", "hunter2");
		file.setProperty("server-port", "25565");
		file.setProperty("server-ip", "10.0.0.5");
		file.setProperty("motd", "A Real Server");
		file.setProperty("level-seed", "12345");
		file.setProperty("pause-when-empty-seconds", "60");
		file.setProperty("online-mode", "true");

		Map<String, String> carried = ServerSettings.carried(new DedicatedServerProperties(file), file, java.util.List.of());

		assertEquals(Map.of(DIFFICULTY, "hard", HARDCORE, "true", MAX_CHAINED_NEIGHBOR_UPDATES, "500",
			MAX_TICK_TIME, "-1"), carried);
		assertEquals(CarriedServerSettings.GAMEPLAY_KEYS, java.util.List.copyOf(carried.keySet()));
		assertFalse(carried.containsValue("hunter2"));
		assertFalse(carried.containsValue("25565"));
		assertFalse(carried.containsValue("10.0.0.5"));
		assertFalse(carried.containsValue("60"));
	}

	@Test
	void carriesAnExtraValueAtTheBoundTheWireAccepts() {
		Properties file = new Properties();
		file.setProperty("spawn-monsters", "g".repeat(CarriedServerSettings.MAX_VALUE_CHARS));

		Map<String, String> carried = ServerSettings.carried(new DedicatedServerProperties(file), file,
			java.util.List.of("spawn-monsters"));

		assertEquals("g".repeat(CarriedServerSettings.MAX_VALUE_CHARS), carried.get("spawn-monsters"));
	}

	@Test
	void carriesTheExtraKeysTheConfigListsAndDropsEverySecretAmongThem() {
		Properties file = new Properties();
		file.setProperty("difficulty", "normal");
		file.setProperty("spawn-monsters", "false");
		file.setProperty("gamemode", "creative");
		file.setProperty("rcon.password", "hunter2");
		file.setProperty("server-port", "25565");
		file.setProperty("level-name", "world");
		file.setProperty("management-server-secret", "s3cret");

		Map<String, String> carried = ServerSettings.carried(new DedicatedServerProperties(file), file,
			java.util.List.of("spawn-monsters", "gamemode", "rcon.password", "server-port", "level-name",
				"management-server-secret", "absent-key"));

		assertEquals("false", carried.get("spawn-monsters"));
		assertEquals("creative", carried.get("gamemode"));
		assertFalse(carried.containsKey("rcon.password"));
		assertFalse(carried.containsKey("server-port"));
		assertFalse(carried.containsKey("level-name"), "the child derives its own level name");
		assertFalse(carried.containsKey("management-server-secret"));
		assertFalse(carried.containsKey("absent-key"));
		assertFalse(carried.containsValue("hunter2"));
		assertFalse(carried.containsValue("s3cret"));
	}

	@Test
	void dropsAnExtraKeyWhoseValueIsEmpty() {
		Properties file = new Properties();
		file.setProperty("spawn-protection", "");
		// The dedicated properties write their defaults back into the file they are built from, so the raw file the
		// carry reads is a copy taken before that.
		Properties raw = new Properties();
		raw.putAll(file);

		Map<String, String> carried = ServerSettings.carried(new DedicatedServerProperties(file), raw,
			java.util.List.of("spawn-protection"));

		assertFalse(carried.containsKey("spawn-protection"), "an empty value is not a setting to carry");
	}

	@Test
	void readsTheDefaultsOfAFileThatNamesNoneOfThem() {
		Map<String, String> carried = ServerSettings.carried(new DedicatedServerProperties(new Properties()), new Properties(), java.util.List.of());

		assertEquals(Map.of(DIFFICULTY, "easy", HARDCORE, "false", MAX_CHAINED_NEIGHBOR_UPDATES, "1000000",
			MAX_TICK_TIME, "60000"), carried);
	}
}
