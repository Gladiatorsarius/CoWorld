package gladiatorsarius.coworld.client.config;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bounds and the fallbacks of the client settings, at the value on each side of them.
 *
 * <p>Every one of these is a documented default that a malformed or out-of-range file must fall back to rather than
 * guess, and the boundary is where "malformed" starts. A check that moved by one would silently accept a heap the
 * child cannot start with, or a disk allowance of minus one byte.
 */
class ClientSettingsBoundsTest {
	@TempDir Path configDirectory;

	@AfterEach
	void restoreTheSharedSwitch() {
		CoWorldLog.configure("normal");
	}

	@Test
	void theSmallestHeapIsAcceptedAndOneBelowItIsNot() {
		assertEquals(CoWorldDefaults.SUBSERVER_MIN_HEAP_MB,
			ClientSettings.fromProperties(heap(CoWorldDefaults.SUBSERVER_MIN_HEAP_MB), 10).subserverMaxHeapMb());
		assertEquals(CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(heap(CoWorldDefaults.SUBSERVER_MIN_HEAP_MB - 1), 10).subserverMaxHeapMb());
	}

	@Test
	void theLargestHeapIsAcceptedAndOneAboveItIsNot() {
		assertEquals(CoWorldDefaults.SUBSERVER_MAX_HEAP_MB,
			ClientSettings.fromProperties(heap(CoWorldDefaults.SUBSERVER_MAX_HEAP_MB), 10).subserverMaxHeapMb());
		assertEquals(CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(heap(CoWorldDefaults.SUBSERVER_MAX_HEAP_MB + 1), 10).subserverMaxHeapMb());
	}

	@Test
	void aMalformedHeapKeepsTheDefault() {
		assertEquals(CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(heap(Integer.MIN_VALUE), 10).subserverMaxHeapMb());
	}

	@Test
	void aNegativeAllowanceIsZeroAndZeroStaysZero() {
		assertEquals(0L, ClientSettings.fromProperties(allowance("-1"), 10).diskAllowance());
		assertEquals(0L, ClientSettings.fromProperties(allowance("0"), 10).diskAllowance());
	}

	@Test
	void aMalformedAllowanceIsZero() {
		assertEquals(0L, ClientSettings.fromProperties(allowance("lots"), 10).diskAllowance());
	}

	@Test
	void anOffloadingValueThatIsNeitherTrueNorFalseTurnsOffloadingOff() {
		assertFalse(ClientSettings.fromProperties(offloading("yes"), 10).offloading());
		assertTrue(ClientSettings.fromProperties(offloading("TRUE"), 10).offloading());
		assertFalse(ClientSettings.fromProperties(offloading("false"), 10).offloading());
	}

	@Test
	void aZeroAllowanceAndTheSmallestHeapAreUsable() {
		ClientSettings settings = new ClientSettings(true, 0L, 0, CoWorldDefaults.SUBSERVER_MIN_HEAP_MB);

		assertEquals(0L, settings.diskAllowance());
		assertEquals(0, settings.simulationDistance());
	}

	@Test
	void theRecordRefusesSettingsTheGameCannotUse() {
		assertThrows(IllegalArgumentException.class, () -> new ClientSettings(true, -1, 10, 1024));
		assertThrows(IllegalArgumentException.class, () -> new ClientSettings(true, 0, -1, 1024));
		assertThrows(IllegalArgumentException.class,
			() -> new ClientSettings(true, 0, 10, CoWorldDefaults.SUBSERVER_MIN_HEAP_MB - 1));
	}

	@Test
	void aBrokenFilePutsTheLogLevelBackToTheDefault() throws Exception {
		CoWorldLog.configure("debug");
		Files.writeString(configDirectory.resolve("coworld-client.properties"), "offloading=\\uZZZZ");

		ClientSettings.load(configDirectory, 10);

		assertFalse(CoWorldLog.isDebugEnabled(), "a config that could not be read does not leave debug on");
	}

	@Test
	void theDefaultsItWritesAreTheDefaultsItReadsBack() throws Exception {
		ClientSettings first = ClientSettings.load(configDirectory, 10);

		ClientSettings second = ClientSettings.load(configDirectory, 10);

		assertEquals(first, second);
		assertEquals(CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB, second.subserverMaxHeapMb());
		String written = Files.readString(configDirectory.resolve("coworld-client.properties"));
		assertTrue(written.contains("subserver_max_heap_mb="), "the file it writes is a config, not an empty file: " + written);
		assertTrue(written.contains("log_level="), "the file it writes names the log level: " + written);
	}

	private static Properties heap(int megabytes) {
		Properties properties = new Properties();
		properties.setProperty("subserver_max_heap_mb", Integer.toString(megabytes));
		return properties;
	}

	private static Properties allowance(String value) {
		Properties properties = new Properties();
		properties.setProperty("disk_allowance", value);
		return properties;
	}

	private static Properties offloading(String value) {
		Properties properties = new Properties();
		properties.setProperty("offloading", value);
		return properties;
	}
}
