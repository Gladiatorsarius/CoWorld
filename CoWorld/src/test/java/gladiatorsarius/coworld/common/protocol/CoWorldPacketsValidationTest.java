package gladiatorsarius.coworld.common.protocol;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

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

	@ParameterizedTest(name = "{0}")
	@MethodSource("invalidPaths")
	void rejectsInvalidManifestPath(String caseName, String path) {
		Check.rejects(() -> CoWorldPackets.validateManifestPath(path));
	}

	private static Stream<Arguments> invalidPaths() {
		return Stream.of(
			Arguments.of("4097 bytes", "x".repeat(4097)),
			Arguments.of("backslash", "assets\\config"),
			Arguments.of("absolute", "/assets"),
			Arguments.of("home relative", "~assets"),
			Arguments.of("NUL", "assets/\0file"),
			Arguments.of("leading NUL", "\0assets"),
			Arguments.of("empty segment", "assets//file"),
			Arguments.of("dot segment", "assets/./file"),
			Arguments.of("parent segment", "assets/../file"),
			Arguments.of("colon", "C:/file"),
			Arguments.of("leading colon", ":file"),
			Arguments.of("trailing dot", "assets/file."),
			Arguments.of("trailing space", "assets/file "),
			Arguments.of("less than", "assets/<file"),
			Arguments.of("leading less than", "<file"),
			Arguments.of("greater than", "assets/>file"),
			Arguments.of("leading greater than", ">file"),
			Arguments.of("quote", "assets/\"file"),
			Arguments.of("leading quote", "\"file"),
			Arguments.of("pipe", "assets/file|other"),
			Arguments.of("leading pipe", "|file"),
			Arguments.of("question mark", "assets/file?"),
			Arguments.of("leading question mark", "?file"),
			Arguments.of("asterisk", "assets/file*"),
			Arguments.of("leading asterisk", "*file"),
			Arguments.of("reserved name", "assets/CON.txt"));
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
