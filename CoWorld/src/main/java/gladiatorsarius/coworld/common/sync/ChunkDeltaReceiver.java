package gladiatorsarius.coworld.common.sync;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Holds one chunk baseline's out-of-order deltas behind gaps and admits exactly one record at a time
 * for application. Use on the serialized install thread. Offering a record never applies it and never
 * advances the applied boundary; only {@link #noteApplied} does, and only with the receipt the receiver
 * issued for the record that currently continues that boundary.
 *
 * <p>Retention is bounded by {@link #DEFAULT_RETAINED_RECORDS} retained entries and
 * {@link #DEFAULT_RETAINED_BYTES} caller-accounted retained bytes for this one baseline. Those defaults borrow
 * the producer's resend window numbers only: they count entries and bytes, not producer tick age, and they say
 * nothing about which producer batches are still available. Exactly one pending record, the one that continues
 * the boundary, is held outside both caps, so it is admitted even when both caps are full. Exceeding either cap
 * refuses the record with no state change, and the fallback when the required producer batches are unavailable
 * is a complete fresh snapshot at a known tick and version.
 *
 * <p>The caller checks the pending receipt against the admission it is about to apply before any world change;
 * {@link #noteApplied} acknowledges that change afterwards and is not the first check.
 *
 * <p>A retained record can stop being able to continue the boundary after its predecessor installs, when the new
 * applied completed tick is equal to or later than that record's tick; an invalid tick is an invalid boundary,
 * the same as a broken version step. The receiver reports such a record as stalled, keeps it, refuses further
 * records and never skips it. Only alternate metadata for a NEXT or GAP record can conflict, and a conflict
 * latches the receiver the same way: it withdraws the pending receipt, keeps the previously admitted entry for
 * diagnosis rather than the incoming alternate, and refuses further records. An already represented version and
 * an invalid boundary are neither conflicts nor latching. Recovery from a latched conflict or an impossible
 * retained boundary is a fresh snapshot.
 *
 * <p>This class does not apply payloads, validate ownership, handle no-change markers, send resend
 * requests or declare a chunk caught up. Having a pending record is not caught up: caught up needs the snapshot
 * and every following delta through an explicitly identified completed tick and version actually installed on
 * the target, and handover still performs its own catch-up at its later stop boundary. No live flow calls it yet.
 */
public final class ChunkDeltaReceiver {
	/**
	 * Retained-entry cap. The number is borrowed from the producer's default {@code resend_history_ticks}, which
	 * limits tick age rather than entries, so the two are not the same unit.
	 */
	public static final int DEFAULT_RETAINED_RECORDS = 200;
	/** Retained-byte cap, matching the producer's default {@code resend_history_bytes}. */
	public static final long DEFAULT_RETAINED_BYTES = 64_000_000L;

	/** What happened to an offered record. Nothing here applies it. */
	public enum Kind {
		/** The record continues the applied boundary and is now the pending record. */
		READY,
		/** The record follows a gap and is retained until its predecessors arrive. */
		BUFFERED,
		/** The same record metadata is already retained or pending; the original validated payload stays bound and
		 * is not replaced. */
		ALREADY_BUFFERED,
		/** The version is already applied; no admission is issued for the offered metadata. */
		ALREADY_APPLIED,
		/** Alternate metadata for a pending or retained version; latches, withdrawing the pending receipt. */
		CONFLICT,
		/** Another baseline's scope; refused, no state change. */
		WRONG_SCOPE,
		/** The record's tick or version step is invalid; refused, no state change, not a latch. */
		INVALID_BOUNDARY,
		/** A retention cap is full; refused, no state change, request a fresh snapshot. */
		OVERFLOW,
		/** Latched conflict or an impossible retained boundary; install a fresh snapshot. */
		BLOCKED
	}

	/**
	 * The receiver's admission handle for one record, holding only the metadata it admitted. Receipts are
	 * compared by object identity, so only the exact instance this receiver issued authorizes an install and no
	 * receiver reference is retained. The receipt does not identify a payload: the caller must keep the validated
	 * payload it offered bound to this handle, and check that binding and the pending receipt before any change.
	 */
	public static final class Receipt {
		private final long completedTick;
		private final long version;

		private Receipt(long completedTick, long version) {
			this.completedTick = completedTick;
			this.version = version;
		}

		@Override
		public String toString() {
			return "Receipt[tick=" + completedTick + ",version=" + version + "]";
		}
	}

	/** The receiver's answer to one offer. {@code receipt} is present for READY, BUFFERED and ALREADY_BUFFERED. */
	public record Decision(Kind kind, Receipt receipt) {
		public Decision {
			Objects.requireNonNull(kind, "kind");
			if ((kind == Kind.READY || kind == Kind.BUFFERED || kind == Kind.ALREADY_BUFFERED) != (receipt != null)) {
				throw new IllegalArgumentException("receipt presence does not match the decision");
			}
		}
	}

	/** The single record the caller may apply now, with the receipt that authorizes applying it. */
	public record Pending(Receipt receipt, ChunkCatchUp.Delta delta) {
		public Pending {
			Objects.requireNonNull(receipt, "receipt");
			Objects.requireNonNull(delta, "delta");
		}
	}

	/** One claim on the pending record. Only the first {@link #claim} for that record succeeds. */
	public record Claim(Receipt receipt) {
		public Claim {
			Objects.requireNonNull(receipt, "receipt");
		}
	}

	/**
	 * A retained record that can no longer continue the boundary because the applied tick is equal to or later
	 * than its own, or the record whose metadata conflicted with a known version. It stays retained and is never
	 * skipped; the caller replaces this receiver with a fresh snapshot.
	 */
	public record Stalled(Receipt receipt, ChunkCatchUp.Delta delta) {
		public Stalled {
			Objects.requireNonNull(receipt, "receipt");
			Objects.requireNonNull(delta, "delta");
		}
	}

	private record Entry(ChunkCatchUp.Delta delta, int bytes, Receipt receipt) {
	}

	private final ChunkCatchUp cursor;
	private final int maxRetainedRecords;
	private final long maxRetainedBytes;
	private final TreeMap<Long, Entry> retained = new TreeMap<>();
	private long retainedBytes;
	private Entry pending;
	private boolean pendingClaimed;
	private Entry stalled;

	/** Uses the documented default caps. */
	public ChunkDeltaReceiver(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary installedSnapshot) {
		this(scope, installedSnapshot, DEFAULT_RETAINED_RECORDS, DEFAULT_RETAINED_BYTES);
	}

	/**
	 * Create only after this snapshot is installed. A replacement snapshot needs a fresh baseline ID;
	 * records and receipts from the previous receiver are never relabelled.
	 */
	public ChunkDeltaReceiver(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary installedSnapshot,
			int maxRetainedRecords, long maxRetainedBytes) {
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(installedSnapshot, "installedSnapshot");
		if (maxRetainedRecords < 1) throw new IllegalArgumentException("retention must hold at least one record");
		if (maxRetainedBytes < 0) throw new IllegalArgumentException("negative byte cap");
		this.cursor = new ChunkCatchUp(scope, installedSnapshot);
		this.maxRetainedRecords = maxRetainedRecords;
		this.maxRetainedBytes = maxRetainedBytes;
	}

	/** The boundary the caller has confirmed as applied. Never advanced by {@link #offer}. */
	public ChunkCatchUp.Boundary applied() {
		return cursor.installed();
	}

	/**
	 * Classifies the record and, when it follows a gap, retains it. {@code bytes} is the retained
	 * payload size counted against the byte cap; it is not a protocol field. A refused record does not advance
	 * the applied boundary and does not change the retention counts. A conflict latches the receiver and
	 * withdraws any pending receipt.
	 */
	public Decision offer(ChunkCatchUp.Delta delta, int bytes) {
		Objects.requireNonNull(delta, "delta");
		if (bytes < 0) throw new IllegalArgumentException("negative record size");
		if (stalled != null) return new Decision(Kind.BLOCKED, null);
		switch (cursor.classify(delta)) {
			case WRONG_SCOPE:
				return new Decision(Kind.WRONG_SCOPE, null);
			case INVALID_BOUNDARY:
				return new Decision(Kind.INVALID_BOUNDARY, null);
			case ALREADY_REPRESENTED:
				return new Decision(Kind.ALREADY_APPLIED, null);
			case NEXT:
				return admitNext(delta, bytes);
			case GAP:
				break;
		}
		long version = delta.result().version();
		Entry known = retained.get(version);
		if (known != null) return duplicate(known, delta);
		if (retained.size() >= maxRetainedRecords) return new Decision(Kind.OVERFLOW, null);
		if (bytes > maxRetainedBytes - retainedBytes) return new Decision(Kind.OVERFLOW, null);
		Receipt receipt = new Receipt(delta.result().completedTick(), version);
		retained.put(version, new Entry(delta, bytes, receipt));
		retainedBytes += bytes;
		return new Decision(Kind.BUFFERED, receipt);
	}

	private Decision admitNext(ChunkCatchUp.Delta delta, int bytes) {
		long version = delta.result().version();
		if (pending != null) {
			if (pending.delta().result().completedTick() != delta.result().completedTick()) return conflict(pending);
			return new Decision(Kind.ALREADY_BUFFERED, pending.receipt());
		}
		pending = new Entry(delta, bytes, new Receipt(delta.result().completedTick(), version));
		pendingClaimed = false;
		return new Decision(Kind.READY, pending.receipt());
	}

	/**
	 * Latch the receiver on conflicting metadata for a pending or retained version. The pending admission is
	 * withdrawn so it cannot be applied once recovery is required, the conflicting record is kept, and every
	 * later offer is refused until the caller replaces the receiver with a fresh snapshot.
	 */
	private Decision conflict(Entry known) {
		stalled = known;
		pending = null;
		pendingClaimed = false;
		return new Decision(Kind.CONFLICT, null);
	}

	private Decision duplicate(Entry known, ChunkCatchUp.Delta delta) {
		if (known.delta().result().completedTick() != delta.result().completedTick()) return conflict(known);
		return new Decision(Kind.ALREADY_BUFFERED, known.receipt());
	}

	/** The single record the caller may apply now, if one continues the applied boundary. */
	public Optional<Pending> pending() {
		return pending == null ? Optional.empty()
			: Optional.of(new Pending(pending.receipt(), pending.delta()));
	}

	/**
	 * Claims the pending record for one application attempt. Only the first claim for that record succeeds, so two
	 * wrappers cannot both apply the same admitted receipt. A claim is released by {@link #noteApplied} on success
	 * or by a conflict latch that withdraws the pending record; there is no other release. Call on the serialized
	 * install thread; this class is not thread-safe.
	 */
	public Optional<Claim> claim() {
		if (pending == null || pendingClaimed) return Optional.empty();
		pendingClaimed = true;
		return Optional.of(new Claim(pending.receipt()));
	}

	/**
	 * Record an externally successful install of the pending record. Only the receipt this receiver
	 * issued for that record is accepted; any other receipt, including one for a different record with
	 * the same version, is refused with no state change. The caller must serialize validation,
	 * installation and this call.
	 */
	public boolean noteApplied(Receipt receipt) {
		if (receipt == null || pending == null || pending.receipt() != receipt) return false;
		if (!cursor.noteInstalled(pending.delta())) return false;
		pending = null;
		pendingClaimed = false;
		promote();
		return true;
	}

	private void promote() {
		Map.Entry<Long, Entry> first = retained.firstEntry();
		if (first == null) return;
		Entry next = first.getValue();
		switch (cursor.classify(next.delta())) {
			case NEXT -> {
				retained.remove(first.getKey());
				retainedBytes -= next.bytes();
				pending = next;
				pendingClaimed = false;
			}
			case GAP -> {
			}
			default -> stalled = next;
		}
	}

	/**
	 * The record that blocked this receiver, if one exists: a retained record that can no longer continue the
	 * boundary, or the record whose metadata conflicted. It stays retained, the receiver refuses further records
	 * and holds no pending admission, and the caller replaces it with a fresh snapshot rather than skipping it.
	 */
	public Optional<Stalled> stalled() {
		return stalled == null ? Optional.empty() : Optional.of(new Stalled(stalled.receipt(), stalled.delta()));
	}

	/** Records retained behind a gap. The pending record is not retained. */
	public int retainedRecords() {
		return retained.size();
	}

	/** Retained payload bytes counted against the byte cap. The pending record is not counted. */
	public long retainedBytes() {
		return retainedBytes;
	}
}
