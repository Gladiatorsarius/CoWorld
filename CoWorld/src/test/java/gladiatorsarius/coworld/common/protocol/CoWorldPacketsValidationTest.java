package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CoWorldPacketsValidationTest {
	@Test
	void acceptsFirstRootKind() {
		assertDoesNotThrow(() -> CoWorldPackets.validateRootKind(1));
	}

	@Test
	void acceptsFourthRootKind() {
		assertDoesNotThrow(() -> CoWorldPackets.validateRootKind(4));
	}

	@Test
	void rejectsZeroRootKind() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateRootKind(0));
	}

	@Test
	void rejectsFifthRootKind() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateRootKind(5));
	}

	@Test
	void rejectsNegativeRootKind() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateRootKind(-1));
	}

	@Test
	void acceptsNestedPath() {
		assertDoesNotThrow(() -> CoWorldPackets.validateManifestPath("assets/config/options.txt"));
	}

	@Test
	void acceptsPathOfExactly4096Bytes() {
		assertDoesNotThrow(() -> CoWorldPackets.validateManifestPath("x".repeat(4096)));
	}

	@Test
	void rejectsPathOf4097Bytes() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("x".repeat(4097)));
	}

	@Test
	void rejectsPathWithBackslash() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets\\config"));
	}

	@Test
	void rejectsAbsolutePath() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("/assets"));
	}

	@Test
	void rejectsHomeRelativePath() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("~assets"));
	}

	@Test
	void rejectsPathWithNul() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/\0file"));
	}

	@Test
	void rejectsPathStartingWithNul() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("\0assets"));
	}

	@Test
	void rejectsEmptySegment() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets//file"));
	}

	@Test
	void rejectsDotSegment() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/./file"));
	}

	@Test
	void rejectsParentSegment() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/../file"));
	}

	@Test
	void rejectsColonSegment() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("C:/file"));
	}

	@Test
	void rejectsColonAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath(":file"));
	}

	@Test
	void rejectsTrailingDot() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/file."));
	}

	@Test
	void rejectsTrailingSpace() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/file "));
	}

	@Test
	void rejectsLessThan() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/<file"));
	}

	@Test
	void rejectsLessThanAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("<file"));
	}

	@Test
	void rejectsGreaterThan() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/>file"));
	}

	@Test
	void rejectsGreaterThanAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath(">file"));
	}

	@Test
	void rejectsQuote() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/\"file"));
	}

	@Test
	void rejectsQuoteAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("\"file"));
	}

	@Test
	void rejectsPipe() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/file|other"));
	}

	@Test
	void rejectsPipeAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("|file"));
	}

	@Test
	void rejectsQuestionMark() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/file?"));
	}

	@Test
	void rejectsQuestionMarkAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("?file"));
	}

	@Test
	void rejectsAsterisk() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/file*"));
	}

	@Test
	void rejectsAsteriskAtSegmentStart() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("*file"));
	}

	@Test
	void rejectsWindowsReservedName() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateManifestPath("assets/CON.txt"));
	}

	@Test
	void accepts32ByteReleaseVersion() {
		assertDoesNotThrow(() -> CoWorldPackets.validateReleaseVersion("x".repeat(32)));
	}

	@Test
	void rejectsNullReleaseVersion() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateReleaseVersion(null));
	}

	@Test
	void rejectsEmptyReleaseVersion() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateReleaseVersion(""));
	}

	@Test
	void rejects33ByteReleaseVersion() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateReleaseVersion("x".repeat(33)));
	}

	@Test
	void acceptsNullSchemaWithZeroVersion() {
		assertDoesNotThrow(() -> CoWorldPackets.validateSchema(null, 0));
	}

	@Test
	void accepts128ByteSchemaId() {
		assertDoesNotThrow(() -> CoWorldPackets.validateSchema("x".repeat(128), 1));
	}

	@Test
	void rejectsNullSchemaWithPositiveVersion() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateSchema(null, 1));
	}

	@Test
	void rejectsEmptySchemaId() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateSchema("", 1));
	}

	@Test
	void rejects129ByteSchemaId() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateSchema("x".repeat(129), 1));
	}

	@Test
	void rejectsNegativeSchemaVersion() {
		assertThrows(IllegalArgumentException.class, () -> CoWorldPackets.validateSchema("coworld-v1", -1));
	}
}
