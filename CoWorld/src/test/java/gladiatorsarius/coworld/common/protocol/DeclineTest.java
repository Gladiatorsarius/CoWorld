package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

	@ParameterizedTest(name = "{1}")
	@CsvSource({
		"1, offloading disabled",
		"2, client opted out",
		"3, capacity reached",
		"4, ping above the cap",
		"5, incompatible versions",
		"6, failed negotiation"})
	void namesReason(int reason, String expected) {
		assertEquals(expected, new Decline(reason).reasonName());
	}

	@Test
	void typeReturnsDeclineType() {
		assertEquals(Decline.TYPE, new Decline(1).type());
	}
}
