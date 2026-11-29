package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AcceptTest {
	private static final UUID SESSION_ID = new UUID(0L, 1L);

	@Test
	void rejectsUnsupportedProtocolVersion() {
		assertThrows(IllegalArgumentException.class, () -> new Accept(2, 0, 0, SESSION_ID));
	}

	@Test
	void rejectsNegativeRequestedRadius() {
		assertThrows(IllegalArgumentException.class, () -> new Accept(1, -1, 0, SESSION_ID));
	}

	@Test
	void rejectsNegativeSyncSpeedLimit() {
		assertThrows(IllegalArgumentException.class, () -> new Accept(1, 0, -1, SESSION_ID));
	}

	@Test
	void acceptsZeroRadiusAndZeroSpeedLimit() {
		assertDoesNotThrow(() -> new Accept(1, 0, 0, SESSION_ID));
	}

	@Test
	void rejectsNullSessionId() {
		assertThrows(IllegalArgumentException.class, () -> new Accept(1, 0, 0, null));
	}

	@Test
	void typeReturnsAcceptType() {
		assertEquals(Accept.TYPE, new Accept(1, 0, 0, SESSION_ID).type());
	}
}
