package gladiatorsarius.coworld.client.config;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.config.CoWorldDefaults;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Client settings from {@code config/coworld-client.properties}. {@code subserver_max_heap_mb} caps
 * the heap of the sub-server process this client launches; it is a client setting because the client
 * owns that process.
 */
public record ClientSettings(boolean offloading, long diskAllowance, int simulationDistance,
							 int subserverMaxHeapMb) {
	public ClientSettings {
		if (diskAllowance < 0 || simulationDistance < 0
			|| subserverMaxHeapMb < CoWorldDefaults.SUBSERVER_MIN_HEAP_MB
			|| subserverMaxHeapMb > CoWorldDefaults.SUBSERVER_MAX_HEAP_MB) {
			throw new IllegalArgumentException("invalid client settings");
		}
	}

	/**
	 * Reads the client config from this directory, writing the defaults into it when it has none.
	 *
	 * <p>The directory is passed in rather than read from the loader here, so the whole of this class can be measured
	 * by a unit test; the loader call lives in the client bridge.
	 */
	public static ClientSettings load(Path configDirectory, int simulationDistance) {
		Path file = configDirectory.resolve("coworld-client.properties");
		Properties properties = new Properties();
		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				properties.load(reader);
			} catch (IOException | IllegalArgumentException | IllegalStateException exception) {
				CoWorldLog.configure(CoWorldDefaults.LOG_LEVEL);
				CoWorldLog.warn("[config] invalid CoWorld client config {}; offloading disabled", file);
				return disabled(simulationDistance);
			}
		} else {
			properties = defaults();
			try {
				Files.createDirectories(file.getParent());
				Files.writeString(file, serialized(properties), StandardCharsets.UTF_8);
			} catch (IOException exception) {
				CoWorldLog.warn("[config] could not write CoWorld client config {}", file, exception);
			}
		}
		ClientSettings settings = fromProperties(properties, simulationDistance);
		CoWorldLog.configure(properties.getProperty("log_level", CoWorldDefaults.LOG_LEVEL).trim());
		return settings;
	}

	/** Parsing on its own, so the documented fallbacks are testable without a game directory. */
	static ClientSettings fromProperties(Properties properties, int simulationDistance) {
		boolean offloading = true;
		String preference = properties.getProperty("offloading");
		// Only the documented "true" turns it on: any other spelling turns offloading off rather than being read as
		// false, which is what the file's other values would otherwise quietly mean.
		if (preference != null) offloading = preference.equalsIgnoreCase("true");
		long diskAllowance = CoWorldDefaults.DISK_ALLOWANCE_BYTES;
		String allowance = properties.getProperty("disk_allowance");
		if (allowance != null) {
			try {
				long parsedAllowance = Long.parseLong(allowance.trim());
				diskAllowance = Math.max(0L, parsedAllowance);
			} catch (NumberFormatException exception) {
				diskAllowance = 0;
			}
		}
		return new ClientSettings(offloading, diskAllowance, simulationDistance,
			heapProperty(properties.getProperty("subserver_max_heap_mb")));
	}

	/** An absent, malformed or out-of-range heap keeps the documented default rather than guessing. */
	private static int heapProperty(String value) {
		if (value == null) {
			return CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB;
		}
		try {
			int parsed = Integer.parseInt(value.trim());
			return parsed >= CoWorldDefaults.SUBSERVER_MIN_HEAP_MB
				&& parsed <= CoWorldDefaults.SUBSERVER_MAX_HEAP_MB
				? parsed : CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB;
		} catch (NumberFormatException exception) {
			return CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB;
		}
	}

	private static ClientSettings disabled(int simulationDistance) {
		return new ClientSettings(false, 0, simulationDistance, CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB);
	}

	private static Properties defaults() {
		Properties properties = new Properties();
		properties.setProperty("offloading", "true");
		properties.setProperty("disk_allowance", Long.toString(CoWorldDefaults.DISK_ALLOWANCE_BYTES));
		properties.setProperty("subserver_max_heap_mb", Integer.toString(CoWorldDefaults.SUBSERVER_DEFAULT_HEAP_MB));
		properties.setProperty("log_level", CoWorldDefaults.LOG_LEVEL);
		return properties;
	}

	private static String serialized(Properties properties) {
		return "offloading=" + properties.getProperty("offloading")
			+ "\ndisk_allowance=" + properties.getProperty("disk_allowance")
			+ "\nsubserver_max_heap_mb=" + properties.getProperty("subserver_max_heap_mb")
			+ "\nlog_level=" + properties.getProperty("log_level") + "\n";
	}
}
