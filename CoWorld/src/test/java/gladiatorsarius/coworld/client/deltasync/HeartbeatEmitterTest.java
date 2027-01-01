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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeartbeatEmitterTest {
	private static final History HISTORY = new History("minecraft:overworld", new UUID(0, 3));
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final long GENERATION = 7;
	private static final long TICK = 4;
	private static final byte[] PAYLOAD = {9, 9};

	private static Map<History, Frontier> previous() {
		return Map.of(HISTORY, new Frontier(GENERATION, TICK,
			Map.of(A, new Boundary(0, 0), B, new Boundary(3, 0)), Set.of()));
	}

	private static List<Facts> rows(boolean aChanged) {
		return List.of(new Facts(HISTORY, A, GENERATION, TICK + 1, new Boundary(aChanged ? 1 : 0, 0), aChanged),
			new Facts(HISTORY, B, GENERATION, TICK + 1, new Boundary(3, 0), false));
	}

	private static List<Change> changes() {
		return List.of(new Change(A, GENERATION, TICK + 1, 0, PAYLOAD));
	}

	private static HeartbeatEmitter emitter() {
		return new HeartbeatEmitter(new DeltaProducer(new CycleEnvelopeCodec(), new ResendHistory(200, 64_000_000)));
	}

	@Test
	void emitsOneHeartbeatCarryingTheCycleRecords() {
		var emitted = emitter().emit(ScopeState.FIXED_ACTIVE, previous(), rows(true), changes(), 0, 10).orElseThrow();
		assertEquals(1, emitted.sequence());
		assertTrue(emitted.bundled());
	}

	@Test
	void emitsTheHeartbeatAloneWhenNothingChanged() {
		var emitted = emitter().emit(ScopeState.FIXED_ACTIVE, previous(), rows(false), List.of(), 0, 10).orElseThrow();
		assertFalse(emitted.bundled());
		assertTrue(emitted.encoded().length > 0);
	}

	@Test
	void refusesASecondHeartbeatForTheSameCycle() {
		var emitter = emitter();
		emitter.emit(ScopeState.FIXED_ACTIVE, previous(), rows(true), changes(), 0, 10);
		assertTrue(emitter.emit(ScopeState.FIXED_ACTIVE, previous(), rows(true), changes(), 0, 11).isEmpty());
	}

	@Test
	void retransmitsTheEmittedBytesWithoutAnotherCycle() {
		var emitter = emitter();
		var emitted = emitter.emit(ScopeState.FIXED_ACTIVE, previous(), rows(true), changes(), 0, 10).orElseThrow();
		assertArrayEquals(emitted.encoded(), emitter.retransmit().orElseThrow());
		assertEquals(1, emitter.lastSequence());
	}

	@Test
	void hasNothingToRetransmitBeforeTheFirstHeartbeat() {
		assertTrue(emitter().retransmit().isEmpty());
	}

	@Test
	void reportsNoHeartbeatForARefusedCycle() {
		var emitter = emitter();
		var partial = List.of(new Facts(HISTORY, A, GENERATION, TICK + 1, new Boundary(1, 0), true));
		assertTrue(emitter.emit(ScopeState.FIXED_ACTIVE, previous(), partial, changes(), 0, 10).isEmpty());
		assertEquals(0, emitter.lastSequence());
	}

	@Test
	void adoptingAFrontierLetsACycleStepFromItAgain() {
		// A driver whose tick produced nothing hands the frontier it still stands on back in, or every later cycle is
		// refused as an offer from a frontier the producer already left.
		var emitter = emitter();
		emitter.emit(ScopeState.FIXED_ACTIVE, previous(), rows(true), changes(), 0, 10).orElseThrow();

		assertTrue(emitter.emit(ScopeState.FIXED_ACTIVE, previous(), rows(false), List.of(), 0, 11).isEmpty(),
			"the producer stands on the frontier it emitted, not on the one the caller still holds");

		emitter.adopt(previous());

		assertTrue(emitter.emit(ScopeState.FIXED_ACTIVE, previous(), rows(false), List.of(), 0, 12).isPresent());
	}
}
