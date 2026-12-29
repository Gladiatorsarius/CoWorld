package gladiatorsarius.coworld.client.handshake;

import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelloSenderTest {
	@Test
	void acceptsOnlyTheVersionThisBuildAnnounced() {
		assertTrue(HelloSender.answersOurHello(ProtocolVersion.ANNOUNCED));
	}

	@Test
	void refusesAVersionInsideTheAcceptedRangeThatWeDidNotAnnounce() {
		// The range admits these, so a server could name one; the session still needs both sides on our number.
		for (int version : new int[]{ProtocolVersion.V1, ProtocolVersion.V2, ProtocolVersion.V3}) {
			if (version == ProtocolVersion.ANNOUNCED) continue;
			assertFalse(HelloSender.answersOurHello(version), "version " + version + " is not the announced one");
		}
	}

	@Test
	void refusesAVersionOutsideTheAcceptedRange() {
		assertFalse(HelloSender.answersOurHello(ProtocolVersion.CURRENT + 1));
	}
}
