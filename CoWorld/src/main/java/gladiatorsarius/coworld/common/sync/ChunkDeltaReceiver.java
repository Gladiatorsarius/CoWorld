package gladiatorsarius.coworld.common.sync;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Holds one chunk baseline's out-of-order deltas inside documented bounds. Use on the serialized
 * install thread. It separates an accepted buffered record from the applied boundary: offering a
 * record never applies it, and only a caller-confirmed install advances that boundary.
 *
 * <p>Defaults mirror the producer's retained history, {@code resend_history_ticks} records and
 * {@code resend_history_bytes} bytes. A gap wider than that history cannot be filled from resends,
 * so exceeding either bound refuses the record instead of growing without limit. The caller then
 * requests a complete fresh snapshot at a known tick and version.
 *
 * <p>This class does not apply payloads, validate ownership, handle no-change markers, send resend
 * requests or declare a chunk caught up. Being ready to apply is not caught up: only an explicitly
 * identified completed tick and version establishes that, and handover still performs its own
 * catch-up at its later stop boundary. No live flow calls it yet.
 */
public final class ChunkDeltaReceiver {
	/** Same bound as the producer's default {@code resend_history_ticks}. */
	public static final int DEFAULT_BUFFERED_RECORDS = 200;
	/** Same bound as the producer's default {@code resend_history_bytes}. */
	public static final long DEFAULT_BUFFERED_BYTES = 64_000_000L;

	/** What happened to an offered record. Nothing here applies it. */
	public enum Admission {
		/** The record continues the applied boundary and may be applied now. */
		READY,
		/** The record follows a gap and is retained until its predecessors arrive. */
		BUFFERED,
		/** An identical version is already retained; the duplicate payload is dropped. */
		ALREADY_BUFFERED,
		/** The version is already applied; the duplicate payload is dropped. */
		ALREADY_APPLIED,
		/** Another baseline's scope; the record is refused and no state changes. */
		WRONG_SCOPE,
		/** The record's versions do not form one step; refused, no state changes. */
		INVALID_BOUNDARY,
		/** The bound is full; refused, no state changes, request a fresh snapshot. */
		OVERFLOW
	}

	private record Entry(ChunkCatchUp.Delta delta, int bytes) {
	}

	private final ChunkCatchUp cursor;
	private final int maxRecords;
	private final long maxBytes;
	private final TreeMap<Long, Entry> buffered = new TreeMap<>();
	private long bufferedBytes;

	/** Uses the documented default bounds. */
	public ChunkDeltaReceiver(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary installedSnapshot) {
		this(scope, installedSnapshot, DEFAULT_BUFFERED_RECORDS, DEFAULT_BUFFERED_BYTES);
	}

	/**
	 * Create only after this snapshot is installed. A replacement snapshot needs a fresh baseline
	 * ID; records buffered under the old baseline are never relabelled.
	 */
	public ChunkDeltaReceiver(ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary installedSnapshot,
			int maxBufferedRecords, long maxBufferedBytes) {
		Objects.requireNonNull(scope, "scope");
		Objects.requireNonNull(installedSnapshot, "installedSnapshot");
		if (maxBufferedRecords < 1) throw new IllegalArgumentException("buffer must hold at least one record");
		if (maxBufferedBytes < 0) throw new IllegalArgumentException("negative byte bound");
		this.cursor = new ChunkCatchUp(scope, installedSnapshot);
		this.maxRecords = maxBufferedRecords;
		this.maxBytes = maxBufferedBytes;
	}

	/** The boundary the caller has confirmed as applied. Never advanced by {@link #offer}. */
	public ChunkCatchUp.Boundary applied() {
		return cursor.installed();
	}

	/**
	 * Classifies and, when it follows a gap, retains the record. {@code bytes} is the retained payload
	 * size for the bounds; it is not a protocol field. A refused record leaves every count unchanged.
	 */
	public Admission offer(ChunkCatchUp.Delta delta, int bytes) {
		Objects.requireNonNull(delta, "delta");
		if (bytes < 0) throw new IllegalArgumentException("negative record size");
		switch (cursor.classify(delta)) {
			case WRONG_SCOPE:
				return Admission.WRONG_SCOPE;
			case INVALID_BOUNDARY:
				return Admission.INVALID_BOUNDARY;
			case ALREADY_REPRESENTED:
				return Admission.ALREADY_APPLIED;
			case NEXT:
				return Admission.READY;
			case GAP:
				break;
		}
		long version = delta.result().version();
		if (buffered.containsKey(version)) return Admission.ALREADY_BUFFERED;
		if (buffered.size() >= maxRecords) return Admission.OVERFLOW;
		if (bytes > maxBytes - bufferedBytes) return Admission.OVERFLOW;
		buffered.put(version, new Entry(delta, bytes));
		bufferedBytes += bytes;
		return Admission.BUFFERED;
	}

	/**
	 * The single retained record that now continues the applied boundary because its predecessors were
	 * applied. The caller applies its payload and then reports the install through {@link #noteApplied}.
	 * Records offered as {@link Admission#READY} are never retained and are not returned here.
	 */
	public Optional<ChunkCatchUp.Delta> nextReady() {
		Map.Entry<Long, Entry> first = buffered.firstEntry();
		if (first == null) return Optional.empty();
		ChunkCatchUp.Delta delta = first.getValue().delta();
		return cursor.classify(delta) == ChunkCatchUp.Decision.NEXT ? Optional.of(delta) : Optional.empty();
	}

	/**
	 * Whether a record retained behind a gap became applicable because its predecessors were applied.
	 * A record offered as {@link Admission#READY} is not retained, so this says nothing about it. This
	 * is not a caught-up claim.
	 */
	public boolean ready() {
		return nextReady().isPresent();
	}

	/**
	 * Record an externally successful install of the next record and drop it from the buffer. The
	 * caller must serialize validation, installation and this call. Any other record is refused and
	 * the applied boundary is unchanged.
	 */
	public boolean noteApplied(ChunkCatchUp.Delta delta) {
		if (!cursor.noteInstalled(delta)) return false;
		Entry removed = buffered.remove(delta.result().version());
		if (removed != null) bufferedBytes -= removed.bytes();
		return true;
	}

	/** Retained records, applied or not. */
	public int bufferedRecords() {
		return buffered.size();
	}

	/** Retained payload bytes counted against the byte bound. */
	public long bufferedBytes() {
		return bufferedBytes;
	}
}
