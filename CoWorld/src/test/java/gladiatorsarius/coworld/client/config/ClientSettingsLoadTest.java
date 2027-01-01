package gladiatorsarius.coworld.client.config;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reading the client config from a directory: a file it has, one it cannot parse, and none at all.
 *
 * <p>The three outcomes are what a player meets on first launch and after a hand-edited file breaks, and each one
 * logs a different line. These pass the directory in, which is the seam the loader call moved out of.
 */
class ClientSettingsLoadTest {
	@TempDir Path configDirectory;

	@AfterEach
	void restoreTheSharedSwitch() {
		CoWorldLog.configure("normal");
	}

	@Test
	void writesTheDefaultsWhenThereIsNoFile() throws Exception {
		ClientSettings settings = ClientSettings.load(configDirectory, 10);

		Path file = configDirectory.resolve("coworld-client.properties");
		assertTrue(Files.isRegularFile(file), "a first launch leaves a config file behind");
		assertTrue(settings.offloading());
		assertEquals(CoWorldDefaults.DISK_ALLOWANCE_BYTES, settings.diskAllowance());
		assertEquals(10, settings.simulationDistance());
		assertFalse(CoWorldLog.isDebugEnabled());
	}

	@Test
	void aFileItCannotParseFailsClosedAndSaysSo() throws Exception {
		Files.writeString(configDirectory.resolve("coworld-client.properties"), "offloading=\\uZZZZ");

		try (CapturedLog capture = CapturedLog.attach("CoWorldClient")) {
			ClientSettings settings = ClientSettings.load(configDirectory, 10);

			assertFalse(settings.offloading(), "a broken config turns offloading off rather than guessing");
			assertEquals(0L, settings.diskAllowance());
			assertEquals(1, capture.lines().size(), "one line: " + capture.lines());
			assertEquals("WARN", capture.lines().getFirst().level());
		}
	}

	@Test
	void aFileItCanWriteSaysNothing() throws Exception {
		Files.writeString(configDirectory.resolve("coworld-client.properties"), "offloading=false\n");

		try (CapturedLog capture = CapturedLog.attach("CoWorldClient")) {
			ClientSettings settings = ClientSettings.load(configDirectory, 10);

			assertFalse(settings.offloading());
			assertEquals(List.of(), capture.lines());
		}
	}

	@Test
	void aConfigDirectoryItCannotCreateIsReportedAndTheDefaultsStand() throws Exception {
		Path notADirectory = configDirectory.resolve("blocked");
		Files.writeString(notADirectory, "not a directory");

		try (CapturedLog capture = CapturedLog.attach("CoWorldClient")) {
			ClientSettings settings = ClientSettings.load(notADirectory, 10);

			assertTrue(settings.offloading());
			assertEquals(1, capture.lines().size(), "one line: " + capture.lines());
			assertEquals("WARN", capture.lines().getFirst().level());
			assertTrue(capture.lines().getFirst().message().startsWith("[config] could not write CoWorld client config "));
		}
	}

	@Test
	void theFileDecidesTheLogLevel() throws Exception {
		Files.writeString(configDirectory.resolve("coworld-client.properties"), "log_level=debug\n");

		ClientSettings.load(configDirectory, 10);

		assertTrue(CoWorldLog.isDebugEnabled());
	}
}
