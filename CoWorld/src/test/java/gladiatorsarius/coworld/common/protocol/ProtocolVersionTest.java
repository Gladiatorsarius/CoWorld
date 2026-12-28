package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtocolVersionTest {
	@Test
	void currentIsV2() {
		assertEquals(ProtocolVersion.V2, ProtocolVersion.CURRENT);
	}

	@Test
	void schemaIdIsCoworldV1() {
		assertEquals("coworld-v1", ProtocolVersion.V1_SCHEMA_ID);
	}

	@Test
	void schemaVersionIsTwo() {
		assertEquals(2, ProtocolVersion.V1_SCHEMA_VERSION);
	}

	@Test
	void acceptsV1() {
		assertTrue(ProtocolVersion.isSupported(ProtocolVersion.V1));
	}

	@ParameterizedTest
	@ValueSource(ints = {-1, 0, 3})
	void rejectsUnsupportedVersion(int version) {
		assertFalse(ProtocolVersion.isSupported(version));
	}
}
