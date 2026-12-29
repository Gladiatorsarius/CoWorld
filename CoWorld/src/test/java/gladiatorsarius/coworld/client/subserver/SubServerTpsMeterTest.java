package gladiatorsarius.coworld.client.subserver;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SubServerTpsMeterTest {
	@Test
	void reportsTwentyTicksPerSecondForAFullWindow() {
		SubServerTpsMeter meter = new SubServerTpsMeter(100);

		Optional<SubServerTpsMeter.Sample> sample = Optional.empty();
		for (int tick = 0; tick <= 100; tick++) {
			sample = meter.tick(tick * 50_000_000L);
		}

		assertEquals(100, sample.orElseThrow().completedTicks());
		assertEquals(5_000_000_000L, sample.orElseThrow().elapsedNanos());
		assertEquals(20, sample.orElseThrow().ticksPerSecond());
	}

	@Test
	void reportsNothingBeforeTheWindowCloses() {
		SubServerTpsMeter meter = new SubServerTpsMeter(2);

		assertTrue(meter.tick(0).isEmpty());
		assertTrue(meter.tick(50_000_000L).isEmpty());
	}

	@Test
	void reportsASlowWindow() {
		SubServerTpsMeter meter = new SubServerTpsMeter(20);

		Optional<SubServerTpsMeter.Sample> sample = Optional.empty();
		for (int tick = 0; tick <= 20; tick++) {
			sample = meter.tick(tick * 100_000_000L);
		}

		assertEquals(10, sample.orElseThrow().ticksPerSecond());
	}

	@Test
	void startsANewWindowAfterASample() {
		SubServerTpsMeter meter = new SubServerTpsMeter(1);
		meter.tick(0);

		assertEquals(1, meter.tick(1_000_000_000L).orElseThrow().completedTicks());
		SubServerTpsMeter.Sample second = meter.tick(2_000_000_000L).orElseThrow();
		assertEquals(1_000_000_000L, second.elapsedNanos());
		assertEquals(1, second.completedTicks(), "the new window counts its own ticks, not the last window's");
	}

	@Test
	void theWindowStartsAtTheFirstTicksTimestamp() {
		SubServerTpsMeter meter = new SubServerTpsMeter(1);

		assertTrue(meter.tick(7_000_000_000L).isEmpty());

		SubServerTpsMeter.Sample sample = meter.tick(8_000_000_000L).orElseThrow();

		assertEquals(1_000_000_000L, sample.elapsedNanos(),
			"the window's clock starts on its first tick, not at zero");
		assertEquals(1, sample.ticksPerSecond());
	}

	@Test
	void reportsNoRateWithoutElapsedTime() {
		SubServerTpsMeter meter = new SubServerTpsMeter(1);
		meter.tick(0);

		assertEquals(0, meter.tick(0).orElseThrow().ticksPerSecond());
	}

	@Test
	void rejectsAnEmptyWindow() {
		assertThrows(IllegalArgumentException.class, () -> new SubServerTpsMeter(0));
	}
}
