package gladiatorsarius.coworld.server.ownership;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Attempt;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Boundary;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Frontier;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

class StopAttemptBoundaryBindingTest {
	private static final Identifier OVERWORLD = Identifier.withDefaultNamespace("overworld");
	private static final Identifier NETHER = Identifier.withDefaultNamespace("the_nether");
	private static final ChunkPos WEST = new ChunkPos(-1, 4);
	private static final ChunkPos EAST = new ChunkPos(0, 4);
	private static final TransferUnit UNIT = new TransferUnit(OVERWORLD, Set.of(WEST, EAST));
	private static final SubServer ALICE = new SubServer(new UUID(0, 1));
	private static final long EPOCH = 5;
	private static final Map<ChunkPos, Long> GENERATIONS = Map.of(WEST, 4L, EAST, 7L);
	private static final Offer OFFER = new Offer(3, UNIT, INSTANCE, ALICE, GENERATIONS, 100);
	private static final Map<ChunkPos, Frontier> PRE_STOP = Map.of(WEST, new Frontier(30, 11), EAST, new Frontier(12, 2));
	private static final Boundary STOPPED = new Boundary(
			Map.of(WEST, new Frontier(31, 12), EAST, new Frontier(13, 3)), new UUID(0, 9));
	private static final FinalState EXPECTED = new FinalState(Map.of(WEST, 30L, EAST, 12L),
			new OwnershipLedger.Boundary(Map.of(WEST, new OwnershipLedger.Frontier(31, 12),
					EAST, new OwnershipLedger.Frontier(13, 3))), new UUID(0, 9));

	@Test
	void bindsTheExactOfferIntoATypedAttempt() {
		var binding = bound();

		assertEquals(OFFER, binding.offer());
		assertEquals(new Attempt(EPOCH, 3, UNIT, GENERATIONS), binding.attempt());
	}

	@Test
	void refusesANegativeEpoch() {
		assertTrue(StopAttemptBoundaryBinding.bind(OFFER, -1).isEmpty());
	}

	@Test
	void refusesANonPositiveOfferId() {
		assertTrue(StopAttemptBoundaryBinding.bind(new Offer(0, UNIT, INSTANCE, ALICE, GENERATIONS, 100), EPOCH).isEmpty());
	}

	@Test
	void refusesGenerationsThatMissAUnitMember() {
		var offer = new Offer(3, UNIT, INSTANCE, ALICE, Map.of(WEST, 4L), 100);

		assertTrue(StopAttemptBoundaryBinding.bind(offer, EPOCH).isEmpty());
	}

	@Test
	void refusesGenerationsOutsideTheUnit() {
		var offer = new Offer(3, new TransferUnit(OVERWORLD, Set.of(WEST)), INSTANCE, ALICE, GENERATIONS, 100);

		assertTrue(StopAttemptBoundaryBinding.bind(offer, EPOCH).isEmpty());
	}

	@Test
	void refusesANegativeGeneration() {
		var offer = new Offer(3, UNIT, INSTANCE, ALICE, Map.of(WEST, 4L, EAST, -1L), 100);

		assertTrue(StopAttemptBoundaryBinding.bind(offer, EPOCH).isEmpty());
	}

	@Test
	void captureRequiresEveryMember() {
		var binding = bound();

		assertFalse(binding.capturePreStop(Map.of(WEST, new Frontier(30, 11))));
		assertTrue(binding.projectStopped(binding.attempt(), STOPPED).isEmpty());
	}

	@Test
	void captureIsRecordedOnce() {
		var binding = captured();

		assertFalse(binding.capturePreStop(Map.of(WEST, new Frontier(40, 21), EAST, new Frontier(42, 22))));
		assertEquals(EXPECTED, binding.projectStopped(binding.attempt(), STOPPED).orElseThrow());
	}

	@Test
	void projectionNeedsACapturedPreStopFrontier() {
		var binding = bound();

		assertTrue(binding.projectStopped(binding.attempt(), STOPPED).isEmpty());
	}

	@Test
	void projectsTheObservedBoundaryIntoTheLedgerFinalState() {
		var binding = captured();

		assertEquals(EXPECTED, binding.projectStopped(binding.attempt(), STOPPED).orElseThrow());
	}

