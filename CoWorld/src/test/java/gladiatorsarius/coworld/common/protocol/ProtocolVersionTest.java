package gladiatorsarius.coworld.common.protocol;

import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;

import org.junit.jupiter.api.Test;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtocolVersionTest {
	@Test
	void announcedIsTheNumberEveryDeployedPeerSees() {
		// Pinned because a session needs both sides on this number, and because the world transfer is offered only to
		// a peer that announced it: a build that announced V1 would offer no manifest at all.
		assertEquals(3, ProtocolVersion.ANNOUNCED);
		assertEquals(ProtocolVersion.V3, ProtocolVersion.ANNOUNCED, "the world transfer's version is what is announced");
	}

	@Test
	void currentIsV3() {
		assertEquals(3, ProtocolVersion.CURRENT, "the wire number is part of the contract, not just the constant");
	}

	@Test
	void schemaIdIsCoworldV1() {
		assertEquals("coworld-v1", ProtocolVersion.V1_SCHEMA_ID);
	}

	@Test
	void schemaVersionIsThree() {
		assertEquals(3, ProtocolVersion.V1_SCHEMA_VERSION);
		assertEquals(4, ProtocolVersion.CACHE_FORMAT_VERSION, "a canonical-bytes change moves this with hash_format");
		assertEquals(ChunkSnapshotCapture.HASH_FORMAT, 4, "and the snapshot root carries the same number");
	}

	@Test
	void acceptsExactlyTheDeclaredVersions() {
		// Declared, not derived: a loop over the range would pass against a range implementation whatever the numbers
		// are, which is exactly what this test is supposed to catch.
		assertEquals(List.of(1, 2, 3), List.of(ProtocolVersion.V1, ProtocolVersion.V2, ProtocolVersion.V3),
			"the accepted versions are 1, 2 and 3");
		for (int version : new int[]{ProtocolVersion.V1, ProtocolVersion.V2, ProtocolVersion.V3}) {
			assertTrue(ProtocolVersion.isSupported(version));
		}
		assertFalse(ProtocolVersion.isSupported(0));
		assertFalse(ProtocolVersion.isSupported(4));
		assertTrue(List.of(ProtocolVersion.V1, ProtocolVersion.V2, ProtocolVersion.V3)
			.contains(ProtocolVersion.ANNOUNCED), "the announced version is one of them");
	}

	@Test
	void acceptsV3() {
		assertTrue(ProtocolVersion.isSupported(ProtocolVersion.V3));
	}

	@ParameterizedTest
	@ValueSource(ints = {-1, 0, ProtocolVersion.CURRENT + 1})
	void rejectsUnsupportedVersion(int version) {
		assertFalse(ProtocolVersion.isSupported(version));
	}
}
