package gladiatorsarius.coworld.client.handshake;

import gladiatorsarius.coworld.client.config.ClientSettings;
import gladiatorsarius.coworld.common.protocol.ProtocolVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

	@Test
	void theHelloCarriesTheSettingsAndTheBuildItWasGiven() {
		ClientSettings settings = new ClientSettings(true, 1_000L, 12, 1024);
		HelloSender sender = new HelloSender("0.208.2-alpha", "coworld:sync", 1);

		var hello = sender.build(settings);

		assertEquals("0.208.2-alpha", hello.releaseVersion());
		assertEquals(ProtocolVersion.ANNOUNCED, hello.protocolVersion());
		assertEquals(12, hello.simulationDistance());
		assertEquals(1_000L, hello.diskAllowance());
		assertEquals("coworld:sync", hello.schemaId());
		assertEquals(1, hello.schemaVersion());
	}

	@Test
	void aHelloWithoutACacheDeclarationCarriesNone() {
		ClientSettings settings = new ClientSettings(false, 0L, 8, 1024);

		assertEquals(null, new HelloSender("v", "s", 1).build(settings).cache());
	}
}
