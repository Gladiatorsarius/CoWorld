package gladiatorsarius.coworld.common.handover.control;

import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.world.level.ChunkPos;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Source-side stop/cancel bookkeeping for either a local or a remote simulation role. Use on one
 * serialized endpoint, including native observations. The caller authenticates the coordinator,
 * binds its session to a strictly increasing local epoch, and verifies the offer and current source
 * generations before registering. Delivery handlers cannot open epochs or register attempts.
 * Nothing here pauses, resumes, sends a marker or acknowledgement, or grants tick authority.
 */
public final class SourceHandoverFence {
	public record Attempt(long epoch, long id, TransferUnit unit, Map<ChunkPos, Long> sourceGenerations) {
		public Attempt {
			Objects.requireNonNull(unit, "unit");
			sourceGenerations = Map.copyOf(sourceGenerations);
			if (epoch < 0 || id <= 0 || !unit.chunks().equals(sourceGenerations.keySet())
					|| sourceGenerations.values().stream().anyMatch(generation -> generation < 0)) {
				throw new IllegalArgumentException("invalid source attempt");
			}
		}
	}

	public record Frontier(long completedTick, long version) {
		public Frontier {
			if (completedTick < 0 || version < 0) throw new IllegalArgumentException("negative chunk frontier");
		}
	}

	/** Exact completed state reported by the native source; the state ID is a correlation ID. */
	public record Boundary(Map<ChunkPos, Frontier> chunks, UUID stateId) {
		public Boundary {
			chunks = Map.copyOf(chunks);
			Objects.requireNonNull(stateId, "stateId");
		}
	}

	/** Immutable historical receipt of an accepted caller observation, not proof or authority. */
	public static final class StoppedReceipt {
		private final Attempt attempt;
		private final Map<ChunkPos, Long> lastCompletedTicksAtStop;
		private final Boundary boundary;

		private StoppedReceipt(Entry entry, Boundary boundary) {
			this.attempt = entry.attempt;
			this.lastCompletedTicksAtStop = entry.stopBase;
			this.boundary = boundary;
		}

		public Attempt attempt() { return attempt; }
		public Map<ChunkPos, Long> lastCompletedTicksAtStop() { return lastCompletedTicksAtStop; }
		public Boundary boundary() { return boundary; }
	}

	public enum CancelStatus { IGNORED, FENCED_BEFORE_ARM, NEEDS_NATIVE, NATIVE_APPLIED }
	public record Cancellation(CancelStatus status, Optional<Boundary> boundary) {}

	private enum Phase { OPEN, ARMED, STOPPED, CANCEL_PENDING, SUPPRESSED, CANCELED, REVOKED }

	private final Map<Long, Entry> entries = new HashMap<>();
	private final int capacity;
	private long epoch = -1;
	private long retiredThrough;
	private boolean open;

	public SourceHandoverFence(int capacity) {
		if (capacity <= 0) throw new IllegalArgumentException("non-positive fence capacity");
		this.capacity = capacity;
	}

	/** Open only a newer verified epoch, after closing the last epoch. */
	public boolean openEpoch(long nextEpoch) {
		if (open || nextEpoch <= epoch) return false;
		epoch = nextEpoch;
		retiredThrough = 0;
		open = true;
		return true;
	}

	/** Closing an epoch never drops a live attempt, even if its coordinator went away. */
	public boolean closeEpoch(long closingEpoch) {
		if (!open || closingEpoch != epoch || entries.values().stream().anyMatch(Entry::live)) return false;
		entries.clear();
		open = false;
		return true;
	}

	/**
	 * Register the caller-verified exact offer before accepting stop/cancel delivery. Full retention
	 * or an overlapping live attempt fails closed; there is no expiry or oldest-entry eviction.
	 */
	public boolean register(Attempt attempt) {
		if (!open || attempt.epoch() != epoch || attempt.id() <= retiredThrough
				|| entries.containsKey(attempt.id()) || entries.size() == capacity) return false;
		for (var entry : entries.values()) {
			var other = entry.attempt.unit();
			if (entry.live() && other.dimension().equals(attempt.unit().dimension())
					&& !Collections.disjoint(other.chunks(), attempt.unit().chunks())) return false;
		}
		entries.put(attempt.id(), new Entry(attempt));
		return true;
	}

	/**
	 * Arm once using the actual last completed ticks at receipt. True is fresh bookkeeping only,
	 * not proof of a stop. Duplicates never replace the predecessor ticks or choose another M.
	 */
	public boolean requestStop(Attempt attempt, Map<ChunkPos, Long> lastCompletedTicks) {
		var entry = find(attempt);
		if (entry == null || entry.phase != Phase.OPEN) return false;
		var ticks = Map.copyOf(lastCompletedTicks);
		if (!attempt.unit().chunks().equals(ticks.keySet())
				|| ticks.values().stream().anyMatch(tick -> tick < 0 || tick >= Long.MAX_VALUE - 1)) return false;
		entry.stopBase = ticks;
		entry.phase = Phase.ARMED;
		return true;
	}

	/**
	 * Record caller-observed native stop at the next completed tick for every member. A native
	 * completion observed during cancellation is still evidence, not authority to publish a marker.
	 */
	public boolean recordStopped(Attempt attempt, Boundary boundary) {
		var entry = find(attempt);
		if (!acceptsStopped(entry, boundary)) return false;
		recordAcceptedStop(entry, boundary);
		return true;
	}

