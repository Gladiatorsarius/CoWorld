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

	@Test
	void acceptsEveryVersionInTheRangeAndNothingOutsideIt() {
		for (int version = ProtocolVersion.V1; version <= ProtocolVersion.CURRENT; version++) {
			assertTrue(ProtocolVersion.isSupported(version), "the range must be contiguous at " + version);
		}
		assertFalse(ProtocolVersion.isSupported(ProtocolVersion.V1 - 1));
		assertFalse(ProtocolVersion.isSupported(ProtocolVersion.CURRENT + 1));
		assertTrue(ProtocolVersion.ANNOUNCED >= ProtocolVersion.V1
			&& ProtocolVersion.ANNOUNCED <= ProtocolVersion.CURRENT, "the announced version is inside the range");
	}

	@ParameterizedTest
	@ValueSource(ints = {-1, 0, ProtocolVersion.CURRENT + 1})
	void rejectsUnsupportedVersion(int version) {
		assertFalse(ProtocolVersion.isSupported(version));
	}
}
