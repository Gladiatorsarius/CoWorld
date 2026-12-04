package gladiatorsarius.coworld.client.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CoWorldLog {
	private static final Logger LOGGER = LoggerFactory.getLogger("CoWorldClient");

	private CoWorldLog() {
	}

	public static void configure(String level) {
		gladiatorsarius.coworld.common.log.CoWorldLog.configure(level);
	}

	public static boolean isDebugEnabled() {
		return gladiatorsarius.coworld.common.log.CoWorldLog.isDebugEnabled();
	}

	public static void debug(String format, Object... args) {
		if (isDebugEnabled()) LOGGER.info(format, args);
	}

	public static void info(String format, Object... args) {
		LOGGER.info(format, args);
	}

	public static void warn(String format, Object... args) {
		LOGGER.warn(format, args);
	}

	public static void error(String format, Object... args) {
		LOGGER.error(format, args);
	}
}
