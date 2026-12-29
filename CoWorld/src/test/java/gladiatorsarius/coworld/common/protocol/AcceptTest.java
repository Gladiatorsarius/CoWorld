package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets;
import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.Accept;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AcceptTest {
	@Test
	void rejectsUnsupportedProtocolVersion() {
		Check.rejects(() -> new Accept(4, 0, 0, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE));
	}

	@Test
	void rejectsNegativeRequestedRadius() {
		Check.rejects(() -> new Accept(1, -1, 0, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE));
	}

	@Test
	void rejectsNegativeSyncSpeedLimit() {
		Check.rejects(() -> new Accept(1, 0, -1, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE));
	}

	@Test
	void acceptsZeroRadiusAndZeroSpeedLimit() {
		Check.accepts(() -> new Accept(1, 0, 0, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE));
	}

	@Test
	void rejectsNullSessionId() {
		Check.rejects(() -> new Accept(1, 0, 0, null, CoWorldPackets.ModStateVerdict.COMPATIBLE));
	}

	@Test
	void typeReturnsAcceptType() {
		assertEquals(Accept.TYPE, new Accept(1, 0, 0, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE).type());
	}

	@Test
	void codecRoundTripsAllFields() {
		Accept value = new Accept(1, 8, 1024, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE);
		FriendlyByteBuf buf = Wire.buffer();
		Accept.CODEC.encode(buf, value);

		Accept decoded = Accept.CODEC.decode(buf);

		assertEquals(1, decoded.protocolVersion());
		assertEquals(8, decoded.requestedRadius());
		assertEquals(1024L, decoded.syncSpeedLimit());
		assertEquals(Wire.SERVER_UUID, decoded.sessionId());
	}

	@Test
	void rejectsASettingOutsideTheCarriedAllowlist() {
		Check.rejects(() -> new Accept(1, 0, 0, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE,
			java.util.Map.of("rcon.password", "hunter2")));
	}

	@Test
	void codecRoundTripsACurrentVersionAccept() {
		Accept value = new Accept(ProtocolVersion.CURRENT, 8, 1024, Wire.SERVER_UUID,
			CoWorldPackets.ModStateVerdict.COMPATIBLE);
		FriendlyByteBuf buf = Wire.buffer();
		Accept.CODEC.encode(buf, value);

		Accept decoded = Accept.CODEC.decode(buf);

		assertEquals(ProtocolVersion.CURRENT, decoded.protocolVersion());
		assertEquals(8, decoded.requestedRadius());
		assertEquals(1024L, decoded.syncSpeedLimit());
		assertEquals(Wire.SERVER_UUID, decoded.sessionId());
	}

	@Test
	void codecRejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		Accept.CODEC.encode(buf, new Accept(1, 8, 1024, Wire.SERVER_UUID, CoWorldPackets.ModStateVerdict.COMPATIBLE));
		buf.writeByte(0);

		Check.rejects(() -> Accept.CODEC.decode(buf));
	}

	@Test
	void onlyPositiveEvidencePermitsALaunch() {
		assertEquals(true, CoWorldPackets.ModStateVerdict.COMPATIBLE.permitsLaunch());
		assertEquals(false, CoWorldPackets.ModStateVerdict.UNVERIFIED.permitsLaunch());
		assertEquals(false, CoWorldPackets.ModStateVerdict.VETOED.permitsLaunch());
	}
}
