package gladiatorsarius.coworld.server.handshake;

import gladiatorsarius.coworld.common.protocol.CarriedServerSettings;
import net.minecraft.server.dedicated.DedicatedServerProperties;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * Reads the settings a child has to inherit off the real server's own dedicated properties.
 *
 * <p>The four settings that change what a tick does come from the live dedicated properties, which is what the server
 * itself simulates with. The extra keys a server's config lists are read from the properties file, because the
 * dedicated properties model only the settings vanilla itself reads. Every candidate then passes
 * {@link CarriedServerSettings}, so a secret, a network/login setting or a setting the child pins for itself is
 * dropped here even when a config lists it.
 */
public final class ServerSettings {
	private ServerSettings() {
	}

	public static Map<String, String> carried(DedicatedServerProperties properties, Properties file,
											  List<String> extraKeys) {
		Objects.requireNonNull(properties, "properties");
		Objects.requireNonNull(file, "properties file");
		Objects.requireNonNull(extraKeys, "extra keys");
		var settings = new LinkedHashMap<String, String>();
		settings.put(CarriedServerSettings.DIFFICULTY, properties.difficulty.get().getSerializedName());
		settings.put(CarriedServerSettings.HARDCORE, Boolean.toString(properties.hardcore));
		settings.put(CarriedServerSettings.MAX_CHAINED_NEIGHBOR_UPDATES,
			Integer.toString(properties.maxChainedNeighborUpdates));
		settings.put(CarriedServerSettings.MAX_TICK_TIME, Long.toString(properties.maxTickTime));
		for (String key : extraKeys) {
			String value = key == null ? null : file.getProperty(key);
			if (value == null || value.isEmpty() || !CarriedServerSettings.carries(key)
					|| value.length() > CarriedServerSettings.MAX_VALUE_CHARS) {
				// A key the file does not have, a secret, a listener setting or one the child pins: not carried.
				continue;
			}
			settings.put(key, value);
		}
		return CarriedServerSettings.of(settings);
	}
}
