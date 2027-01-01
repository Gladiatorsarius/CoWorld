package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Change;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.cyclesync.CycleEnvelopeCodec;
import gladiatorsarius.coworld.common.hash.FixedChunkCycleFacts.ScopeState;
import gladiatorsarius.coworld.common.hash.ResidentOutputCycleFacts.Facts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeltaProducerTest {
	private static final History HISTORY = new History("minecraft:overworld", new UUID(0, 3));
	private static final History OTHER_HISTORY = new History("minecraft:overworld", new UUID(0, 4));
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final long GENERATION = 7;
	private static final long TICK = 4;
	private static final byte[] PAYLOAD = {9, 9};

	private static Map<History, Frontier> previous() {
		return Map.of(HISTORY, new Frontier(GENERATION, TICK,
			Map.of(A, new Boundary(0, 0), B, new Boundary(3, 0)), Set.of()));
	}

	private static Map<History, Frontier> previous(History history) {
		return Map.of(history, new Frontier(GENERATION, TICK,
			Map.of(A, new Boundary(0, 0), B, new Boundary(3, 0)), Set.of()));
	}

	private static List<Facts> rows() {
		return List.of(new Facts(HISTORY, A, GENERATION, TICK + 1, new Boundary(1, 0), true),
			new Facts(HISTORY, B, GENERATION, TICK + 1, new Boundary(3, 0), false));
	}

	private static List<Change> changes() {
		return List.of(new Change(A, GENERATION, TICK + 1, 0, PAYLOAD));
	}

	private static DeltaProducer producer(ResendHistory history) {
		return new DeltaProducer(new CycleEnvelopeCodec(), history);
	}

	@Test
	void emitsTheNextCycleAndAdvancesTheSequence() {
		var producer = producer(new ResendHistory(200, 64_000_000));
		var produced = producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10).orElseThrow();
		assertEquals(1, produced.sequence());
		assertTrue(produced.retained());
		assertEquals(2, producer.nextSequence());
	}

	@Test
	void refusesASecondCycleForTheSameFrontier() {
		var producer = producer(new ResendHistory(200, 64_000_000));
		producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10);
		assertTrue(producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 11).isEmpty());
	}

	@Test
	void refusesAFrontierFromAnotherScope() {
		var producer = producer(new ResendHistory(200, 64_000_000));
		producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10);
		assertTrue(producer.produce(ScopeState.FIXED_ACTIVE, previous(OTHER_HISTORY), rows(), changes(), 0, 11).isEmpty());
	}

	@Test
	void adoptsTheInstalledBaselineAfterResync() {
		var producer = producer(new ResendHistory(200, 64_000_000));
		producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10);
		var installed = Map.of(HISTORY, new Frontier(GENERATION, 10,
			Map.of(A, new Boundary(1, 0), B, new Boundary(3, 0)), Set.of()));
		producer.resync(installed);
		var produced = producer.produce(ScopeState.FIXED_ACTIVE, installed, List.of(
			new Facts(HISTORY, A, GENERATION, 11, new Boundary(2, 0), true),
			new Facts(HISTORY, B, GENERATION, 11, new Boundary(3, 0), false)),
			List.of(new Change(A, GENERATION, 11, 1, PAYLOAD)), 0, 11).orElseThrow();
		assertEquals(2, produced.sequence());
	}

	@Test
	void keepsTheSequenceWhenTheRowsDoNotCoverTheScope() {
		var producer = producer(new ResendHistory(200, 64_000_000));
		var partial = List.of(new Facts(HISTORY, A, GENERATION, TICK + 1, new Boundary(1, 0), true));
		assertTrue(producer.produce(ScopeState.FIXED_ACTIVE, previous(), partial, changes(), 0, 10).isEmpty());
		assertEquals(1, producer.nextSequence());
	}

	@Test
	void keepsTheBytesWhenTheHistoryRefusesRetention() {
		var producer = producer(new ResendHistory(200, 1));
		var produced = producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10).orElseThrow();
		assertFalse(produced.retained());
		assertTrue(produced.encoded().length > 0);
	}

	@Test
	void indexesOnlyTheChangedChunkForResend() {
		var history = new ResendHistory(200, 64_000_000);
		producer(history).produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10);
		assertTrue(history.resend(A, 0, 1, 10).isPresent());
		assertTrue(history.resend(B, 0, 1, 10).isEmpty());
	}

	@Test
	void rejectsANegativeBookkeepingCost() {
		var producer = producer(new ResendHistory(200, 64_000_000));
		assertThrows(IllegalArgumentException.class,
			() -> producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), -1, 10));
	}

	@Test
	void aCycleWithNoBookkeepingCostAtTickZeroIsAccepted() {
		var producer = new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(200, 64_000_000));

		assertTrue(producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 0).isPresent());
	}

	@Test
	void aNegativeBookkeepingCostIsRefused() {
		var producer = new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(200, 64_000_000));

		assertThrows(IllegalArgumentException.class,
			() -> producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), -1, 0));
	}

	@Test
	void theLargestBookkeepingCostThatStillFitsIsAccepted() {
		var codec = new CycleEnvelopeCodec();
		int encodedLength = new DeltaProducer(codec, new ResendHistory(200, 64_000_000))
			.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10).orElseThrow().encoded().length;
		var producer = new DeltaProducer(codec, new ResendHistory(200, 64_000_000));

		assertTrue(producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(),
			Long.MAX_VALUE - encodedLength, 10).isPresent());
	}

	@Test
	void theBookkeepingCostIsAddedToWhatTheHistoryAccounts() {
		// A cap of one byte: a cycle whose accounted bytes are the envelope plus nothing is evicted at once, while a
		// subtraction would leave it in place.
		var producer = new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(200, 1));

		var produced = producer.produce(ScopeState.FIXED_ACTIVE, previous(), rows(), changes(), 0, 10).orElseThrow();

		assertFalse(produced.retained(), "a cycle over the byte cap is not retained");
	}
}
