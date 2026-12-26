package gladiatorsarius.coworld.common.hash;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.Change;
import gladiatorsarius.coworld.common.sync.AdmittedDelta;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Receipt;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.SlotState.ANDESITE;
import static gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.SlotState.STONE;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.ALREADY_APPLIED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.ALREADY_BUFFERED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.BUFFERED;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.CONFLICT;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.OVERFLOW;
import static gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Kind.READY;
import static org.junit.jupiter.api.Assertions.*;

class ResidentChunkDeltaBindingTest {
	private static final UUID ATTEMPT = new UUID(0, 1);
	private static final UUID WRONG_ATTEMPT = new UUID(0, 2);
	private static final ChunkCatchUp.Scope SCOPE = scope(3);
	private static final ChunkCatchUp.Boundary SNAPSHOT = new ChunkCatchUp.Boundary(10, 0);
	private static final String DIGEST = "a".repeat(64);

	private final ChunkCatchUpSession session = session(SCOPE);
	private final ChunkDeltaReceiver receiver = session.receiver().orElseThrow();
	private final ResidentChunkDeltaBinding binding = new ResidentChunkDeltaBinding(session);

	@Test
	void rejoinsAReorderedRecordWithTheOriginalPayloadAndReceipt() {
		var original = change(SCOPE, 2, 12);
		var duplicate = change(SCOPE, 2, 12);
		var altered = new Change(original.metadata(), original.selected(), STONE, ANDESITE, "b".repeat(64));
		var buffered = binding.offer(ATTEMPT, original, 4);
		assertEquals(BUFFERED, buffered.kind());
		assertSame(buffered.receipt(), binding.offer(ATTEMPT, duplicate, 8).receipt());
		assertEquals(ALREADY_BUFFERED, binding.offer(ATTEMPT, duplicate, 8).kind());
		assertThrows(IllegalArgumentException.class, () -> binding.offer(ATTEMPT, altered, 4));
		assertEquals(4, receiver.retainedBytes());
		assertTrue(binding.pendingReceipt(ATTEMPT).isEmpty());

		var first = binding.offer(ATTEMPT, change(SCOPE, 1, 11), 4).receipt();
		binding.applyNext(ATTEMPT, first, acknowledge(receiver));
		assertSame(buffered.receipt(), binding.pendingReceipt(ATTEMPT).orElseThrow());
		assertEquals(0, receiver.retainedRecords());
		binding.applyNext(ATTEMPT, buffered.receipt(), (receipt, admitted) -> {
			assertSame(buffered.receipt(), receipt);
			assertSame(original, admitted);
			acknowledge(receiver).accept(receipt, admitted);
		});
		assertEquals(original.metadata().result(), receiver.applied());
		assertEquals(ALREADY_APPLIED, binding.offer(ATTEMPT, altered, 4).kind());
		assertThrows(IllegalArgumentException.class, () -> binding.applyNext(ATTEMPT, buffered.receipt(), noInstall()));
	}

	@Test
	void rejectsAnAlteredPendingPayloadWithoutChangingTheOriginal() {
		var original = change(SCOPE, 1, 11);
		var alternate = new Change(original.metadata(), new BlockPos(1, 64, 0), STONE, ANDESITE, DIGEST);
		var receipt = binding.offer(ATTEMPT, original, 4).receipt();

		assertThrows(IllegalArgumentException.class, () -> binding.offer(ATTEMPT, alternate, 4));
		binding.applyNext(ATTEMPT, receipt, (admittedReceipt, admitted) -> {
			assertSame(original, admitted);
			acknowledge(receiver).accept(admittedReceipt, admitted);
		});
	}

	@Test
	void reusesTheReceiverByteCapAndKeepsOneExtraPendingAdmission() {
		int cap = Math.toIntExact(ChunkDeltaReceiver.DEFAULT_RETAINED_BYTES);
		assertEquals(BUFFERED, binding.offer(ATTEMPT, change(SCOPE, 2, 12), cap).kind());
		var refused = change(SCOPE, 3, 13);

		assertEquals(OVERFLOW, binding.offer(ATTEMPT, refused, 1).kind());
		var first = binding.offer(ATTEMPT, change(SCOPE, 1, 11), cap);
		assertEquals(READY, first.kind());
		assertEquals(cap, receiver.retainedBytes());
		binding.applyNext(ATTEMPT, first.receipt(), acknowledge(receiver));
		assertEquals(0, receiver.retainedBytes());
		assertEquals(BUFFERED, binding.offer(ATTEMPT, refused, 1).kind());
	}

