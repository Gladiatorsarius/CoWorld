package gladiatorsarius.coworld.common.simdistance;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationDistanceUpdateTest {
	private static final UUID SESSION = new UUID(1L, 2L);

	@Test
	void roundTripsThroughTheCodec() {
		FriendlyByteBuf buf = buffer();

		SimulationDistanceUpdate.CODEC.encode(buf, SimulationDistanceUpdate.of(SESSION, 12, 7));
		SimulationDistanceUpdate decoded = SimulationDistanceUpdate.CODEC.decode(buf);

		assertTrue(decoded.valid());
		assertEquals(SESSION, decoded.sessionId());
		assertEquals(12L, decoded.simulationDistance());
		assertEquals(7L, decoded.sequence());
		assertEquals(0, buf.readableBytes());
	}

	@Test
	void roundTripsZeroDistance() {
		SimulationDistanceUpdate decoded = roundTrip(SimulationDistanceUpdate.of(SESSION, 0, 1));

		assertEquals(0L, decoded.simulationDistance());
	}

	@Test
	void roundTripsTheLargestAcceptedDistance() {
		SimulationDistanceUpdate decoded = roundTrip(
			SimulationDistanceUpdate.of(SESSION, Integer.MAX_VALUE, Long.MAX_VALUE));

		assertEquals(Integer.MAX_VALUE, decoded.simulationDistance());
		assertEquals(Long.MAX_VALUE, decoded.sequence());
	}

	@Test
	void declaresItsPayloadType() {
		assertSame(SimulationDistanceUpdate.TYPE, SimulationDistanceUpdate.of(SESSION, 8, 1).type());
	}

	@Test
	void rejectsMissingSession() {
		assertThrows(IllegalArgumentException.class,
			() -> new SimulationDistanceUpdate(null, 8, 1, true));
	}

	@Test
	void rejectsNegativeDistance() {
		assertThrows(IllegalArgumentException.class,
			() -> new SimulationDistanceUpdate(SESSION, -1, 1, true));
	}

	@Test
	void rejectsDistanceAboveTheSignedModel() {
		assertThrows(IllegalArgumentException.class,
			() -> new SimulationDistanceUpdate(SESSION, Integer.MAX_VALUE + 1L, 1, true));
	}

	@Test
	void rejectsNonPositiveSequence() {
		assertThrows(IllegalArgumentException.class,
			() -> new SimulationDistanceUpdate(SESSION, 8, 0, true));
	}

	@Test
	void unvalidatedInstanceKeepsItsFields() {
		SimulationDistanceUpdate update = new SimulationDistanceUpdate(null, -1, 0, false);

		assertFalse(update.valid());
		assertNull(update.sessionId());
		assertEquals(-1L, update.simulationDistance());
		assertEquals(0L, update.sequence());
	}

	@Test
	void decodesAnEmptyPayloadAsInvalid() {
		assertFalse(SimulationDistanceUpdate.CODEC.decode(buffer()).valid());
	}

	@Test
	void decodesATruncatedPayloadAsInvalid() {
		FriendlyByteBuf buf = buffer();
		buf.writeUUID(SESSION);
		buf.writeInt(8);

		assertFalse(SimulationDistanceUpdate.CODEC.decode(buf).valid());
	}

	@Test
	void decodesTrailingBytesAsInvalid() {
		FriendlyByteBuf buf = buffer();
		SimulationDistanceUpdate.CODEC.encode(buf, SimulationDistanceUpdate.of(SESSION, 8, 1));
		buf.writeByte(0);

		assertFalse(SimulationDistanceUpdate.CODEC.decode(buf).valid());
	}

	@Test
	void decodesADistanceAboveTheSignedModelAsInvalid() {
		FriendlyByteBuf buf = buffer();
		buf.writeUUID(SESSION);
		buf.writeInt(Integer.MIN_VALUE);
		buf.writeLong(1);

		assertFalse(SimulationDistanceUpdate.CODEC.decode(buf).valid());
	}

	@Test
	void consumesARejectedPayloadCompletely() {
		FriendlyByteBuf buf = buffer();
		buf.writeUUID(SESSION);
		buf.writeInt(8);

		SimulationDistanceUpdate.CODEC.decode(buf);

		assertEquals(0, buf.readableBytes());
	}

	private static SimulationDistanceUpdate roundTrip(SimulationDistanceUpdate update) {
		FriendlyByteBuf buf = buffer();
		SimulationDistanceUpdate.CODEC.encode(buf, update);
		return SimulationDistanceUpdate.CODEC.decode(buf);
	}

	private static FriendlyByteBuf buffer() {
		return new FriendlyByteBuf(Unpooled.buffer());
	}
}
