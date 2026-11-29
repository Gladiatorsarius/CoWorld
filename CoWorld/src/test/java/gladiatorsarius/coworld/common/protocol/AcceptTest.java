package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AcceptTest {
	@Test
	void rejectsUnsupportedProtocolVersion() {
		Check.rejects(() -> new Accept(2, 0, 0, Wire.SERVER_UUID));
	}

	@Test
	void rejectsNegativeRequestedRadius() {
		Check.rejects(() -> new Accept(1, -1, 0, Wire.SERVER_UUID));
	}

	@Test
	void rejectsNegativeSyncSpeedLimit() {
		Check.rejects(() -> new Accept(1, 0, -1, Wire.SERVER_UUID));
	}

	@Test
	void acceptsZeroRadiusAndZeroSpeedLimit() {
		Check.accepts(() -> new Accept(1, 0, 0, Wire.SERVER_UUID));
	}

	@Test
	void rejectsNullSessionId() {
		Check.rejects(() -> new Accept(1, 0, 0, null));
	}

	@Test
	void typeReturnsAcceptType() {
		assertEquals(Accept.TYPE, new Accept(1, 0, 0, Wire.SERVER_UUID).type());
	}
}
