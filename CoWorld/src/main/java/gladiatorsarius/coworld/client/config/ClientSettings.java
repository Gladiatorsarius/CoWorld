package gladiatorsarius.coworld.client.config;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record ClientSettings(boolean offloading, long diskAllowance, int simulationDistance) {
	private static final long DEFAULT_DISK_ALLOWANCE = 1L << 30;
	public ClientSettings {
		if (diskAllowance < 0 || simulationDistance < 0) {
			throw new IllegalArgumentException("invalid client settings");
		}
	}

	public static ClientSettings load(int simulationDistance) {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("coworld-client.properties");
		boolean offloading = true;
		long diskAllowance = DEFAULT_DISK_ALLOWANCE;
		Properties properties = new Properties();
		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				properties.load(reader);
			} catch (IOException | IllegalArgumentException | IllegalStateException exception) {
				CoWorldLog.configure("normal");
				CoWorldLog.warn("[config] invalid CoWorld client config {}; offloading disabled", file);
				return new ClientSettings(false, 0, simulationDistance);
			}
		} else {
			try {
				Files.createDirectories(file.getParent());
				Files.writeString(file,
					"offloading=true\ndisk_allowance=" + DEFAULT_DISK_ALLOWANCE + "\nlog_level=normal\n",
					StandardCharsets.UTF_8);
			} catch (IOException exception) {
				CoWorldLog.warn("[config] could not write CoWorld client config {}", file, exception);
			}
			properties.setProperty("offloading", "true");
			properties.setProperty("disk_allowance", Long.toString(DEFAULT_DISK_ALLOWANCE));
			properties.setProperty("log_level", "normal");
		}
		String preference = properties.getProperty("offloading");
		if (preference != null) {
			if (!preference.equalsIgnoreCase("true") && !preference.equalsIgnoreCase("false")) {
				offloading = false;
			} else {
				offloading = Boolean.parseBoolean(preference);
			}
		}
		String allowance = properties.getProperty("disk_allowance");
		if (allowance != null) {
			try {
				long parsedAllowance = Long.parseLong(allowance.trim());
				diskAllowance = parsedAllowance < 0 ? 0 : parsedAllowance;
			} catch (NumberFormatException exception) {
				diskAllowance = 0;
			}
		}
		CoWorldLog.configure(properties.getProperty("log_level", "normal").trim());
		return new ClientSettings(offloading, diskAllowance, simulationDistance);
	}
}
