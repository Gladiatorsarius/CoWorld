package gladiatorsarius.coworld.server.config;

import gladiatorsarius.coworld.logcapture.CapturedLog;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What {@link CoWorldConfig#load} does with a file it cannot use, and the two {@code [config]} error lines
 * {@code docs/loggingmessages.md} lists for it.
 *
 * <p>Both lines are the only report an operator gets for a broken config, so a test that only checks the thrown
 * exception would pass with the line deleted. These read the logger instead.
 */
class CoWorldConfigLogTest {
	@TempDir Path configDirectory;

	private Path configFile() {
		return configDirectory.resolve("coworld-server.properties");
	}

	@Test
	void namesTheFileAndTheReasonWhenTheFileCannotBeParsed() throws Exception {
		// A malformed unicode escape: Properties.load rejects it before any setting is read.
		Files.writeString(configFile(), "max_ping=\\uZZZZ");

		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));

			assertNamesTheFileAndTheReason(capture);
		}
	}

	@Test
	void namesTheFileAndTheReasonWhenASettingIsInvalid() throws Exception {
		Files.writeString(configFile(), "max_ping=-1");

		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			assertThrows(IllegalStateException.class, () -> CoWorldConfig.load(configDirectory));

			assertNamesTheFileAndTheReason(capture);
		}
	}

	@Test
	void namesTheFileWhenTheDefaultConfigCannotBeWritten() throws Exception {
		// A regular file where the config directory would go: creating the directory fails, and the server keeps
		// running on the defaults with this line as the only sign that its config was never written.
		Path notADirectory = configDirectory.resolve("blocked");
		Files.writeString(notADirectory, "not a directory");

		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			assertNotNull(CoWorldConfig.load(notADirectory), "a config that could not be written still serves the defaults");

			List<CapturedLog.Line> lines = capture.lines();
			assertEquals(1, lines.size(), "one line, not one per setting: " + lines);
			assertEquals("ERROR", lines.getFirst().level());
			assertEquals("[config] could not write CoWorld server config "
				+ notADirectory.resolve("coworld-server.properties"), lines.getFirst().message());
		}
	}

	private void assertNamesTheFileAndTheReason(CapturedLog capture) {
		List<CapturedLog.Line> lines = capture.lines();
		assertEquals(1, lines.size(), "one line, not a report per setting: " + lines);
		assertEquals("ERROR", lines.getFirst().level());
		assertTrue(lines.getFirst().message().startsWith("[config] invalid CoWorld server config " + configFile() + ": "),
			"the line names the file it could not read: " + lines);
	}
}
