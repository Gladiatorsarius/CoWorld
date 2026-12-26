package gladiatorsarius.coworld.common.sync;

import java.util.Objects;

/**
 * Binds one claimed admission to the caller's validated payload, so the caller's world change runs at most once
 * and only for the receipt it claimed. Call on the serialized install thread; this class is not thread-safe.
 * No live flow constructs one yet.
 *
 * <p>The caller validates the payload and keeps its identity; nothing here inspects, copies or validates a
 * payload. The order is bind, apply, acknowledge: {@link #bind} claims the receiver's pending record, {@link
 * #apply} enters an applying state before it runs the change, and {@link #acknowledge} reports the completed
 * change and is the only call here that advances the receiver's applied boundary.
 *
 * <p>A change that throws leaves this binding failed and terminal: it is not retried and cannot be acknowledged.
 * A change that ran but was not acknowledged cannot be applied again; the caller recovers that baseline with a
 * fresh snapshot. A replacement baseline or a discarded cache directory is the caller's to retire and discard,
 * because this binding keeps its receiver and its claim; nothing here enforces retirement.
 *
 * <p>The ordering guarantee covers this API only. A caller that holds a receipt and calls
 * {@link ChunkDeltaReceiver#noteApplied} directly bypasses it. None of this applies payloads, validates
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
	 * Claims the receiver's pending record for this binding. A record that is absent, already claimed or no longer
	 * pending is refused, so two bindings can never apply the same admitted receipt.
	 */
	public static AdmittedDelta bind(ChunkDeltaReceiver receiver) {
		Objects.requireNonNull(receiver, "receiver");
		var claim = receiver.claim();
		if (claim.isEmpty()) throw new IllegalArgumentException("no unclaimed pending admission");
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
