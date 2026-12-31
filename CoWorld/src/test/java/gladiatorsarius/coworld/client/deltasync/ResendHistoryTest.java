package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CycleResendHistory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResendHistoryTest {
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final byte[] BATCH = {1, 2, 3, 4};

	private static ResendHistory history() {
		return new ResendHistory(200, 64_000_000);
	}

	private static List<Long> sequences(List<CycleResendHistory.Batch> batches) {
		return batches.stream().map(CycleResendHistory.Batch::sequence).toList();
	}

	@Test
	void resendsTheCyclesCarryingTheRequestedVersions() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		history.retain(2, Map.of(A, 2L), BATCH, BATCH.length, 1);
		assertEquals(List.of(1L, 2L), sequences(history.resend(A, 0, 2, 2).orElseThrow()));
	}

	@Test
	void includesACycleThatChangedNothingBetweenThem() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		history.retain(2, Map.of(), BATCH, BATCH.length, 1);
		history.retain(3, Map.of(A, 2L), BATCH, BATCH.length, 2);
		assertEquals(List.of(1L, 2L, 3L), sequences(history.resend(A, 0, 2, 3).orElseThrow()));
	}

	@Test
	void resendsOnlyTheVersionsAfterTheInstalledOne() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		history.retain(2, Map.of(A, 2L), BATCH, BATCH.length, 1);
		assertEquals(List.of(2L), sequences(history.resend(A, 1, 2, 2).orElseThrow()));
	}

	@Test
	void refusesAVersionThisProducerNeverProduced() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		assertTrue(history.resend(A, 0, 2, 1).isEmpty());
	}

	@Test
	void ignoresAnotherChunksVersions() {
		var history = history();
		history.retain(1, Map.of(B, 5L), BATCH, BATCH.length, 0);
		assertTrue(history.resend(A, 0, 1, 1).isEmpty());
	}

	@Test
	void refusesARangeWhoseCyclesAreNoLongerRetained() {
		var history = new ResendHistory(5, 64_000_000);
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		history.retain(2, Map.of(A, 2L), BATCH, BATCH.length, 1);
		history.advanceClock(10);
		assertTrue(history.resend(A, 0, 2, 10).isEmpty());
	}

	@Test
	void dropsAnEvictedCycleFromTheIndex() {
		var history = new ResendHistory(5, 64_000_000);
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		history.retain(2, Map.of(A, 2L), BATCH, BATCH.length, 4);
		history.advanceClock(6);
		assertEquals(1, history.indexedCycles());
	}

	@Test
	void doesNotIndexABatchTheHistoryRefused() {
		var history = new ResendHistory(200, 10);
		assertFalse(history.retain(1, Map.of(A, 1L), BATCH, 11, 0));
		assertEquals(0, history.indexedCycles());
	}

	@Test
	void rejectsARangeThatDoesNotAdvance() {
		var history = history();
		assertThrows(IllegalArgumentException.class, () -> history.resend(A, 2, 2, 0));
	}

	@Test
	void rejectsAProducedVersionBelowOne() {
		var history = history();
		assertThrows(IllegalArgumentException.class, () -> history.retain(1, Map.of(A, 0L), BATCH, BATCH.length, 0));
	}

	@Test
	void aVersionRangeThatEndsWhereItStartsIsRefused() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);

		var refused = assertThrows(IllegalArgumentException.class, () -> history.resend(A, 1, 1, 1));

		assertEquals("invalid version range", refused.getMessage());
	}

	@Test
	void aRetainAdvancesTheClockSoAnOldCycleExpires() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);

		// maxAge is 200 ticks, so a retain this late evicts the first cycle as it advances the clock.
		history.retain(2, Map.of(A, 2L), BATCH, BATCH.length, 500);

		assertEquals(1, history.indexedCycles(), "the cycle past its age is gone from the index");
	}

	@Test
	void aResendAdvancesTheClockToo() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);
		history.retain(2, Map.of(A, 2L), BATCH, BATCH.length, 1);

		history.resend(A, 1, 2, 500);

		assertEquals(0, history.indexedCycles(), "a resend at a much later tick expires what it can no longer serve");
	}

	@Test
	void aNegativeStartVersionIsRefused() {
		var history = history();
		history.retain(1, Map.of(A, 1L), BATCH, BATCH.length, 0);

		assertThrows(IllegalArgumentException.class, () -> history.resend(A, -1, 2, 1));
	}
}
