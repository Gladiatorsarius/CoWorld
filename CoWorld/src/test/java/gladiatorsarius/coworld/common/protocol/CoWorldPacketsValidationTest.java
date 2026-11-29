package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;

class CoWorldPacketsValidationTest {
	@Test
	void acceptsFirstRootKind() {
		Check.accepts(() -> CoWorldPackets.validateRootKind(1));
	}

	@Test
	void acceptsFourthRootKind() {
		Check.accepts(() -> CoWorldPackets.validateRootKind(4));
	}

	@Test
	void rejectsZeroRootKind() {
		Check.rejects(() -> CoWorldPackets.validateRootKind(0));
	}

	@Test
	void rejectsFifthRootKind() {
		Check.rejects(() -> CoWorldPackets.validateRootKind(5));
	}

	@Test
	void rejectsNegativeRootKind() {
		Check.rejects(() -> CoWorldPackets.validateRootKind(-1));
	}

	@Test
	void acceptsNestedPath() {
		Check.accepts(() -> CoWorldPackets.validateManifestPath("assets/config/options.txt"));
	}

	@Test
	void acceptsPathOfExactly4096Bytes() {
		Check.accepts(() -> CoWorldPackets.validateManifestPath("x".repeat(4096)));
	}

	@Test
	void rejectsPathOf4097Bytes() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("x".repeat(4097)));
	}

	@Test
	void rejectsPathWithBackslash() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets\\config"));
	}

	@Test
	void rejectsAbsolutePath() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("/assets"));
	}

	@Test
	void rejectsHomeRelativePath() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("~assets"));
	}

	@Test
	void rejectsPathWithNul() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/\0file"));
	}

	@Test
	void rejectsPathStartingWithNul() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("\0assets"));
	}

	@Test
	void rejectsEmptySegment() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets//file"));
	}

	@Test
	void rejectsDotSegment() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/./file"));
	}

	@Test
	void rejectsParentSegment() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/../file"));
	}

	@Test
	void rejectsColonSegment() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("C:/file"));
	}

	@Test
	void rejectsColonAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath(":file"));
	}

	@Test
	void rejectsTrailingDot() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/file."));
	}

	@Test
	void rejectsTrailingSpace() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/file "));
	}

	@Test
	void rejectsLessThan() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/<file"));
	}

	@Test
	void rejectsLessThanAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("<file"));
	}

	@Test
	void rejectsGreaterThan() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/>file"));
	}

	@Test
	void rejectsGreaterThanAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath(">file"));
	}

	@Test
	void rejectsQuote() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/\"file"));
	}

	@Test
	void rejectsQuoteAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("\"file"));
	}

	@Test
	void rejectsPipe() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/file|other"));
	}

	@Test
	void rejectsPipeAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("|file"));
	}

	@Test
	void rejectsQuestionMark() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/file?"));
	}

	@Test
	void rejectsQuestionMarkAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("?file"));
	}

	@Test
	void rejectsAsterisk() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/file*"));
	}

	@Test
	void rejectsAsteriskAtSegmentStart() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("*file"));
	}

	@Test
	void rejectsWindowsReservedName() {
		Check.rejects(() -> CoWorldPackets.validateManifestPath("assets/CON.txt"));
	}

	@Test
	void accepts32ByteReleaseVersion() {
		Check.accepts(() -> CoWorldPackets.validateReleaseVersion("x".repeat(32)));
	}

	@Test
	void rejectsNullReleaseVersion() {
		Check.rejects(() -> CoWorldPackets.validateReleaseVersion(null));
	}

	@Test
	void rejectsEmptyReleaseVersion() {
		Check.rejects(() -> CoWorldPackets.validateReleaseVersion(""));
	}

	@Test
	void rejects33ByteReleaseVersion() {
		Check.rejects(() -> CoWorldPackets.validateReleaseVersion("x".repeat(33)));
	}

	@Test
	void acceptsNullSchemaWithZeroVersion() {
		Check.accepts(() -> CoWorldPackets.validateSchema(null, 0));
	}

	@Test
	void accepts128ByteSchemaId() {
		Check.accepts(() -> CoWorldPackets.validateSchema("x".repeat(128), 1));
	}

	@Test
	void rejectsNullSchemaWithPositiveVersion() {
		Check.rejects(() -> CoWorldPackets.validateSchema(null, 1));
	}

	@Test
	void rejectsEmptySchemaId() {
		Check.rejects(() -> CoWorldPackets.validateSchema("", 1));
	}

	@Test
	void rejects129ByteSchemaId() {
		Check.rejects(() -> CoWorldPackets.validateSchema("x".repeat(129), 1));
	}

	@Test
	void rejectsNegativeSchemaVersion() {
		Check.rejects(() -> CoWorldPackets.validateSchema("coworld-v1", -1));
	}
}