	/**
	 * Record the observation using the same attempt object registered by the caller. Return a
	 * receipt only on a fresh acceptance before cancellation. During cancellation a valid stop is
	 * still recorded for exact resume, but returns no receipt. A returned receipt is historical;
	 * retaining it does not show that the source is still stopped or has permission to publish.
	 */
	public Optional<StoppedReceipt> recordStoppedWithReceipt(Attempt attempt, Boundary boundary) {
		if (attempt == null || boundary == null) return Optional.empty();
		var entry = find(attempt);
		if (entry == null || entry.attempt != attempt || !acceptsStopped(entry, boundary)) return Optional.empty();
		var receipt = entry.phase == Phase.ARMED ? new StoppedReceipt(entry, boundary) : null;
		recordAcceptedStop(entry, boundary);
		return Optional.ofNullable(receipt);
	}

	private static boolean acceptsStopped(Entry entry, Boundary boundary) {
		if (entry == null || (entry.phase != Phase.ARMED && entry.phase != Phase.CANCEL_PENDING)
				|| entry.stopped != null || !entry.attempt.unit().chunks().equals(boundary.chunks().keySet())) return false;
		for (var member : entry.stopBase.entrySet()) {
			if (boundary.chunks().get(member.getKey()).completedTick() != member.getValue() + 1) return false;
		}
		return true;
	}

	private static void recordAcceptedStop(Entry entry, Boundary boundary) {
		entry.stopped = boundary;
		entry.stopBase = null;
		if (entry.phase == Phase.ARMED) entry.phase = Phase.STOPPED;
	}

	/** Fence subsequent stop deliveries; a previous arm requires an explicit native observation. */
	public Cancellation cancel(Attempt attempt) {
		var entry = find(attempt);
		if (entry == null || entry.phase == Phase.REVOKED) {
			return new Cancellation(CancelStatus.IGNORED, Optional.empty());
		}
		if (entry.phase == Phase.OPEN) entry.phase = Phase.SUPPRESSED;
		if (entry.phase == Phase.SUPPRESSED) return new Cancellation(CancelStatus.FENCED_BEFORE_ARM, Optional.empty());
		if (entry.phase == Phase.CANCELED) {
			return new Cancellation(CancelStatus.NATIVE_APPLIED, Optional.ofNullable(entry.stopped));
		}
		entry.phase = Phase.CANCEL_PENDING;
		return new Cancellation(CancelStatus.NEEDS_NATIVE, Optional.ofNullable(entry.stopped));
	}

	/** Call only after native code proves this exact arm was disarmed and cannot apply a late stop. */
	public boolean confirmDisarmed(Attempt attempt) {
		var entry = find(attempt);
		if (entry == null || entry.phase != Phase.CANCEL_PENDING || entry.stopped != null) return false;
		entry.stopBase = null;
		entry.phase = Phase.CANCELED;
		return true;
	}

	/** Call only after observing native resumption of this attempt from the exact stopped state. */
	public boolean confirmResumed(Attempt attempt, Boundary resumedFrom) {
		var entry = find(attempt);
		if (entry == null || entry.phase != Phase.CANCEL_PENDING || entry.stopped == null
				|| !entry.stopped.equals(resumedFrom)) return false;
		entry.phase = Phase.CANCELED;
		return true;
	}

	/**
	 * Retire after caller-verified commitment or failure reclaim has irrevocably revoked the old
	 * authority and fenced pending native work. This is not evidence that cancellation was applied.
	 */
	public boolean retireAfterRevocation(Attempt attempt) {
		var entry = find(attempt);
		if (entry == null || !entry.live()) return false;
		entry.phase = Phase.REVOKED;
		entry.stopBase = null;
		entry.stopped = null;
		return true;
	}

	/**
	 * Compact a caller-verified retirement watermark. Every ID through it must be irrevocably
	 * retired and no longer need a reply, including IDs never registered here. No live entry is
	 * removed. The watermark rejects stale registration even after tombstones are reclaimed.
	 */
	public boolean retireThrough(long retiringEpoch, long throughId) {
		if (!open || retiringEpoch != epoch || throughId <= retiredThrough) return false;
		for (var entry : entries.values()) {
			if (entry.attempt.id() <= throughId && entry.live()) return false;
		}
		entries.keySet().removeIf(id -> id <= throughId);
		retiredThrough = throughId;
		return true;
	}

	private Entry find(Attempt attempt) {
		if (!open || attempt.epoch() != epoch) return null;
		var entry = entries.get(attempt.id());
		return entry != null && entry.attempt.equals(attempt) ? entry : null;
	}

	private static final class Entry {
		private final Attempt attempt;
		private Phase phase = Phase.OPEN;
		private Map<ChunkPos, Long> stopBase;
		private Boundary stopped;

		private Entry(Attempt attempt) {
			this.attempt = attempt;
		}

		private boolean live() {
			return switch (phase) {
				case OPEN, ARMED, STOPPED, CANCEL_PENDING -> true;
				case SUPPRESSED, CANCELED, REVOKED -> false;
			};
		}
	}
}
