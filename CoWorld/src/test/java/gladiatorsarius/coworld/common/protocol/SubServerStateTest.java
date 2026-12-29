package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.protocol.CoWorldPackets.SubServerState;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class SubServerStateTest {
	private static final UUID SESSION = new UUID(0, 21);

	@Test
	void aStateNamesItsOwnPayloadType() {
		// The type accessor is what the wire registration keys on: a state whose type() returned null would encode
		// under no id at all, and nothing else in this test exercises that accessor.
		var value = new SubServerState(SESSION, 1L, SubServerState.RUNNING);

		assertEquals(SubServerState.TYPE, value.type());
		assertEquals(SubServerState.ID, value.type().id());
	}

	@Test
	void bothChildStatesRoundTrip() {
		SubServerState running = roundTrip(new SubServerState(SESSION, 1L, SubServerState.RUNNING));
		SubServerState stopped = roundTrip(new SubServerState(SESSION, 9L, SubServerState.STOPPED));

		assertEquals(SESSION, running.sessionId());
		assertEquals(1L, running.sequence());
		assertEquals(SubServerState.RUNNING, running.state());
		assertEquals(9L, stopped.sequence());
		assertEquals(SubServerState.STOPPED, stopped.state());
	}

	@Test
	void theFirstSequenceIsAccepted() {
		// The sequence is session-bound and starts at one, so one is the boundary the guard has to admit: a guard
		// that rejected it would drop the client's first report and the session could never claim.
		assertEquals(1L, new SubServerState(SESSION, 1L, SubServerState.RUNNING).sequence());
		assertEquals(2L, new SubServerState(SESSION, 2L, SubServerState.RUNNING).sequence());
	}

	@Test
	void aSequenceBeforeTheFirstIsRejected() {
		Check.rejects(() -> new SubServerState(SESSION, 0L, SubServerState.RUNNING));
		Check.rejects(() -> new SubServerState(SESSION, -1L, SubServerState.RUNNING));
	}

	@Test
	void aStateWithoutASessionIsRejected() {
		Check.rejects(() -> new SubServerState(null, 1L, SubServerState.RUNNING));
	}

	@Test
	void aStateThatIsNeitherRunningNorStoppedIsRejected() {
		Check.rejects(() -> new SubServerState(SESSION, 1L, (byte) 0));
		Check.rejects(() -> new SubServerState(SESSION, 1L, (byte) 3));
	}

	@Test
	void decodeRejectsTrailingBytes() {
		FriendlyByteBuf buffer = Wire.buffer();
		SubServerState.CODEC.encode(buffer, new SubServerState(SESSION, 4L, SubServerState.STOPPED));
		buffer.writeByte(0);

		Check.rejects(() -> SubServerState.CODEC.decode(buffer));
	}

	@Test
	void theStateIsItsThreeFields() {
		var value = new SubServerState(SESSION, 5L, SubServerState.RUNNING);

		assertEquals(new SubServerState(SESSION, 5L, SubServerState.RUNNING), value);
		assertNotEquals(new SubServerState(new UUID(0, 22), 5L, SubServerState.RUNNING), value);
		assertNotEquals(new SubServerState(SESSION, 6L, SubServerState.RUNNING), value);
		assertNotEquals(new SubServerState(SESSION, 5L, SubServerState.STOPPED), value);
	}

	private static SubServerState roundTrip(SubServerState value) {
		FriendlyByteBuf buffer = Wire.buffer();
		SubServerState.CODEC.encode(buffer, value);
		return SubServerState.CODEC.decode(buffer);
	}
}
