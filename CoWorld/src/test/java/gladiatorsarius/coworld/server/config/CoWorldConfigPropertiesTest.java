package gladiatorsarius.coworld.server.config;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The property readers {@link CoWorldConfig#load} builds a config from, driven directly.
 *
 * <p>Each one has a default the config's own call sites never exercise: every boolean setting defaults to
 * {@code false}, so the branch that returns the caller's default cannot be reached through a config file, and a
 * reader that ignored its default would look identical from the outside. Calling the readers with a default of the
 * other value is what makes that branch observable.
 */
class CoWorldConfigPropertiesTest {
	private static final List<String> DEFAULT_LIST = List.of("keep_me");

	@Test
	void aBooleanTheFileDoesNotSetKeepsTheDefaultItWasGiven() {
		assertEquals(true, CoWorldConfig.booleanProperty(new Properties(), "player_freeze_enabled", true));
		assertEquals(false, CoWorldConfig.booleanProperty(new Properties(), "player_freeze_enabled", false));
	}

	@Test
	void aBooleanTheFileSetsOverridesTheDefault() {
		Properties properties = new Properties();
		properties.setProperty("player_freeze_enabled", "TRUE");

		assertEquals(true, CoWorldConfig.booleanProperty(properties, "player_freeze_enabled", false));
	}

	@Test
	void aBooleanThatIsNeitherTrueNorFalseIsRefused() {
		Properties properties = new Properties();
		properties.setProperty("player_freeze_enabled", "yes");

		assertThrows(IllegalArgumentException.class,
			() -> CoWorldConfig.booleanProperty(properties, "player_freeze_enabled", false));
	}

	@Test
	void aListTheFileDoesNotSetKeepsTheDefaultItWasGiven() {
		assertEquals(DEFAULT_LIST, CoWorldConfig.listProperty(new Properties(), "subserver_property_carry", DEFAULT_LIST));
	}

	@Test
	void aBlankListKeepsTheDefaultItWasGiven() {
		Properties properties = new Properties();
		properties.setProperty("subserver_property_carry", "   ");

		assertEquals(DEFAULT_LIST, CoWorldConfig.listProperty(properties, "subserver_property_carry", DEFAULT_LIST));
	}

	@Test
	void aListIsSplitTrimmedAndEmptiedOfBlankEntries() {
		Properties properties = new Properties();
		properties.setProperty("subserver_property_carry", " a , , b ");

		assertEquals(List.of("a", "b"),
			CoWorldConfig.listProperty(properties, "subserver_property_carry", DEFAULT_LIST));
	}

	@Test
	void aLongTheFileDoesNotSetKeepsTheDefaultItWasGiven() {
		assertEquals(7L, CoWorldConfig.longProperty(new Properties(), "resend_history_bytes", 7L, 1L, 10L));
	}

	@Test
	void aLongAtEitherBoundIsAccepted() {
		Properties low = new Properties();
		low.setProperty("resend_history_bytes", "1");
		Properties high = new Properties();
		high.setProperty("resend_history_bytes", "10");

		assertEquals(1L, CoWorldConfig.longProperty(low, "resend_history_bytes", 7L, 1L, 10L));
		assertEquals(10L, CoWorldConfig.longProperty(high, "resend_history_bytes", 7L, 1L, 10L));
	}

	@Test
	void aLongOneOutsideEitherBoundIsRefused() {
		Properties below = new Properties();
		below.setProperty("resend_history_bytes", "0");
		Properties above = new Properties();
		above.setProperty("resend_history_bytes", "11");

		assertThrows(IllegalArgumentException.class,
			() -> CoWorldConfig.longProperty(below, "resend_history_bytes", 7L, 1L, 10L));
		assertThrows(IllegalArgumentException.class,
			() -> CoWorldConfig.longProperty(above, "resend_history_bytes", 7L, 1L, 10L));
	}
}
