package gladiatorsarius.coworld.server.config;

import gladiatorsarius.coworld.logcapture.CapturedLog;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The one startup line {@link ModStateDomains#report()} writes, on each of its three branches.
 *
 * <p>The line is the only thing an operator sees about state domains at startup, and the three branches are
 * indistinguishable from the outside: a quiet declaration, an empty one and a failed file all leave the server
 * running. These read the logger so a deleted or reworded line is a test failure.
 */
class ModStateDomainsReportTest {
	private static final String DECLARED = """
		{"mods": [
			{"modid": "plainmod", "domains": [{"domain": "chunk", "name": "tile_entities", "mode": "transferable"}]}
		]}""";

	@AfterEach
	void restoreTheLogLevel() {
		// report()'s quiet branches are debug lines, which the mod only emits while debug is configured.
		CoWorldLog.configure("normal");
	}

	@Test
	void aFailedFileIsLoudAndNamesTheReason() {
		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			ModStateDomains.broken("state-domains.json is not an object").report();

			List<CapturedLog.Line> lines = capture.lines();
			assertEquals(1, lines.size(), "one line: " + lines);
			assertEquals("WARN", lines.getFirst().level());
			assertEquals("[ownership] state-domains.json failed closed: state-domains.json is not an object",
				lines.getFirst().message());
		}
	}

	@Test
	void aFailedFileWithoutAReasonGetsTheDefaultOne() {
		assertEquals("state-domains.json is invalid", ModStateDomains.broken(null).failure().orElseThrow());
	}

	@Test
	void anEmptyDeclarationIsQuietAndSaysModdedChunksPin() {
		CoWorldLog.configure("debug");
		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			ModStateDomains.empty().report();

			List<CapturedLog.Line> lines = capture.lines();
			assertEquals(1, lines.size(), "one line: " + lines);
			assertEquals("[ownership] no state domains declared; modded chunks pin", lines.getFirst().message());
		}
	}

	@Test
	void aDeclarationSaysHowManyModsItCovers() {
		CoWorldLog.configure("debug");
		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			ModStateDomains.parse(DECLARED).report();

			List<CapturedLog.Line> lines = capture.lines();
			assertEquals(1, lines.size(), "one line: " + lines);
			assertTrue(lines.getFirst().message().startsWith("[ownership] state domains declared for 1 mods"),
				"the line counts the mods it declared: " + lines);
		}
	}

	@Test
	void aQuietBranchWritesNothingWhileDebugIsOff() {
		try (CapturedLog capture = CapturedLog.attach("CoWorldServer")) {
			ModStateDomains.empty().report();

			assertEquals(List.of(), capture.lines(), "a normal-level server does not print the quiet line");
		}
	}
}
