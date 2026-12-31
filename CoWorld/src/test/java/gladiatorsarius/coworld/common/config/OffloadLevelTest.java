package gladiatorsarius.coworld.common.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OffloadLevelTest {
	/** The server writes this spelling into its config file and the docs publish it, so it cannot drift. */
	@Test
	void namesEachLevelWithTheSpellingItsConfigFileUses() {
		assertEquals("default", OffloadLevel.DEFAULT.configName());
		assertEquals("maximum", OffloadLevel.MAXIMUM.configName());
	}

	@Test
	void readsBothDocumentedSpellings() {
		assertEquals(OffloadLevel.DEFAULT, OffloadLevel.parse("default"));
		assertEquals(OffloadLevel.MAXIMUM, OffloadLevel.parse("maximum"));
	}

	/** A server that asked for a wider reach is never quietly given the narrower one. */
	@Test
	void refusesAValueTheDocsDoNotName() {
		assertThrows(IllegalArgumentException.class, () -> OffloadLevel.parse("everything"));
	}

	@Test
	void refusesAMissingValue() {
		assertThrows(IllegalArgumentException.class, () -> OffloadLevel.parse(null));
	}
}
