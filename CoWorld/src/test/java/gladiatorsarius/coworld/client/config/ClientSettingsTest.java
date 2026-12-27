package gladiatorsarius.coworld.client.config;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSettingsTest {
	@Test
	void usesTheDocumentedHeapDefault() {
		ClientSettings settings = ClientSettings.fromProperties(new Properties(), 12);

		assertEquals(gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			settings.subserverMaxHeapMb());
	}

	@Test
	void readsTheConfiguredHeap() {
		Properties properties = new Properties();
		properties.setProperty("subserver_max_heap_mb", " 2048 ");

		assertEquals(2048, ClientSettings.fromProperties(properties, 12).subserverMaxHeapMb());
	}

	@Test
	void keepsTheDefaultForAnUnusableHeap() {
		Properties properties = new Properties();

		properties.setProperty("subserver_max_heap_mb", "255");
		assertEquals(gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(properties, 12).subserverMaxHeapMb());

		properties.setProperty("subserver_max_heap_mb", "-1");
		assertEquals(gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(properties, 12).subserverMaxHeapMb());

		properties.setProperty("subserver_max_heap_mb", "lots");
		assertEquals(gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(properties, 12).subserverMaxHeapMb());

		properties.setProperty("subserver_max_heap_mb",
			Integer.toString(gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_MAX_HEAP_MB + 1));
		assertEquals(gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB,
			ClientSettings.fromProperties(properties, 12).subserverMaxHeapMb());
	}

	@Test
	void readsOffloadingAndAllowance() {
		Properties properties = new Properties();
		properties.setProperty("offloading", "false");
		properties.setProperty("disk_allowance", "4096");

		ClientSettings settings = ClientSettings.fromProperties(properties, 8);

		assertFalse(settings.offloading());
		assertEquals(4096, settings.diskAllowance());
		assertEquals(8, settings.simulationDistance());
	}

	@Test
	void treatsAnUnknownOffloadingValueAsOptedOut() {
		Properties properties = new Properties();
		properties.setProperty("offloading", "maybe");

		assertFalse(ClientSettings.fromProperties(properties, 8).offloading());
	}

	@Test
	void treatsAnUnreadableAllowanceAsZero() {
		Properties properties = new Properties();
		properties.setProperty("disk_allowance", "many");

		assertEquals(0, ClientSettings.fromProperties(properties, 8).diskAllowance());

		properties.setProperty("disk_allowance", "-5");
		assertEquals(0, ClientSettings.fromProperties(properties, 8).diskAllowance());
	}

	@Test
	void defaultsToOffloadingWithTheDocumentedAllowance() {
		ClientSettings settings = ClientSettings.fromProperties(new Properties(), 8);

		assertTrue(settings.offloading());
		assertEquals(gladiatorsarius.coworld.common.config.CoWorldDefaults.DISK_ALLOWANCE_BYTES,
			settings.diskAllowance());
	}

	@Test
	void rejectsAnImpossibleHeap() {
		assertThrows(IllegalArgumentException.class, () -> new ClientSettings(true, 0, 8,
			gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_MIN_HEAP_MB - 1));
		assertThrows(IllegalArgumentException.class, () -> new ClientSettings(true, 0, 8,
			gladiatorsarius.coworld.common.config.CoWorldDefaults.SUBSERVER_MAX_HEAP_MB + 1));
	}
}
