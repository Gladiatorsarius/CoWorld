package gladiatorsarius.coworld.server.config;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModStateDomainsTest {
	private static final String DECLARED = """
		{"mods": [
			{"modid": "plainmod", "domains": [{"domain": "chunk", "name": "tile_entities", "mode": "transferable"}]},
			{"modid": "sharedmod", "domains": [{"domain": "world", "name": "scoreboard", "mode": "server_owned"}]},
			{"modid": "brokenmod", "domains": [{"domain": "entity", "name": "ai", "mode": "unsupported"}]}
		]}""";

	@Test
	void anUndeclaredModPinsTheChunk() {
		var domains = ModStateDomains.parse(DECLARED);

		var verdict = domains.answerFor(Set.of("minecraft", "unknownmod"));

		assertFalse(verdict.transferable());
		assertEquals("undeclared mod unknownmod", verdict.reason());
	}

	@Test
	void aDeclaredTransferableModDoesNotPin() {
		var verdict = ModStateDomains.parse(DECLARED).answerFor(Set.of("minecraft", "plainmod"));

		assertTrue(verdict.transferable());
		assertFalse(verdict.serverOwned());
	}

	@Test
	void anUnsupportedDomainPinsTheChunk() {
		var verdict = ModStateDomains.parse(DECLARED).answerFor(Set.of("plainmod", "brokenmod"));

		assertFalse(verdict.transferable());
		assertEquals("unsupported domain brokenmod:ai", verdict.reason());
	}

	@Test
	void aServerOwnedDomainDoesNotPinButIsReported() {
		var verdict = ModStateDomains.parse(DECLARED).answerFor(Set.of("sharedmod"));

		assertTrue(verdict.transferable());
		assertTrue(verdict.serverOwned());
	}

	@Test
	void vanillaAndCoworldNeedNoDeclaration() {
		var verdict = ModStateDomains.empty().answerFor(Set.of("minecraft", "coworld"));

		assertTrue(verdict.transferable());
	}

	@Test
	void anEmptyFileDeclaresNothingAndModsPin() {
		var verdict = ModStateDomains.parse("{\"mods\": []}").answerFor(Set.of("plainmod"));

		assertFalse(verdict.transferable());
	}

	@Test
	void aMalformedFileFailsClosedForEveryChunk() {
		var domains = ModStateDomains.parse("{\"mods\": [{\"modid\": \"plainmod\"");

		assertTrue(domains.failure().isPresent());
		assertFalse(domains.answerFor(Set.of("minecraft")).transferable());
		assertFalse(domains.answerFor(Set.of("plainmod")).transferable());
	}

	@Test
	void aFileWithoutAModsArrayFailsClosed() {
		var domains = ModStateDomains.parse("{\"declared\": []}");

		assertTrue(domains.failure().isPresent());
		assertFalse(domains.answerFor(Set.of()).transferable());
	}

	@Test
	void anUnknownModeFailsClosed() {
		var domains = ModStateDomains.parse("""
			{"mods": [{"modid": "m", "domains": [{"domain": "chunk", "name": "n", "mode": "maybe"}]}]}""");

		assertTrue(domains.failure().isPresent());
	}

	@Test
	void aModDeclaredTwiceFailsClosed() {
		var domains = ModStateDomains.parse("""
			{"mods": [
				{"modid": "m", "domains": [{"domain": "chunk", "name": "n", "mode": "transferable"}]},
				{"modid": "m", "domains": [{"domain": "chunk", "name": "n", "mode": "transferable"}]}
			]}""");

		assertTrue(domains.failure().isPresent());
	}

	@Test
	void aModWithoutDomainsFailsClosed() {
		var domains = ModStateDomains.parse("{\"mods\": [{\"modid\": \"m\", \"domains\": []}]}");

		assertTrue(domains.failure().isPresent());
	}

	@Test
	void aMissingFileDeclaresNothing() {
		var domains = ModStateDomains.load(java.nio.file.Path.of("/nonexistent/coworld/state-domains.json"));

		assertTrue(domains.failure().isEmpty());
		assertTrue(domains.mods().isEmpty());
		assertFalse(domains.answerFor(Set.of("plainmod")).transferable());
	}

	@Test
	void aDeclaredFileNamesItsMods() {
		assertEquals(Set.of("plainmod", "sharedmod", "brokenmod"), ModStateDomains.parse(DECLARED).mods());
	}
}