	@Test
	void refusesAFalseExtraTick() {
		var binding = captured();
		var boundary = new Boundary(Map.of(WEST, new Frontier(32, 13), EAST, new Frontier(13, 3)), new UUID(0, 9));

		assertTrue(binding.projectStopped(binding.attempt(), boundary).isEmpty());
	}

	@Test
	void refusesABoundaryRecordedUnderAnotherEpoch() {
		var binding = captured();

		assertTrue(binding.projectStopped(new Attempt(EPOCH + 1, 3, UNIT, GENERATIONS), STOPPED).isEmpty());
	}

	@Test
	void refusesABoundaryRecordedUnderAnotherAttemptId() {
		var binding = captured();

		assertTrue(binding.projectStopped(new Attempt(EPOCH, 4, UNIT, GENERATIONS), STOPPED).isEmpty());
	}

	@Test
	void refusesABoundaryRecordedUnderAnotherUnit() {
		var binding = captured();
		var other = new Attempt(EPOCH, 3, new TransferUnit(NETHER, Set.of(WEST, EAST)), GENERATIONS);

		assertTrue(binding.projectStopped(other, STOPPED).isEmpty());
	}

	@Test
	void refusesABoundaryRecordedUnderOtherGenerations() {
		var binding = captured();

		assertTrue(binding.projectStopped(new Attempt(EPOCH, 3, UNIT, Map.of(WEST, 4L, EAST, 8L)), STOPPED).isEmpty());
	}

	@Test
	void refusesABoundaryThatMissesAMember() {
		var binding = captured();
		var boundary = new Boundary(Map.of(WEST, new Frontier(31, 12)), new UUID(0, 9));

		assertTrue(binding.projectStopped(binding.attempt(), boundary).isEmpty());
	}

	@Test
	void refusesAVersionRegression() {
		var binding = captured();
		var boundary = new Boundary(Map.of(WEST, new Frontier(31, 10), EAST, new Frontier(13, 3)), new UUID(0, 9));

		assertTrue(binding.projectStopped(binding.attempt(), boundary).isEmpty());
	}

	@Test
	void refusesATickThatCannotAdvance() {
		var binding = bound();
		assertTrue(binding.capturePreStop(Map.of(WEST, new Frontier(Long.MAX_VALUE - 1, 5), EAST, new Frontier(12, 2))));
		var boundary = new Boundary(Map.of(WEST, new Frontier(Long.MAX_VALUE, 6), EAST, new Frontier(13, 3)),
				new UUID(0, 9));

		assertTrue(binding.projectStopped(binding.attempt(), boundary).isEmpty());
	}

	@Test
	void projectsOnlyOneBoundary() {
		var binding = captured();
		assertEquals(EXPECTED, binding.projectStopped(binding.attempt(), STOPPED).orElseThrow());
		var substituted = new Boundary(Map.of(WEST, new Frontier(31, 12), EAST, new Frontier(13, 3)), new UUID(0, 10));

		assertTrue(binding.projectStopped(binding.attempt(), substituted).isEmpty());
	}

	@Test
	void projectedFinalStateIsAcceptedByTheLedger() {
		var ledger = new OwnershipLedger(10);
		var offer = ledger.offer(UNIT, INSTANCE, ALICE, 100).orElseThrow();
		assertTrue(ledger.ready(offer, ALICE, new OwnershipLedger.Boundary(Map.of(
				WEST, new OwnershipLedger.Frontier(30, 11), EAST, new OwnershipLedger.Frontier(12, 2))), 100));
		assertTrue(ledger.requestStop(offer, true, 100));
		var binding = StopAttemptBoundaryBinding.bind(offer, EPOCH).orElseThrow();
		assertTrue(binding.capturePreStop(PRE_STOP));

		assertTrue(ledger.sourceStopped(offer, INSTANCE,
				binding.projectStopped(binding.attempt(), STOPPED).orElseThrow(), 100));
	}

	private static StopAttemptBoundaryBinding bound() {
		return StopAttemptBoundaryBinding.bind(OFFER, EPOCH).orElseThrow();
	}

	private static StopAttemptBoundaryBinding captured() {
		var binding = bound();
		assertTrue(binding.capturePreStop(PRE_STOP));
		return binding;
	}
}
