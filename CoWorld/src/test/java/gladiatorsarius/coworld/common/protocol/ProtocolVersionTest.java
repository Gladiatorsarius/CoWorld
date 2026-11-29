package gladiatorsarius.coworld.common.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ProtocolVersionTest {
	@Test
	void onlyV1IsSupported() {
		assertEquals(ProtocolVersion.V1, ProtocolVersion.CURRENT);
		assertTrue(ProtocolVersion.isSupported(ProtocolVersion.V1));
		assertFalse(ProtocolVersion.isSupported(0));
		assertFalse(ProtocolVersion.isSupported(2));
		assertFalse(ProtocolVersion.isSupported(-1));
	}
}
