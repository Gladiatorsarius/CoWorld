package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Attempt;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Boundary;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.Frontier;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.common.handover.control.SourceHandoverFence.CancelStatus.NEEDS_NATIVE;
import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.*;

class ObservedStopProjectionTest {
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos WEST = new ChunkPos(-1, 2);
	private static final ChunkPos EAST = new ChunkPos(0, 2);
	private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(WEST, EAST));
	private static final Map<ChunkPos, Long> GENERATIONS = Map.of(WEST, 4L, EAST, 7L);
	private static final Map<ChunkPos, Long> BASE = Map.of(WEST, 10L, EAST, 20L);
	private static final UUID ID = new UUID(0, 23);
	private static final Boundary STOPPED = new Boundary(Map.of(WEST, new Frontier(11, 9), EAST, new Frontier(21, 13)), ID);
	private static final SubServer DESTINATION = new SubServer(new UUID(0, 1));
	private static final Offer OFFER = new Offer(3, UNIT, INSTANCE, DESTINATION, GENERATIONS, 100);
	private static final long EPOCH = 5;
	private final StopAttemptBinding binding = StopAttemptBinding.bind(OFFER, EPOCH).orElseThrow();
	private final Attempt attempt = binding.attempt();

	@Test
	void projectsDistinctMemberTicksAndVersionsWithTheObservedStateId() {
		var fence = armed(attempt);
		var receipt = fence.recordStoppedWithReceipt(attempt, STOPPED).orElseThrow();

		var projected = ObservedStopProjection.project(binding, receipt).orElseThrow();

		assertSame(attempt, receipt.attempt());
		assertEquals(STOPPED, receipt.boundary());
		assertEquals(BASE, projected.lastCompletedTicksAtStop());
		assertEquals(Map.of(WEST, new OwnershipLedger.Frontier(11, 9), EAST, new OwnershipLedger.Frontier(21, 13)),
				projected.boundary().chunks());
		assertEquals(ID, projected.stateId());
	}

	@Test
	void preservesTheImmutableAcceptedBaseRatherThanTheCallersLaterMap() {
		var fence = registered(attempt);
		var supplied = new HashMap<>(BASE);
		assertTrue(fence.requestStop(attempt, supplied));
		supplied.put(WEST, 500L);

		var receipt = fence.recordStoppedWithReceipt(attempt, STOPPED).orElseThrow();

		assertEquals(BASE, receipt.lastCompletedTicksAtStop());
		assertThrows(UnsupportedOperationException.class, () -> receipt.lastCompletedTicksAtStop().clear());
	}

	@Test
	void projectedMapsAreImmutable() {
		var fence = armed(attempt);
		var receipt = fence.recordStoppedWithReceipt(attempt, STOPPED).orElseThrow();

		var projected = ObservedStopProjection.project(binding, receipt).orElseThrow();

		assertThrows(UnsupportedOperationException.class, () -> projected.lastCompletedTicksAtStop().clear());
		assertThrows(UnsupportedOperationException.class, () -> projected.boundary().chunks().clear());
	}

	@Test
	void rejectsADifferentOfferEvenWhenItsTypedAttemptLooksIdentical() {
		var fence = armed(attempt);
		var receipt = fence.recordStoppedWithReceipt(attempt, STOPPED).orElseThrow();
		var other = StopAttemptBinding.bind(new Offer(3, UNIT, INSTANCE,
				new SubServer(new UUID(0, 2)), GENERATIONS, 101), EPOCH).orElseThrow();
		assertEquals(attempt, other.attempt());

		assertTrue(ObservedStopProjection.project(other, receipt).isEmpty());
	}

	@Test
	void distinctEqualAttemptCannotConsumeTheRegisteredObservation() {
		var fence = armed(attempt);
		var equalButNotRegistered = new Attempt(EPOCH, 3, UNIT, GENERATIONS);

		assertTrue(fence.recordStoppedWithReceipt(equalButNotRegistered, STOPPED).isEmpty());
		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isPresent());
	}

	@Test
	void missingProjectionInputsAreRefused() {
		var fence = armed(attempt);
		var receipt = fence.recordStoppedWithReceipt(attempt, STOPPED).orElseThrow();

		assertTrue(ObservedStopProjection.project(null, receipt).isEmpty());
		assertTrue(ObservedStopProjection.project(binding, null).isEmpty());
	}

	@Test
	void unarmedObservationDoesNotMintAReceipt() {
		var fence = registered(attempt);

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
	}

	@Test
	void rejectsAnObservationWithAMissingMember() {
		var fence = armed(attempt);
		var partial = new Boundary(Map.of(WEST, new Frontier(11, 9)), ID);

		assertTrue(fence.recordStoppedWithReceipt(attempt, partial).isEmpty());
		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isPresent());
	}

	@Test
	void rejectsAStopPastTheNextCompletedTickOfEitherMember() {
		var fence = armed(attempt);
		var late = new Boundary(Map.of(WEST, new Frontier(11, 9), EAST, new Frontier(22, 13)), ID);

		assertTrue(fence.recordStoppedWithReceipt(attempt, late).isEmpty());
		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isPresent());
	}

	@Test
	void replayOfAnAcceptedStopCannotMintAnotherReceipt() {
		var fence = armed(attempt);
		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isPresent());

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
	}

	@Test
	void cancellationPendingKeepsTheObservedBoundaryForResumeWithoutMintingAReceipt() {
		var fence = armed(attempt);
		assertEquals(NEEDS_NATIVE, fence.cancel(attempt).status());

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
		assertEquals(Optional.of(STOPPED), fence.cancel(attempt).boundary());
		assertFalse(fence.confirmDisarmed(attempt));
		assertTrue(fence.confirmResumed(attempt, STOPPED));
	}

	@Test
	void cancellationBeforeArmingCannotMintAReceipt() {
		var fence = registered(attempt);
		fence.cancel(attempt);

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
	}

	@Test
	void disarmedAttemptCannotMintAReceipt() {
		var fence = armed(attempt);
		fence.cancel(attempt);
		assertTrue(fence.confirmDisarmed(attempt));

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
	}

	@Test
	void resumedAttemptCannotMintAReceipt() {
		var fence = armed(attempt);
		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isPresent());
		fence.cancel(attempt);
		assertTrue(fence.confirmResumed(attempt, STOPPED));

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
	}

	@Test
	void revokedAttemptCannotMintAReceipt() {
		var fence = armed(attempt);
		assertTrue(fence.retireAfterRevocation(attempt));

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
	}

	@Test
	void oldEpochCannotMintAReceiptForAReusedId() {
		var fence = armed(attempt);
		assertTrue(fence.retireAfterRevocation(attempt));
		assertTrue(fence.closeEpoch(EPOCH));
		assertTrue(fence.openEpoch(EPOCH + 1));
		var current = new Attempt(EPOCH + 1, 3, UNIT, GENERATIONS);
		assertTrue(fence.register(current));
		assertTrue(fence.requestStop(current, BASE));

		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isEmpty());
		assertTrue(fence.recordStoppedWithReceipt(current, STOPPED).isPresent());
	}

	@Test
	void differentGenerationCannotMintAReceiptForTheRegisteredId() {
		var fence = armed(attempt);
		var wrong = new Attempt(EPOCH, 3, UNIT, Map.of(WEST, 5L, EAST, 7L));

		assertTrue(fence.recordStoppedWithReceipt(wrong, STOPPED).isEmpty());
		assertTrue(fence.recordStoppedWithReceipt(attempt, STOPPED).isPresent());
	}

	private static SourceHandoverFence armed(Attempt attempt) {
		var fence = registered(attempt);
		assertTrue(fence.requestStop(attempt, BASE));
		return fence;
	}

	private static SourceHandoverFence registered(Attempt attempt) {
		var fence = new SourceHandoverFence(4);
		assertTrue(fence.openEpoch(attempt.epoch()));
		assertTrue(fence.register(attempt));
		return fence;
	}
}
