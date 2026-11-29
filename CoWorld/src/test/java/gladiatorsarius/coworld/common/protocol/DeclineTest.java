package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.protocol.CoWorldPackets.Decline;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DeclineTest {
	@Test
	void rejectsZeroReason() {
		Check.rejects(() -> new Decline(0));
	}

	@Test
	void rejectsReasonSeven() {
		Check.rejects(() -> new Decline(7));
	}

	@Test
	void acceptsBoundaryReasons() {
		Check.accepts(() -> new Decline(1));
		Check.accepts(() -> new Decline(6));
	}

	@Test
	void namesOffloadingDisabled() {
		assertEquals("offloading disabled", new Decline(Decline.OFFLOADING_DISABLED).reasonName());
	}

	@Test
	void namesClientOptedOut() {
		assertEquals("client opted out", new Decline(Decline.CLIENT_OPTED_OUT).reasonName());
	}

	@Test
	void namesCapacityReached() {
		assertEquals("capacity reached", new Decline(Decline.CAPACITY_REACHED).reasonName());
	}

	@Test
	void namesPingAboveCap() {
		assertEquals("ping above the cap", new Decline(Decline.PING_ABOVE_CAP).reasonName());
	}

	@Test
	void namesIncompatibleVersions() {
		assertEquals("incompatible versions", new Decline(Decline.INCOMPATIBLE_VERSIONS).reasonName());
	}

	@Test
	void namesFailedNegotiation() {
		assertEquals("failed negotiation", new Decline(Decline.FAILED_NEGOTIATION).reasonName());
	}

	@Test
	void typeReturnsDeclineType() {
		assertEquals(Decline.TYPE, new Decline(1).type());
	}
}
