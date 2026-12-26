package gladiatorsarius.coworld.common.sync;

import java.util.Objects;

/**
 * Orders one caller change behind one claimed metadata admission. The caller validates its payload, offers the
 * record, then binds the exact receipt it expects; this class claims that admission, runs the caller's change at
 * most once, and reports the completed change. Call on the serialized install thread; this class is not
 * thread-safe. The restricted resident block replay uses it; no production coordinator constructs one yet.
 *
 * <p>The order is: validate the payload, offer the record, bind the expected receipt, apply, acknowledge. Binding
 * the wrong receipt is refused and does not consume the current claim. {@link #apply} enters an applying state
 * before it runs the change, so a reentrant call, a second call and a call after a failure are refused, and a
 * change that throws leaves this binding failed and terminal. A failed change or a refused acknowledgement is
 * recovery by a fresh snapshot, not the ordinary apply-to-acknowledge interval.
 *
 * <p>Nothing here inspects, copies or validates a payload, and it does not prove payload identity. A discarded
 * baseline or cache directory is the caller's to retire and discard, because this binding keeps its receiver and
 * its claim; nothing here enforces retirement. The ordering covers this API only: a caller that holds a receipt
 * can still call {@link ChunkDeltaReceiver#noteApplied} directly. None of this applies payloads, validates
 * ownership or proves a chunk caught up.
 */
public final class AdmittedDelta {
	private enum State { BOUND, APPLYING, APPLIED, FAILED, ACKNOWLEDGED }

	private final ChunkDeltaReceiver receiver;
	private final ChunkDeltaReceiver.Receipt receipt;
	private State state = State.BOUND;

	private AdmittedDelta(ChunkDeltaReceiver receiver, ChunkDeltaReceiver.Receipt receipt) {
		this.receiver = receiver;
		this.receipt = receipt;
	}

	/**
	 * Claims the admission for the expected receipt. A receipt that is not the receiver's current pending record is
	 * refused without consuming the claim, and a record that is already claimed is refused, so two bindings can
	 * never apply the same admitted receipt.
	 */
	public static AdmittedDelta bind(ChunkDeltaReceiver receiver, ChunkDeltaReceiver.Receipt expectedReceipt) {
		Objects.requireNonNull(receiver, "receiver");
		Objects.requireNonNull(expectedReceipt, "expectedReceipt");
		var current = receiver.pending();
		if (current.isEmpty() || current.get().receipt() != expectedReceipt) {
			throw new IllegalArgumentException("the expected admission is not the current pending record");
		}
		var claim = receiver.claim();
		if (claim.isEmpty()) throw new IllegalArgumentException("the pending admission is already claimed");
		return new AdmittedDelta(receiver, claim.get().receipt());
	}

	/**
	 * Runs the caller's change once. The binding enters its applying state before the change runs, so a reentrant
	 * call, a second call or a call after a failed change is refused. A change that throws leaves the binding
	 * failed and terminal and the exception propagates.
	 */
	public boolean apply(Runnable mutation) {
		Objects.requireNonNull(mutation, "mutation");
		if (state != State.BOUND || !holdsReceipt()) return false;
		state = State.APPLYING;
		try {
			mutation.run();
		} catch (RuntimeException | Error failure) {
			state = State.FAILED;
			throw failure;
		}
		state = State.APPLIED;
		return true;
	}

	/** Reports the completed change. Refused unless the change ran, refused twice, and refused after a failure. */
	public boolean acknowledge() {
		if (state != State.APPLIED) return false;
		if (!receiver.noteApplied(receipt)) return false;
		state = State.ACKNOWLEDGED;
		return true;
	}

	/** Whether this binding is still bound and the receiver still holds the receipt it claimed. */
	public boolean stillPending() {
		return state == State.BOUND && holdsReceipt();
	}

	/** Whether a change ran and its acknowledgement has not been accepted. */
	public boolean awaitingRecovery() {
		return state == State.APPLIED;
	}

	/** Whether the change threw, so this binding is terminal. */
	public boolean failed() {
		return state == State.FAILED;
	}

	private boolean holdsReceipt() {
		var current = receiver.pending();
		return current.isPresent() && current.get().receipt() == receipt;
	}
}
