package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtocolVersionTest {
	@Test
	void currentIsV3() {
		assertEquals(3, ProtocolVersion.CURRENT, "the wire number is part of the contract, not just the constant");
	}

	@Test
	void schemaIdIsCoworldV1() {
		assertEquals("coworld-v1", ProtocolVersion.V1_SCHEMA_ID);
	}

	@Test
	void schemaVersionIsTwo() {
		assertEquals(2, ProtocolVersion.V1_SCHEMA_VERSION);
	}

	@ParameterizedTest
	@ValueSource(ints = {ProtocolVersion.V1, ProtocolVersion.V2, ProtocolVersion.V3})
	void acceptsEveryVersionInTheRange(int version) {
		assertTrue(ProtocolVersion.isSupported(version));
	}

	@ParameterizedTest
	@ValueSource(ints = {-1, 0, ProtocolVersion.CURRENT + 1})
	void rejectsUnsupportedVersion(int version) {
		assertFalse(ProtocolVersion.isSupported(version));
	}
}
