package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import gladiatorsarius.coworld.common.inputsync.InputSequencer;
import gladiatorsarius.coworld.common.inputsync.InputWatermark;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.deltasync.BaselineInputFloors.*;
import static gladiatorsarius.coworld.common.cyclesync.CompletedCycles.*;
import static org.junit.jupiter.api.Assertions.*;

class BaselineInputFloorsTest {
	private static final UUID SESSION = new UUID(0, 1);
	private static final UUID NEXT_SESSION = new UUID(0, 2);
	private static final UUID CAUSE = new UUID(1, 1);
	private static final UUID OTHER_CAUSE = new UUID(1, 2);
	private static final History HISTORY = new History("minecraft:overworld", new UUID(0, 3));
	private static final Chunk A = new Chunk("minecraft:overworld", 0, 0);
	private static final Chunk B = new Chunk("minecraft:overworld", 1, 0);
	private static final String A_TARGET = "minecraft:overworld:0,0";
	private static final String B_TARGET = "minecraft:overworld:1,0";
	private static final long GENERATION = 7;

	@Test
	void explicitZeroFloorIsProjectedAndAcceptedByTheBaseline() {
		var baseline = oneChunk(0);
		var result = BaselineInputFloors.project(baseline, List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 0)));
		var floors = assertInstanceOf(Projected.class, result).floors();
		assertEquals(Map.of(A, 0L), floors);
		assertEquals(baseline, receiver(baseline, floors).installed());
	}

	@Test
	void absentWatermarkIsRefusedInsteadOfBecomingZero() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(A, A_TARGET)), Map.of());
		assertEquals(Refusal.MISSING_WATERMARK, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesABaselineChunkWithoutAnExpectation() {
		var result = BaselineInputFloors.project(twoChunks(0, 0), List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 0)));
		assertEquals(Refusal.MISSING_EXPECTATION, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesAnExpectationForAChunkOutsideTheBaseline() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(B, B_TARGET)),
			Map.of(B_TARGET, watermark(B_TARGET, SESSION, GENERATION, 0)));
		assertEquals(Refusal.UNEXPECTED_CHUNK, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesTwoExpectationsForOneChunk() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(A, A_TARGET), expect(A, B_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 0), B_TARGET, watermark(B_TARGET, SESSION, GENERATION, 0)));
		assertEquals(Refusal.DUPLICATE_EXPECTATION, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesOneTargetForTwoBaselineChunks() {
		var result = BaselineInputFloors.project(twoChunks(0, 0), List.of(expect(A, A_TARGET), expect(B, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 0)));
		assertEquals(Refusal.REUSED_TARGET, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesAWatermarkForAnotherTarget() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(B_TARGET, SESSION, GENERATION, 0)));
		assertEquals(Refusal.FOREIGN_TARGET, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesAWatermarkFromAnotherOwnerSession() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, NEXT_SESSION, GENERATION, 0)));
		assertEquals(Refusal.FOREIGN_SESSION, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesAWatermarkFromAnOlderGeneration() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION - 1, 0)));
		assertEquals(Refusal.STALE_GENERATION, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void refusesTheScopeThatReplacedTheExpectedOne() {
		var result = BaselineInputFloors.project(oneChunk(0), List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION + 1, 3)));
		assertEquals(Refusal.AHEAD_GENERATION, assertInstanceOf(Refused.class, result).refusal());
	}

	@Test
	void priorScopeFloorComesFromTheNamedScopeNotTheBaselineFrontier() {
		var baseline = oneChunk(5);
		var prior = new Expectation<>(A, A_TARGET, SESSION, GENERATION - 1);
		var result = BaselineInputFloors.project(baseline, List.of(prior),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION - 1, 2)));
		assertEquals(Map.of(A, 2L), assertInstanceOf(Projected.class, result).floors());
	}

	@Test
	void priorAndNextSessionScopesAreValidatedAgainstTheirOwnWatermarks() {
		var baseline = oneChunk(2);
		var prior = new Expectation<>(A, A_TARGET, SESSION, GENERATION - 1);
		assertEquals(Map.of(A, 2L), assertInstanceOf(Projected.class, BaselineInputFloors.project(baseline, List.of(prior),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION - 1, 2)))).floors());
		assertEquals(Refusal.FOREIGN_SESSION, assertInstanceOf(Refused.class, BaselineInputFloors.project(baseline, List.of(prior),
			Map.of(A_TARGET, watermark(A_TARGET, NEXT_SESSION, GENERATION, 2)))).refusal());

		var next = new Expectation<>(A, A_TARGET, NEXT_SESSION, GENERATION);
		assertEquals(Map.of(A, 2L), assertInstanceOf(Projected.class, BaselineInputFloors.project(baseline, List.of(next),
			Map.of(A_TARGET, watermark(A_TARGET, NEXT_SESSION, GENERATION, 2)))).floors());
	}

	@Test
	void groupOnlyBaselineProjectsAnEmptyFloorMap() {
		var baseline = Map.of(HISTORY, new Frontier(GENERATION, 10, Map.of(), Set.of(new UUID(0, 5))));
		var result = BaselineInputFloors.project(baseline, List.of(), Map.of());
		assertEquals(Map.of(), assertInstanceOf(Projected.class, result).floors());
	}

	@Test
	void projectingLeavesTheSequencerUntouched() {
		var scope = new InputScope<>(A_TARGET, SESSION, GENERATION);
		var sequencer = new InputSequencer<String, String>(scope);
		sequencer.submit(CAUSE, "place");
		sequencer.submit(OTHER_CAUSE, "break");
		assertTrue(sequencer.acknowledge(new InputWatermark<>(scope, 1)));

		var result = BaselineInputFloors.project(oneChunk(1), List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, sequencer.acknowledged()));

		assertEquals(Map.of(A, 1L), assertInstanceOf(Projected.class, result).floors());
		assertEquals(new InputWatermark<>(scope, 1), sequencer.acknowledged());
		assertEquals(List.of(OTHER_CAUSE), sequencer.replay(scope).stream().map(d -> d.cause()).toList());
	}

	@Test
	void projectedFloorAcceptsTheInstalledBaseline() {
		var baseline = twoChunks(2, 0);
		var result = BaselineInputFloors.project(baseline, List.of(expect(A, A_TARGET), expect(B, B_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 2), B_TARGET, watermark(B_TARGET, SESSION, GENERATION, 0)));
		var floors = assertInstanceOf(Projected.class, result).floors();
		assertEquals(Map.of(A, 2L, B, 0L), floors);
		assertEquals(baseline, receiver(baseline, floors).installed());
	}

	@Test
	void projectedFloorRefusesARegressingBaselineBoundary() {
		var baseline = oneChunk(1);
		var result = BaselineInputFloors.project(baseline, List.of(expect(A, A_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 2)));
		var floors = assertInstanceOf(Projected.class, result).floors();
		assertEquals(Map.of(A, 2L), floors);
		assertFalse(receiver(oneChunk(2), Map.of(A, 2L)).baselineIncludesAcknowledgedInputs(baseline, floors));
		assertThrows(IllegalArgumentException.class, () -> receiver(baseline, floors));
	}

	@Test
	void mixedGenerationWatermarksRefuseTheWholeBaseline() {
		var result = BaselineInputFloors.project(twoChunks(2, 2), List.of(expect(A, A_TARGET), expect(B, B_TARGET)),
			Map.of(A_TARGET, watermark(A_TARGET, SESSION, GENERATION, 2), B_TARGET, watermark(B_TARGET, SESSION, GENERATION - 1, 2)));
		assertEquals(Refusal.STALE_GENERATION, assertInstanceOf(Refused.class, result).refusal());
	}

	private static CompletedCycles receiver(Map<History, Frontier> baseline, Map<Chunk, Long> floors) {
		return new CompletedCycles(SESSION, 0, baseline, Set.of(), floors, 100, 5, 8, 1024);
	}

	private static Expectation<String> expect(Chunk chunk, String target) {
		return new Expectation<>(chunk, target, SESSION, GENERATION);
	}

	private static InputWatermark<String> watermark(String target, UUID session, long generation, long applied) {
		return new InputWatermark<>(new InputScope<>(target, session, generation), applied);
	}

	private static Map<History, Frontier> oneChunk(long input) {
		return Map.of(HISTORY, new Frontier(GENERATION, 10, Map.of(A, new Boundary(4, input)), Set.of()));
	}

	private static Map<History, Frontier> twoChunks(long inputA, long inputB) {
		return Map.of(HISTORY, new Frontier(GENERATION, 10,
			Map.of(A, new Boundary(4, inputA), B, new Boundary(6, inputB)), Set.of()));
	}
}
