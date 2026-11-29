package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtocolVersionTest {
	@Test
	void currentEqualsV1() {
		assertEquals(ProtocolVersion.V1, ProtocolVersion.CURRENT);
	}

	@Test
	void schemaIdIsCoworldV1() {
		assertEquals("coworld-v1", ProtocolVersion.V1_SCHEMA_ID);
	}

	@Test
	void schemaVersionIsOne() {
		assertEquals(1, ProtocolVersion.V1_SCHEMA_VERSION);
	}

	@Test
	void acceptsV1() {
		assertTrue(ProtocolVersion.isSupported(ProtocolVersion.V1));
	}

	@Test
	void rejectsZeroVersion() {
		assertFalse(ProtocolVersion.isSupported(0));
	}

	@Test
	void rejectsVersionTwo() {
		assertFalse(ProtocolVersion.isSupported(2));
	}

	@Test
	void rejectsNegativeVersion() {
		assertFalse(ProtocolVersion.isSupported(-1));
	}
}
