package gladiatorsarius.coworld.client.log;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The client logger's one switch.
 *
 * <p>The client logger asks the same shared switch the other two modules do, so a client that always answered "debug
 * off", or always "on", would change what a client's log carries and no other test would notice.
 */
class CoWorldLogTest {
	@AfterEach
	void restoreTheSharedSwitch() {
		gladiatorsarius.coworld.common.log.CoWorldLog.configure("normal");
	}

	@Test
	void configuringDebugTurnsTheSharedSwitchOn() {
		CoWorldLog.configure("debug");

		assertTrue(CoWorldLog.isDebugEnabled());
		assertTrue(gladiatorsarius.coworld.common.log.CoWorldLog.isDebugEnabled());
	}

	@Test
	void configuringNormalTurnsTheSharedSwitchOff() {
		CoWorldLog.configure("debug");
		CoWorldLog.configure("normal");

		assertFalse(CoWorldLog.isDebugEnabled());
	}
}
