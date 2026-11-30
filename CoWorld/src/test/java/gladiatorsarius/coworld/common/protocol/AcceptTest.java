package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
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

	@Test
	void codecRoundTripsAllFields() {
		Accept value = new Accept(1, 8, 1024, Wire.SERVER_UUID);
		FriendlyByteBuf buf = Wire.buffer();
		Accept.CODEC.encode(buf, value);

		Accept decoded = Accept.CODEC.decode(buf);

		assertEquals(1, decoded.protocolVersion());
		assertEquals(8, decoded.requestedRadius());
		assertEquals(1024L, decoded.syncSpeedLimit());
		assertEquals(Wire.SERVER_UUID, decoded.sessionId());
	}

	@Test
	void codecRejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Accept.CODEC.encode(buf, new Accept(1, 8, 1024, Wire.SERVER_UUID));
		buf.writeByte(0);

		Check.rejects(() -> Accept.CODEC.decode(buf));
	}
}
