package gladiatorsarius.coworld.common.sync;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdmittedDeltaTest {
	private static final UUID BASELINE = new UUID(0, 1);
	private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
	private static final ChunkPos CHUNK = new ChunkPos(-1, 2);
	private static final ChunkCatchUp.Scope SCOPE = new ChunkCatchUp.Scope(BASELINE, WORLD, CHUNK, 3);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(20, 4);

	private static ChunkCatchUp.Delta delta(long completedTick, long baseVersion, long version) {
		return new ChunkCatchUp.Delta(SCOPE, baseVersion, new ChunkCatchUp.Boundary(completedTick, version));
	}

	private static ChunkDeltaReceiver ready() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		receiver.offer(delta(21, 4, 5), 10);
		return receiver;
	}

	@Test
	void twoBindingsCannotClaimTheSameAdmission() {
		var receiver = ready();
		var first = AdmittedDelta.bind(receiver);
		assertThrows(IllegalArgumentException.class, () -> AdmittedDelta.bind(receiver));

		var runs = new AtomicInteger();
		assertTrue(first.apply(runs::incrementAndGet));
		assertEquals(1, runs.get());
		assertFalse(first.apply(runs::incrementAndGet));
		assertEquals(1, runs.get());
	}

	@Test
	void bindRefusesWhenNothingIsPending() {
		var receiver = new ChunkDeltaReceiver(SCOPE, SNAPSHOT);
		assertThrows(IllegalArgumentException.class, () -> AdmittedDelta.bind(receiver));
	}

	@Test
	void applyThenAcknowledgeAdvancesAndPromotesTheNextRecord() {
		var receiver = ready();
		receiver.offer(delta(26, 5, 6), 10);
		var first = AdmittedDelta.bind(receiver);
		var runs = new AtomicInteger();

		assertTrue(first.apply(runs::incrementAndGet));
		assertFalse(first.stillPending());
		assertTrue(first.acknowledge());
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
		assertFalse(first.acknowledge());

		var promoted = AdmittedDelta.bind(receiver);
		assertTrue(promoted.apply(runs::incrementAndGet));
		assertTrue(promoted.acknowledge());
		assertEquals(new ChunkCatchUp.Boundary(26, 6), receiver.applied());
		assertEquals(2, runs.get());
	}

	@Test
	void acknowledgeBeforeApplyIsRefused() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver);

		assertFalse(bound.acknowledge());
		assertEquals(SNAPSHOT, receiver.applied());
		assertTrue(bound.stillPending());
	}

	@Test
	void aThrowingChangeIsTerminalAndNeverRetried() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver);
		var runs = new AtomicInteger();

		assertThrows(IllegalStateException.class, () -> bound.apply(() -> {
			runs.incrementAndGet();
			throw new IllegalStateException("change failed");
		}));
		assertEquals(1, runs.get());
		assertTrue(bound.failed());
		assertFalse(bound.apply(runs::incrementAndGet));
		assertEquals(1, runs.get());
		assertFalse(bound.acknowledge());
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void aReentrantApplyIsRefused() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver);
		var runs = new AtomicInteger();
		var reentrant = new AtomicInteger(-1);

		assertTrue(bound.apply(() -> {
			runs.incrementAndGet();
			reentrant.set(bound.apply(runs::incrementAndGet) ? 1 : 0);
		}));
		assertEquals(1, runs.get());
		assertEquals(0, reentrant.get());
		assertTrue(bound.acknowledge());
	}

	@Test
	void aConflictAfterTheChangeLeavesItForFreshSnapshotRecovery() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver);
		var runs = new AtomicInteger();
		assertTrue(bound.apply(runs::incrementAndGet));

		assertEquals(ChunkDeltaReceiver.Kind.CONFLICT, receiver.offer(delta(22, 4, 5), 10).kind());
		assertTrue(bound.awaitingRecovery());
		assertFalse(bound.acknowledge());
		assertFalse(bound.apply(runs::incrementAndGet));
		assertEquals(1, runs.get());
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void bindingRejectsNullArguments() {
		assertThrows(NullPointerException.class, () -> AdmittedDelta.bind(null));
		var bound = AdmittedDelta.bind(ready());
		assertThrows(NullPointerException.class, () -> bound.apply(null));
	}
}
