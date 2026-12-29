package gladiatorsarius.coworld.common.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/**
 * The clean-shutdown pair. Both payloads carry nothing, so the one thing a test can hold them to is that each names its
 * own type: both sides dispatch on that, and a payload that answered with any other type would never be delivered.
 */
class CleanShutdownPacketsTest {
	@Test
	void leavingNamesItsOwnType() {
		var leaving = new CoWorldPackets.Leaving();

		assertSame(CoWorldPackets.Leaving.TYPE, leaving.type());
		assertEquals(CoWorldPackets.Leaving.ID, CoWorldPackets.Leaving.TYPE.id());
		assertEquals("coworld:leaving", CoWorldPackets.Leaving.ID.toString());
	}

	@Test
	void leftNamesItsOwnType() {
		var left = new CoWorldPackets.Left();

		assertSame(CoWorldPackets.Left.TYPE, left.type());
		assertEquals(CoWorldPackets.Left.ID, CoWorldPackets.Left.TYPE.id());
		assertEquals("coworld:left", CoWorldPackets.Left.ID.toString());
	}
}
