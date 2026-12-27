package gladiatorsarius.coworld.client.deltasync;

import gladiatorsarius.coworld.common.sync.AdmittedDelta;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;

import java.util.Objects;

/**
 * One cached chunk's other-owner results, applied to the cache without simulating that chunk. Use on the serialized
 * install thread; the caller validates each payload, owns the cache entry and retires this applier when the chunk
 * stops being a cached foreign chunk.
 *
 * <p>{@link ChunkDeltaReceiver} holds the baseline's out-of-order records behind gaps and admits one at a time;
 * {@link AdmittedDelta} orders one change behind one admission. This class joins them for the cache: an offer never
 * applies, {@link #applyNext} applies exactly the record that continues the installed boundary and acknowledges it
 * only after the change returned, and a change that throws leaves the applier failed and terminal rather than
 * retried. Nothing here simulates a chunk, installs a snapshot, validates ownership or declares a chunk caught up.
 *
 * <p>{@link #retire} is how a superseded unit is reconciled: once this client owns or simulates the chunk, or the
 * cache entry is discarded, the applier refuses every further record, so a queued old-generation result cannot
 * revive it. Retirement is the caller's decision, made under the same serialization as the ownership change.
 */
public final class RemoteChunkApplier {
	/** What one application attempt did. */
	public enum Outcome {
		/** The next record was applied and acknowledged, and the applied boundary advanced. */
		APPLIED,
		/** No record continues the applied boundary; a gap is waiting for its predecessors. */
		NOTHING_PENDING,
		/** The change threw; this applier is terminal and recovery needs a fresh snapshot. */
		FAILED,
		/** This applier is retired, so nothing was applied. */
		RETIRED
	}

	private final ChunkDeltaReceiver receiver;
	private boolean retired;
	private boolean failed;

	public RemoteChunkApplier(ChunkDeltaReceiver receiver) {
		this.receiver = Objects.requireNonNull(receiver, "receiver");
	}

	/**
	 * Offer one validated record from another owner. {@code bytes} is the retained payload size counted against the
	 * receiver's cap, not a protocol field. A retired applier refuses without touching the receiver.
	 */
	public ChunkDeltaReceiver.Decision offer(ChunkCatchUp.Delta delta, int bytes) {
		Objects.requireNonNull(delta, "delta");
		if (retired || failed) return new ChunkDeltaReceiver.Decision(ChunkDeltaReceiver.Kind.BLOCKED, null);
		return receiver.offer(delta, bytes);
	}

	/**
	 * Apply the one record that continues the installed boundary and acknowledge it. The mutation is the caller's
	 * cache write; it runs at most once, and an exception from it propagates after this applier turns terminal.
	 */
	public Outcome applyNext(Runnable mutation) {
		Objects.requireNonNull(mutation, "mutation");
		if (retired) return Outcome.RETIRED;
		if (failed) return Outcome.FAILED;
		var pending = receiver.pending();
		if (pending.isEmpty()) return Outcome.NOTHING_PENDING;
		AdmittedDelta admitted;
		try {
			admitted = AdmittedDelta.bind(receiver, pending.get().receipt());
		} catch (IllegalArgumentException refused) {
			// The pending record was claimed or replaced between the read and the bind; nothing was applied.
			return Outcome.NOTHING_PENDING;
		}
		try {
			if (!admitted.apply(mutation) || !admitted.acknowledge()) {
				failed = true;
				return Outcome.FAILED;
			}
		} catch (RuntimeException thrown) {
			failed = true;
			throw thrown;
		}
		return Outcome.APPLIED;
	}

	/** The boundary the cache has actually installed, including the input watermark it came with. */
	public ChunkCatchUp.Boundary applied() {
		return receiver.applied();
	}

	/** Retire this applier: a transferred, owned or discarded chunk takes no further foreign results. */
	public void retire() {
		retired = true;
	}
}
