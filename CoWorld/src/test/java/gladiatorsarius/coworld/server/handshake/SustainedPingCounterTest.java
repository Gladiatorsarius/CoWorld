package gladiatorsarius.coworld.server.handshake;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SustainedPingCounterTest {
	private static final int INTERVAL = 20;

	@Test
	void aSampleAtTheCapKeepsTheCountAtZero() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);

		assertFalse(counter.record(70));
		assertEquals(0, counter.ticksAbove());
	}

	@Test
	void aZeroCapCountsEveryPositiveSample() {
		SustainedPingCounter counter = new SustainedPingCounter(0, 100, INTERVAL);

		counter.record(1);

		assertEquals(INTERVAL, counter.ticksAbove());
	}

	@Test
	void samplesAboveTheCapAddOneIntervalEach() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);

		counter.record(71);
		counter.record(200);

		assertEquals(40, counter.ticksAbove());
	}

	@Test
	void theSampleThatReachesTheThresholdReportsIt() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);
		counter.record(71);
		counter.record(71);
		counter.record(71);
		counter.record(71);

		assertTrue(counter.record(71));
		assertEquals(100, counter.ticksAbove());
	}

	@Test
	void laterHighSamplesDoNotReportAgain() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);
		for (int i = 0; i < 5; i++) counter.record(71);

		assertFalse(counter.record(71));
		assertEquals(100, counter.ticksAbove());
	}

	@Test
	void aLowSampleResetsAndAllowsANewReport() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);
		for (int i = 0; i < 5; i++) counter.record(71);
		counter.record(20);

		assertEquals(0, counter.ticksAbove());
		assertFalse(counter.record(71));
		assertEquals(20, counter.ticksAbove());
	}

	@Test
	void resetClearsTheCount() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);
		counter.record(500);

		counter.reset();

		assertEquals(0, counter.ticksAbove());
	}

	@Test
	void reportsTheConfiguredThreshold() {
		assertEquals(100, new SustainedPingCounter(70, 100, INTERVAL).thresholdTicks());
	}

	@Test
	void rejectsANonPositiveThreshold() {
		assertThrows(IllegalArgumentException.class, () -> new SustainedPingCounter(70, 0, INTERVAL));
	}

	@Test
	void rejectsANonPositiveInterval() {
		assertThrows(IllegalArgumentException.class, () -> new SustainedPingCounter(70, 100, 0));
	}

	@Test
	void rejectsANegativeCap() {
		assertThrows(IllegalArgumentException.class, () -> new SustainedPingCounter(-1, 100, INTERVAL));
	}

	@Test
	void countsEveryCompletedSampleSoAClearCountIsEvidenceOfAClearPing() {
		SustainedPingCounter counter = new SustainedPingCounter(70, 100, INTERVAL);

		assertEquals(0, counter.samples(), "no sample is not evidence of a clear ping");
		counter.record(70);
		counter.record(200);
		counter.record(10);

		assertEquals(3, counter.samples());
	}
}