	@Test
	void reusesTheReceiverEntryCapEvenForZeroByteRecords() {
		int cap = ChunkDeltaReceiver.DEFAULT_RETAINED_RECORDS;
		fillRetained(cap);

		assertEquals(OVERFLOW, binding.offer(ATTEMPT, change(SCOPE, cap + 2L, cap + 12L), 0).kind());
		assertEquals(READY, binding.offer(ATTEMPT, change(SCOPE, 1, 11), 0).kind());
		assertEquals(cap, receiver.retainedRecords());
	}

	@Test
	void wrongAttemptOrSameMetadataForeignReceiptDoesNotConsumeTheAdmission() {
		var change = change(SCOPE, 1, 11);
		var foreign = session(SCOPE).receiver().orElseThrow().offer(change.metadata(), 4).receipt();
		var receipt = binding.offer(ATTEMPT, change, 4).receipt();

		assertThrows(IllegalArgumentException.class, () -> binding.offer(WRONG_ATTEMPT, change, 4));
		assertThrows(IllegalArgumentException.class, () -> binding.applyNext(WRONG_ATTEMPT, receipt, noInstall()));
		assertThrows(IllegalArgumentException.class, () -> binding.applyNext(ATTEMPT, foreign, noInstall()));
		assertEquals(SNAPSHOT, receiver.applied());
		binding.applyNext(ATTEMPT, receipt, acknowledge(receiver));
		assertEquals(change.metadata().result(), receiver.applied());
	}

	@Test
	void installsSynchronouslyAndRefusesReentrantMutationOrRetirement() {
		var first = change(SCOPE, 1, 11);
		var second = change(SCOPE, 2, 12);
		var receipt = binding.offer(ATTEMPT, first, 4).receipt();

		binding.applyNext(ATTEMPT, receipt, (admittedReceipt, admitted) -> {
			assertEquals(SNAPSHOT, receiver.applied());
			assertThrows(IllegalStateException.class, () -> binding.offer(ATTEMPT, second, 4));
			assertThrows(IllegalStateException.class, () -> binding.applyNext(ATTEMPT, admittedReceipt, noInstall()));
			assertThrows(IllegalStateException.class, binding::retire);
			acknowledge(receiver).accept(admittedReceipt, admitted);
		});
		assertEquals(first.metadata().result(), receiver.applied());
	}

	@Test
	void refusesOffThreadWorkWithoutRetiringTheBinding() throws Exception {
		var first = change(SCOPE, 1, 11);
		var receipt = binding.offer(ATTEMPT, first, 4).receipt();
		var offThread = new FutureTask<>(() -> binding.pendingReceipt(ATTEMPT));
		Thread.startVirtualThread(offThread);

		assertInstanceOf(IllegalStateException.class, assertThrows(ExecutionException.class, offThread::get).getCause());
		binding.applyNext(ATTEMPT, receipt, acknowledge(receiver));
		assertEquals(first.metadata().result(), receiver.applied());
	}

	@Test
	void thrownInstallIsTerminalAndReplacementNeedsItsOwnFreshBinding() {
		var receipt = binding.offer(ATTEMPT, change(SCOPE, 1, 11), 4).receipt();
		var failure = new IllegalStateException("native install refused");

		assertSame(failure, assertThrows(IllegalStateException.class, () ->
			binding.applyNext(ATTEMPT, receipt, (key, change) -> { throw failure; })));
		assertEquals(SNAPSHOT, receiver.applied());
		assertThrows(IllegalStateException.class, () -> binding.applyNext(ATTEMPT, receipt, noInstall()));
		assertThrows(IllegalStateException.class, () -> new ResidentChunkDeltaBinding(session));
		var freshScope = scope(4);
		assertTrue(session.noteReplacementInstalled(freshScope, SNAPSHOT));
		var fresh = new ResidentChunkDeltaBinding(session);
		var next = change(freshScope, 1, 11);
		var freshReceipt = fresh.offer(ATTEMPT, next, 4).receipt();
		var freshReceiver = session.receiver().orElseThrow();
		assertNotSame(receipt, freshReceipt);
		fresh.applyNext(ATTEMPT, freshReceipt, acknowledge(freshReceiver));
		assertEquals(next.metadata().result(), freshReceiver.applied());
	}

