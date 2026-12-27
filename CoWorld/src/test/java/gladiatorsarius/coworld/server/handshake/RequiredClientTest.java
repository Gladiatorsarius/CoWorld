package gladiatorsarius.coworld.server.handshake;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequiredClientTest {
	@Test
	void rejectsALoginWithoutAClientWhenTheServerRequiresOne() {
		assertEquals(RequiredClient.MESSAGE, RequiredClient.rejection(true).message());
	}

	@Test
	void allowsALoginWithoutAClientWhenTheServerDoesNotRequireOne() {
		assertNull(RequiredClient.rejection(false));
	}

	@Test
	void namesTheRequiredModInTheDisconnectMessage() {
		assertTrue(RequiredClient.rejection(true).message().contains("CoWorld"));
	}
}
