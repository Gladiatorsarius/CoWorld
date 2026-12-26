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
	void bindingRefusesAStalePendingRecord() {
		var receiver = ready();
		var pending = receiver.pending().orElseThrow();
		receiver.offer(delta(21, 4, 5), 10);
		var replacement = receiver.offer(delta(22, 4, 5), 10);
		assertEquals(ChunkDeltaReceiver.Kind.CONFLICT, replacement.kind());
		assertThrows(IllegalArgumentException.class, () -> AdmittedDelta.bind(receiver, pending));
	}

	@Test
	void bindingRefusesAnotherReceiversPendingRecord() {
		var mine = ready();
		var other = ready();
		assertThrows(IllegalArgumentException.class,
			() -> AdmittedDelta.bind(mine, other.pending().orElseThrow()));
	}

	@Test
	void applyRunsTheChangeOnceAndAcknowledgeAdvancesTheBoundary() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver, receiver.pending().orElseThrow());
		var runs = new AtomicInteger();

		assertTrue(bound.apply(runs::incrementAndGet));
		assertEquals(1, runs.get());
		assertFalse(bound.apply(runs::incrementAndGet));
		assertEquals(1, runs.get());
		assertEquals(SNAPSHOT, receiver.applied());
		assertTrue(bound.acknowledge());
		assertEquals(new ChunkCatchUp.Boundary(21, 5), receiver.applied());
		assertFalse(bound.acknowledge());
	}

	@Test
	void acknowledgeBeforeApplyIsRefused() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver, receiver.pending().orElseThrow());

		assertFalse(bound.acknowledge());
		assertEquals(SNAPSHOT, receiver.applied());
		assertTrue(bound.stillPending());
	}

	@Test
	void applyIsRefusedAfterAConflictWithdrewTheAdmission() {
		var receiver = ready();
		var bound = AdmittedDelta.bind(receiver, receiver.pending().orElseThrow());
		assertEquals(ChunkDeltaReceiver.Kind.CONFLICT, receiver.offer(delta(22, 4, 5), 10).kind());
		var runs = new AtomicInteger();

		assertFalse(bound.stillPending());
		assertFalse(bound.apply(runs::incrementAndGet));
		assertEquals(0, runs.get());
		assertFalse(bound.acknowledge());
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void aSecondBindingCannotApplyTheSameReceiptTwice() {
		var receiver = ready();
		var pending = receiver.pending().orElseThrow();
		var first = AdmittedDelta.bind(receiver, pending);
		var runs = new AtomicInteger();

		assertTrue(first.apply(runs::incrementAndGet));
		assertTrue(first.acknowledge());
		assertThrows(IllegalArgumentException.class, () -> AdmittedDelta.bind(receiver, pending));
		assertEquals(1, runs.get());
	}

	@Test
	void bindingRejectsNullArguments() {
		var receiver = ready();
		assertThrows(NullPointerException.class, () -> AdmittedDelta.bind(null, receiver.pending().orElseThrow()));
		assertThrows(NullPointerException.class, () -> AdmittedDelta.bind(receiver, null));
		assertThrows(NullPointerException.class,
			() -> AdmittedDelta.bind(receiver, receiver.pending().orElseThrow()).apply(null));
	}
}