	@Test
	void installerReturningWithoutAcknowledgmentRequiresRecovery() {
		var receipt = binding.offer(ATTEMPT, change(SCOPE, 1, 11), 4).receipt();

		assertThrows(IllegalStateException.class, () -> binding.applyNext(ATTEMPT, receipt, (key, change) -> {}));
		assertEquals(SNAPSHOT, receiver.applied());
		assertThrows(IllegalStateException.class, () -> binding.pendingReceipt(ATTEMPT));
	}

	@Test
	void detectsReplacementBeforeAnOldReceiptCanTriggerInstallation() {
		var receipt = binding.offer(ATTEMPT, change(SCOPE, 1, 11), 4).receipt();
		assertTrue(session.noteReplacementInstalled(scope(4), SNAPSHOT));

		assertThrows(IllegalStateException.class, () -> binding.applyNext(ATTEMPT, receipt, noInstall()));
		assertEquals(SNAPSHOT, receiver.applied());
		assertTrue(session.receiver().orElseThrow().pending().isEmpty());
	}

	@Test
	void explicitRetirementPreventsApplyingAnOldReceipt() {
		var receipt = binding.offer(ATTEMPT, change(SCOPE, 1, 11), 4).receipt();
		binding.retire();

		assertThrows(IllegalStateException.class, () -> binding.applyNext(ATTEMPT, receipt, noInstall()));
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void conflictingMetadataRetiresTheBinding() {
		var receipt = binding.offer(ATTEMPT, change(SCOPE, 1, 11), 4).receipt();

		assertEquals(CONFLICT, binding.offer(ATTEMPT, change(SCOPE, 1, 12), 4).kind());
		assertThrows(IllegalStateException.class, () -> binding.applyNext(ATTEMPT, receipt, noInstall()));
		assertEquals(SNAPSHOT, receiver.applied());
	}

	@Test
	void predecessorAcknowledgmentIsKeptWhenTheRetainedSuccessorStalls() {
		binding.offer(ATTEMPT, change(SCOPE, 2, 11), 4);
		var predecessor = change(SCOPE, 1, 11);
		var receipt = binding.offer(ATTEMPT, predecessor, 4).receipt();

		binding.applyNext(ATTEMPT, receipt, acknowledge(receiver));
		assertEquals(predecessor.metadata().result(), receiver.applied());
		assertTrue(receiver.stalled().isPresent());
		assertThrows(IllegalStateException.class, () -> binding.pendingReceipt(ATTEMPT));
	}

	private void fillRetained(int count) {
		IntStream.rangeClosed(2, count + 1).forEach(version ->
			assertEquals(BUFFERED, binding.offer(ATTEMPT, change(SCOPE, version, version + 10L), 0).kind()));
	}

	private static ChunkCatchUp.Scope scope(long baseline) {
		return new ChunkCatchUp.Scope(new UUID(0, baseline), Identifier.withDefaultNamespace("overworld"),
			new ChunkPos(0, 0), 3);
	}

	private static ChunkCatchUpSession session(ChunkCatchUp.Scope scope) {
		var session = new ChunkCatchUpSession(ATTEMPT);
		assertTrue(session.noteInstalled(scope, SNAPSHOT));
		return session;
	}

	private static Change change(ChunkCatchUp.Scope scope, long version, long tick) {
		return new Change(new ChunkCatchUp.Delta(scope, version - 1, new ChunkCatchUp.Boundary(tick, version)),
			new BlockPos(0, 64, 0), STONE, ANDESITE, DIGEST);
	}

	private static BiConsumer<Receipt, Change> acknowledge(ChunkDeltaReceiver receiver) {
		return (receipt, change) -> {
			var admission = AdmittedDelta.bind(receiver, receipt);
			assertTrue(admission.apply(() -> {}));
			assertTrue(admission.acknowledge());
		};
	}

	private static BiConsumer<Receipt, Change> noInstall() {
		return (receipt, change) -> fail("installer should not run");
	}
}
