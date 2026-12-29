package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
import gladiatorsarius.coworld.server.config.CoWorldConfig;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * The two log levels of {@code docs/logging.md} on the running server.
 *
 * <p>The switch lives in {@code common} and the three module loggers share it, which only matters when the client and
 * the server are in one JVM. The test flips the switch through the server logger, the same entrypoint the server
 * entrypoint calls with the config's {@code log_level}, and asks the other two loggers what they see.
 */
public final class CoWorldLogLevelGameTest {
	@GameTest
	public void theDebugSwitchIsOneSwitchForTheThreeModules(GameTestHelper helper) {
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		helper.assertTrue(gladiatorsarius.coworld.common.log.CoWorldLog.isDebugEnabled(),
			"the common logger did not follow the server logger to debug");
		helper.assertTrue(gladiatorsarius.coworld.client.log.CoWorldLog.isDebugEnabled(),
			"the client logger did not follow the server logger to debug");
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("normal");
		helper.assertFalse(gladiatorsarius.coworld.common.log.CoWorldLog.isDebugEnabled(),
			"the common logger stayed at debug after the server logger went to normal");
		helper.assertFalse(gladiatorsarius.coworld.client.log.CoWorldLog.isDebugEnabled(),
			"the client logger stayed at debug after the server logger went to normal");
		gladiatorsarius.coworld.server.log.CoWorldLog.configure(CoWorldConfig.load().logLevel());
		helper.succeed();
	}

	@GameTest
	public void onlyDebugTurnsTheSwitchOn(GameTestHelper helper) {
		gladiatorsarius.coworld.server.log.CoWorldLog.configure(CoWorldDefaults.LOG_LEVEL);
		helper.assertFalse(gladiatorsarius.coworld.common.log.CoWorldLog.isDebugEnabled(),
			"the documented default log_level=" + CoWorldDefaults.LOG_LEVEL + " enabled debug lines");
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		helper.assertTrue(gladiatorsarius.coworld.common.log.CoWorldLog.isDebugEnabled(),
			"log_level=debug did not enable debug lines");
		gladiatorsarius.coworld.server.log.CoWorldLog.configure(CoWorldConfig.load().logLevel());
		helper.succeed();
	}
}
