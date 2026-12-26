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
 * <p>Retention is bounded by {@link #DEFAULT_RETAINED_RECORDS} records and
 * {@link #DEFAULT_RETAINED_BYTES} bytes of retained payload. Those caps count retained entries and
 * caller-supplied retained bytes for this one baseline. They are not an age, version-distance, decoder or
 * payload-memory bound, and they say nothing about whether the producer still holds the data: the producer
 * retains {@code resend_history_ticks} ticks and {@code resend_history_bytes} bytes of resend history, so a
 * gap wider than that history cannot be filled at all. Exceeding either cap refuses the record with no state
 * change, and the caller requests a complete fresh snapshot at a known tick and version instead of skipping a
 * version. The pending record is held outside both caps, so the record that continues the boundary is always
 * admitted even when the caps are full.
 *
 * <p>The caller checks the pending receipt against the admission it is about to apply before any world change;
 * {@link #noteApplied} acknowledges that change afterwards and is not the first check.
 *
 * <p>A retained record can stop being able to continue the boundary after its predecessor installs, because the
 * new boundary's completed tick is no longer earlier than that record's tick. The receiver then reports it as
 * stalled, keeps it, refuses further records and never skips it; the caller recovers with a fresh snapshot.
 *
 * <p>This class does not apply payloads, validate ownership, handle no-change markers, send resend
 * requests or declare a chunk caught up. Having a pending record is not caught up: only an explicitly
 * identified completed tick and version establishes that, and handover still performs its own catch-up
 * at its later stop boundary. No live flow calls it yet.
 */
public final class ChunkDeltaReceiver {
	/** Retained-record cap, in the same units as the producer's default {@code resend_history_ticks}. */
	public static final int DEFAULT_RETAINED_RECORDS = 200;
	/** Retained-byte cap, matching the producer's default {@code resend_history_bytes}. */
	public static final long DEFAULT_RETAINED_BYTES = 64_000_000L;

	/** What happened to an offered record. Nothing here applies it. */
	public enum Kind {
		/** The record continues the applied boundary and is now the pending record. */
		READY,
		/** The record follows a gap and is retained until its predecessors arrive. */
		BUFFERED,
		/** The same record is already retained or pending; the duplicate payload is dropped. */
		ALREADY_BUFFERED,
		/** The version is already applied; the duplicate payload is dropped. */
		ALREADY_APPLIED,
		/** The version is known with different metadata; refused, no state change, request a snapshot. */
		CONFLICT,
		/** Another baseline's scope; refused, no state change. */
		WRONG_SCOPE,
		/** The record's versions do not form one step; refused, no state change. */
		INVALID_BOUNDARY,
		/** A retention cap is full; refused, no state change, request a fresh snapshot. */
		OVERFLOW,
		/** A retained record can no longer continue the boundary; replace this receiver with a fresh snapshot. */
		BLOCKED
	}

	/**
	 * The receiver's own admission identity for one record. It binds the exact metadata that was
	 * admitted to this receiver instance, so another record for the same version cannot stand in.
	 */
	public static final class Receipt {
		private final Object owner;
		private final long completedTick;
		private final long version;

		private Receipt(Object owner, long completedTick, long version) {
			this.owner = owner;
			this.completedTick = completedTick;
			this.version = version;
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof Receipt receipt && receipt.owner == owner
				&& receipt.completedTick == completedTick && receipt.version == version;
		}

		@Override
		public int hashCode() {
			return Objects.hash(System.identityHashCode(owner), completedTick, version);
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

	/**
	 * A retained record that can never continue the boundary because the applied tick has passed it. It stays
	 * retained and is never skipped; the caller replaces this receiver with a fresh snapshot.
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
	 * payload size counted against the byte cap; it is not a protocol field. A refused or conflicting
	 * record leaves the applied boundary, the pending record and every count unchanged.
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
		Receipt receipt = new Receipt(this, delta.result().completedTick(), version);
		retained.put(version, new Entry(delta, bytes, receipt));
		retainedBytes += bytes;
		return new Decision(Kind.BUFFERED, receipt);
	}

	private Decision admitNext(ChunkCatchUp.Delta delta, int bytes) {
		long version = delta.result().version();
		if (pending != null) {
			if (pending.delta().result().completedTick() != delta.result().completedTick()) {
				return new Decision(Kind.CONFLICT, null);
			}
			return new Decision(Kind.ALREADY_BUFFERED, pending.receipt());
		}
		pending = new Entry(delta, bytes, new Receipt(this, delta.result().completedTick(), version));
		return new Decision(Kind.READY, pending.receipt());
	}

	private static Decision duplicate(Entry known, ChunkCatchUp.Delta delta) {
		if (known.delta().result().completedTick() != delta.result().completedTick()) {
			return new Decision(Kind.CONFLICT, null);
		}
		return new Decision(Kind.ALREADY_BUFFERED, known.receipt());
	}

	/** The single record the caller may apply now, if one continues the applied boundary. */
	public Optional<Pending> pending() {
		return pending == null ? Optional.empty()
			: Optional.of(new Pending(pending.receipt(), pending.delta()));
	}

	/**
	 * Record an externally successful install of the pending record. Only the receipt this receiver
	 * issued for that record is accepted; any other receipt, including one for a different record with
	 * the same version, is refused with no state change. The caller must serialize validation,
	 * installation and this call.
	 */
	public boolean noteApplied(Receipt receipt) {
		if (receipt == null || pending == null || !pending.receipt().equals(receipt)) return false;
		if (!cursor.noteInstalled(pending.delta())) return false;
		pending = null;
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
			}
			case GAP -> {
			}
			default -> stalled = next;
		}
	}

	/**
	 * The retained record that can no longer continue the boundary, if one exists. It stays retained, the
	 * receiver refuses further records, and the caller replaces it with a fresh snapshot rather than skipping it.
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
