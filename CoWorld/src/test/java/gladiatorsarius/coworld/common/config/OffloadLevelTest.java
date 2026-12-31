package gladiatorsarius.coworld.common.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The two spellings {@code offload_level} has, and what an operator gets for anything else.
 *
 * <p>The spelling is written into the server's config file, so a constant that lost its name would still start a
 * server and silently accept a value no documented config uses. {@code docs/configs.md} is the other half of this
 * contract.
 */
class OffloadLevelTest {
	@Test
	void eachLevelKeepsTheSpellingTheConfigFileUses() {
		assertEquals("default", OffloadLevel.DEFAULT.configName());
		assertEquals("maximum", OffloadLevel.MAXIMUM.configName());
	}

	@Test
	void readsBothDocumentedSpellings() {
		assertEquals(OffloadLevel.DEFAULT, OffloadLevel.parse("default"));
		assertEquals(OffloadLevel.MAXIMUM, OffloadLevel.parse("maximum"));
	}

	@Test
	void refusesASpellingNoDocumentedConfigUses() {
		assertThrows(IllegalArgumentException.class, () -> OffloadLevel.parse("max"));
	}

	@Test
	void refusesAMissingValue() {
		assertThrows(IllegalArgumentException.class, () -> OffloadLevel.parse(null));
	}
}
