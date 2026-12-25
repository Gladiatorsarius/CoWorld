package gladiatorsarius.coworld.common.log;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoWorldLogTest {
	@AfterEach
	void reset() {
		CoWorldLog.configure("normal");
	}

	@Test
	void configuringEitherModuleSetsTheSharedDebugSwitch() {
		gladiatorsarius.coworld.server.log.CoWorldLog.configure("debug");
		assertTrue(CoWorldLog.isDebugEnabled());
		assertTrue(gladiatorsarius.coworld.client.log.CoWorldLog.isDebugEnabled());

		CoWorldLog.configure("normal");
		assertFalse(CoWorldLog.isDebugEnabled());
		gladiatorsarius.coworld.client.log.CoWorldLog.configure("debug");
		assertTrue(gladiatorsarius.coworld.server.log.CoWorldLog.isDebugEnabled());
	}
}
