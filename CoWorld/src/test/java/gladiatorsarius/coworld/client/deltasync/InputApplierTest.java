package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.inputsync.InputDelivery;
import gladiatorsarius.coworld.common.inputsync.InputReplayWindow;
import gladiatorsarius.coworld.common.inputsync.InputScope;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static gladiatorsarius.coworld.client.deltasync.InputApplier.Outcome.APPLIED;
import static gladiatorsarius.coworld.client.deltasync.InputApplier.Outcome.RETIRED;
import static gladiatorsarius.coworld.client.deltasync.InputApplier.Outcome.TICK_NOT_ADVANCING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InputApplierTest {
	private static final UUID SESSION = new UUID(0, 1);
	private static final String TARGET = "minecraft:overworld:0,0";
	private static final InputScope<String> SCOPE = new InputScope<>(TARGET, SESSION, 3);
	private static final UUID FIRST_CAUSE = new UUID(1, 1);
	private static final UUID SECOND_CAUSE = new UUID(1, 2);

	private final List<String> applied = new ArrayList<>();

	private static InputDelivery<String, String> input(long sequence, UUID cause) {
		return new InputDelivery<>(SCOPE, sequence, cause, "action-" + sequence);
	}

	private static InputApplier<String, String> applier() {
		return new InputApplier<>(new InputReplayWindow<>(SCOPE));
	}

	@Test
	void appliesTheContiguousPrefixAtTheTickBoundary() {
		var applier = applier();
		applier.offer(input(1, FIRST_CAUSE));
		applier.offer(input(2, SECOND_CAUSE));
		assertEquals(APPLIED, applier.applyAtTick(20, input -> applied.add(input.payload())));
		assertEquals(2, applier.watermark().orElseThrow().lastAppliedSequence());
	}

	@Test
	void holdsABufferedInputBehindItsGap() {
		var applier = applier();
		assertEquals(InputReplayWindow.Offer.BUFFERED, applier.offer(input(2, SECOND_CAUSE)));
		assertEquals(APPLIED, applier.applyAtTick(20, input -> applied.add(input.payload())));
		assertEquals(0, applier.watermark().orElseThrow().lastAppliedSequence());
	}

	@Test
	void appliesTheWholeRunOnceTheGapArrives() {
		var applier = applier();
		applier.offer(input(2, SECOND_CAUSE));
		applier.applyAtTick(20, input -> applied.add(input.payload()));
		applier.offer(input(1, FIRST_CAUSE));
		applier.applyAtTick(21, input -> applied.add(input.payload()));
		assertEquals(List.of("action-1", "action-2"), applied);
	}

	@Test
	void refusesASecondApplyForTheSameCompletedTick() {
		var applier = applier();
		applier.applyAtTick(20, input -> applied.add(input.payload()));
		assertEquals(TICK_NOT_ADVANCING, applier.applyAtTick(20, input -> applied.add(input.payload())));
	}

	@Test
	void refusesAnEarlierCompletedTick() {
		var applier = applier();
		applier.applyAtTick(20, input -> applied.add(input.payload()));
		assertEquals(TICK_NOT_ADVANCING, applier.applyAtTick(19, input -> applied.add(input.payload())));
	}

	@Test
	void doesNotApplyADuplicateCauseTwice() {
		var applier = applier();
		applier.offer(input(1, FIRST_CAUSE));
		assertEquals(InputReplayWindow.Offer.DUPLICATE, applier.offer(input(1, FIRST_CAUSE)));
		applier.applyAtTick(20, input -> applied.add(input.payload()));
		assertEquals(1, applied.size());
	}

	@Test
	void refusesEverythingAfterTheApplyThrew() {
		var applier = applier();
		applier.offer(input(1, FIRST_CAUSE));
		assertThrows(IllegalStateException.class, () -> applier.applyAtTick(20, ignored -> {
			throw new IllegalStateException("world write failed");
		}));
		assertEquals(InputReplayWindow.Offer.RETIRED, applier.offer(input(2, SECOND_CAUSE)));
		assertEquals(RETIRED, applier.applyAtTick(21, input -> applied.add(input.payload())));
	}

	@Test
	void reportsNoWatermarkBeforeTheFirstTick() {
		assertTrue(applier().watermark().isEmpty());
	}

	@Test
	void keepsTheWatermarkOfTheLastAppliedTick() {
		var applier = applier();
		applier.applyAtTick(20, input -> applied.add(input.payload()));
		assertEquals(20, applier.completedTick());
	}

	@Test
	void theFirstCompletedTickMayBeZero() {
		var applier = applier();

		assertEquals(APPLIED, applier.applyAtTick(0, input -> applied.add(input.payload())));
		assertEquals(0, applier.completedTick());
	}

	@Test
	void theSnapshotIsAlwaysThereToCarry() {
		assertNotNull(applier().snapshot());
	}

	@Test
	void aRetiredApplierStopsApplying() {
		var applier = applier();
		applier.offer(input(1, FIRST_CAUSE));
		applier.retire();

		assertEquals(RETIRED, applier.applyAtTick(20, input -> applied.add(input.payload())));
	}

	@Test
	void aRetiredApplierRefusesNewInput() {
		var applier = applier();
		applier.retire();

		assertEquals(InputReplayWindow.Offer.RETIRED, applier.offer(input(1, FIRST_CAUSE)));
	}

	@Test
	void aRetiredAppliersWindowRefusesToBeCaptured() {
		var applier = applier();
		applier.retire();

		assertThrows(IllegalStateException.class, applier::snapshot);
	}
}
