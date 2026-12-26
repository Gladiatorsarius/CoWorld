package gladiatorsarius.coworld.common.sync;

import java.util.Objects;

/**
 * Binds one admitted delta record to the exact validated payload the caller offered for it, so a world change
 * cannot run for metadata that was never admitted or for a receipt that is no longer pending. Use on the
 * serialized install thread, in the order bind, apply, acknowledge. No live flow constructs one yet.
 *
 * <p>The caller keeps the validated immutable payload and passes its mutation to {@link #apply}. That method
 * refuses when the receiver no longer holds the same pending receipt, when it has already run, and therefore
 * when a conflict latch or a replacement baseline withdrew the admission after binding. {@link #acknowledge}
 * refuses before {@link #apply} and refuses twice, and it is the only call that advances the receiver's applied
 * boundary. Binding does not advance anything, and none of this proves the chunk is caught up.
 */
public final class AdmittedDelta {
	private final ChunkDeltaReceiver receiver;
	private final ChunkDeltaReceiver.Receipt receipt;
	private boolean applied;
	private boolean acknowledged;

	private AdmittedDelta(ChunkDeltaReceiver receiver, ChunkDeltaReceiver.Receipt receipt) {
		this.receiver = receiver;
		this.receipt = receipt;
	}

	/**
	 * Binds the receiver's current pending record to the payload the caller validated for it. The pending record
	 * must still be current; a stale pending record, or one from another receiver, is refused.
	 */
	public static AdmittedDelta bind(ChunkDeltaReceiver receiver, ChunkDeltaReceiver.Pending pending) {
		Objects.requireNonNull(receiver, "receiver");
		Objects.requireNonNull(pending, "pending");
		var current = receiver.pending();
		if (current.isEmpty() || current.get().receipt() != pending.receipt()) {
			throw new IllegalArgumentException("pending admission is not current");
		}
		return new AdmittedDelta(receiver, pending.receipt());
	}

	/**
	 * Runs the caller's world change once, and only while the same receipt is still the receiver's pending record.
	 * Returns whether the change ran. A refused call changes nothing, including the receiver's boundary.
	 */
	public boolean apply(Runnable mutation) {
		Objects.requireNonNull(mutation, "mutation");
		if (applied || !holdsReceipt()) return false;
		mutation.run();
		applied = true;
		return true;
	}

	/** Reports the completed change to the receiver. Refused before {@link #apply} and refused twice. */
	public boolean acknowledge() {
		if (!applied || acknowledged) return false;
		if (!receiver.noteApplied(receipt)) return false;
		acknowledged = true;
		return true;
	}

	/** Whether the receiver still holds the receipt this binding was made for. */
	public boolean stillPending() {
		return holdsReceipt();
	}

	private boolean holdsReceipt() {
		var current = receiver.pending();
		return current.isPresent() && current.get().receipt() == receipt;
	}
}
