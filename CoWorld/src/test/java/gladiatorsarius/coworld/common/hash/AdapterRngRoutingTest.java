package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.log.CoWorldLog;
import gladiatorsarius.coworld.logcapture.CapturedLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The routing counters behind the {@code [adapter] rng routing} line: nothing is counted while debug is off, and a
 * flushed tick starts the next one from zero.
 */
class AdapterRngRoutingTest {
	@AfterEach
	void restoreLogLevel() {
		CoWorldLog.configure("info");
		AdapterRngRouting.reset();
	}

	@Test
	void nothingIsCountedWhileDebugIsOff() {
		CoWorldLog.configure("info");
		AdapterRngRouting.routed();
		AdapterRngRouting.unscoped();
		AdapterRngRouting.tick(1L);
		assertArrayEquals(new int[] {0, 0}, AdapterRngRouting.counts(),
			"a disabled debug level must leave the counters untouched");
	}

	@Test
	void aFlushedTickStartsTheNextOneFromZero() {
		CoWorldLog.configure("debug");
		AdapterRngRouting.routed();
		AdapterRngRouting.routed();
		AdapterRngRouting.unscoped();
		assertArrayEquals(new int[] {2, 1}, AdapterRngRouting.counts(),
			"two routed draws and one unscoped draw must be counted as they happened");
		AdapterRngRouting.tick(7L);
		assertArrayEquals(new int[] {0, 0}, AdapterRngRouting.counts(),
			"a flushed tick must not be counted again on the next one");
	}

	@Test
	void aRoutedOnlyTickIsFlushedAndStartsOver() {
		CoWorldLog.configure("debug");
		AdapterRngRouting.routed();
		AdapterRngRouting.tick(7L);
		assertArrayEquals(new int[] {0, 0}, AdapterRngRouting.counts(),
			"a tick that routed draws and left nothing unscoped must still be flushed");
	}

	@Test
	void anUnscopedOnlyTickIsFlushedAndStartsOver() {
		CoWorldLog.configure("debug");
		AdapterRngRouting.unscoped();
		AdapterRngRouting.tick(7L);
		assertArrayEquals(new int[] {0, 0}, AdapterRngRouting.counts(),
			"a tick that stayed unscoped and routed nothing must still be flushed");
	}

	@Test
	void aFlushedTickWritesTheRoutingLineAndAnIdleOneWritesNothing() {
		CoWorldLog.configure("debug");
		try (var capture = CapturedLog.attach("CoWorldCommon")) {
			AdapterRngRouting.tick(6L);
			assertTrue(capture.lines().isEmpty(), "an idle tick must write no line: " + capture.lines());
			AdapterRngRouting.routed();
			AdapterRngRouting.routed();
			AdapterRngRouting.unscoped();
			AdapterRngRouting.tick(7L);
			assertEquals("INFO [adapter] rng routing tick=7 routed=2 unscoped=1",
				capture.lines().getFirst().toString(), "the line carries the level's game time and both counts");
		}
	}

	@Test
	void anIdleTickKeepsNothingForLater() {
		CoWorldLog.configure("debug");
		AdapterRngRouting.tick(7L);
		AdapterRngRouting.routed();
		AdapterRngRouting.tick(8L);
		assertArrayEquals(new int[] {0, 0}, AdapterRngRouting.counts(),
			"the second tick must start from zero after the first flushed the one draw");
	}
}
