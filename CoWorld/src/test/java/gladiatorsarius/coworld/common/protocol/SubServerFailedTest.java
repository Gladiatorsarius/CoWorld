package gladiatorsarius.coworld.common.protocol;

import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.SubServerFailed;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SubServerFailedTest {
	@Test
	void rejectsANegativeReason() {
		Check.rejects(() -> new SubServerFailed(-1));
	}

	@Test
	void acceptsZeroAndLargeReasons() {
		Check.accepts(() -> new SubServerFailed(0));
		Check.accepts(() -> new SubServerFailed(Integer.MAX_VALUE));
	}

	@Test
	void typeReturnsTheFailureType() {
		assertEquals(SubServerFailed.TYPE, new SubServerFailed(1).type());
	}

	@Test
	void codecRoundTripsTheReason() {
		FriendlyByteBuf buf = Wire.buffer();
		SubServerFailed.CODEC.encode(buf, new SubServerFailed(7));

		assertEquals(7, SubServerFailed.CODEC.decode(buf).reason());
	}

	@Test
	void codecRejectsTrailingBytes() {
		FriendlyByteBuf buf = Wire.buffer();
		SubServerFailed.CODEC.encode(buf, new SubServerFailed(1));
		buf.writeByte(0);

		Check.rejects(() -> SubServerFailed.CODEC.decode(buf));
	}

	@Test
	void codecRejectsANegativeReasonOnWire() {
		FriendlyByteBuf buf = Wire.buffer();
		buf.writeVarInt(-1);

		Check.rejects(() -> SubServerFailed.CODEC.decode(buf));
	}
}
