package gladiatorsarius.coworld.server.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The ways {@link ModStateDomains} reads a declaration file, and what each one returns when it cannot read it.
 *
 * <p>The file is written by hand next to a world, so every failure here has to end in a usable object rather than an
 * exception out of a server start. That is the property these tests pin: not just the verdict, but that the call
 * returns a domain set at all, and that a failure keeps its reason.
 */
class ModStateDomainsLoadTest {
	private static final String DECLARED = """
		{"mods": [
			{"modid": "plainmod", "domains": [{"domain": "chunk", "name": "tile_entities", "mode": "transferable"}]}
		]}""";

	@Test
	void readsADeclarationFileItWasGiven(@TempDir Path directory) throws Exception {
		Path file = directory.resolve("state-domains.json");
		Files.writeString(file, DECLARED);

		ModStateDomains domains = ModStateDomains.load(file);

		assertNotNull(domains);
		assertEquals(List.of("chunk"), domains.declared("plainmod").stream().map(ModStateDomains.Domain::domain).toList());
	}

	@Test
	void anUnreadableFileIsAReasonRatherThanAnException(@TempDir Path directory) throws Exception {
		Path file = directory.resolve("state-domains.json");
		Files.writeString(file, DECLARED);
		Files.setPosixFilePermissions(file, java.util.Set.of());
		assumeTrue(!Files.isReadable(file), "a root test user can read a file with no permissions");

		ModStateDomains domains = ModStateDomains.load(file);

		assertNotNull(domains);
		assertTrue(domains.failure().orElseThrow().startsWith("state-domains.json is unreadable: "),
			"the reason is kept for the startup line: " + domains.failure());
	}

	@Test
	void aPathThatIsNotAFileDeclaresNothing(@TempDir Path directory) throws Exception {
		// A directory where the file belongs: there is nothing to read, so nothing is declared and every mod pins.
		Path directoryInsteadOfFile = Files.createDirectories(directory.resolve("state-domains.json"));

		ModStateDomains domains = ModStateDomains.load(directoryInsteadOfFile);

		assertNotNull(domains);
		assertEquals(List.of(), domains.mods().stream().toList());
		assertTrue(domains.failure().isEmpty());
	}

	@Test
	void aFileThatIsNotAnObjectIsAReasonRatherThanAnEmptyDeclaration() {
		ModStateDomains domains = ModStateDomains.parse("[]");

		assertEquals("state-domains.json is not an object", domains.failure().orElseThrow());
	}

	@Test
	void aModTheFileDoesNotDeclareHasNoDomains() {
		assertEquals(List.of(), ModStateDomains.parse(DECLARED).declared("unknownmod"));
	}

	@Test
	void aFailedFilePinsEveryChunkWhateverTheMod() {
		ModStateDomains domains = ModStateDomains.broken("state-domains.json is invalid");

		assertFalse(domains.answerFor(java.util.Set.of("plainmod")).transferable());
	}
}
