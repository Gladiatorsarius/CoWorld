package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.inputsync.InputReplayWindow;
import gladiatorsarius.coworld.common.protocol.InputPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The stops this child is holding: one entry per attempt, put there by the link reader and frozen at a tick tail.
 *
 * <p>A stop is captured once - each member's completed tick, and the bookkeeping its lane holds encoded once - and its
 * lanes are dropped at that same moment, because a unit that is stopping must not apply another action: a window that
 * kept moving would report actions as pending that this child goes on to apply. A retransmitted stop names the same
 * attempt and keeps the capture already in hand; an aborted attempt drops it, because a hand-back that was cancelled
 * has no reply to give.
 *
 * <p>A stop is answered at a later tail than the one that froze it, because the reply names the completed tick after the
 * stop and that tick's version only exists once it has completed. An answered attempt stays in the book with its state
 * id, so a retransmitted stop is not answered again with a second id, and leaves only when the attempt commits or is
 * aborted.
 *
 * <p>The map is concurrent because the reader thread puts and removes while the tick thread captures and answers; each
 * entry is only ever touched by the tick thread after it was put.
 */
public final class SubServerStops {
	/** One member's frozen lane: the scope it was at and the window it held. */
	public record Frozen(java.util.UUID ownerSession, long generation,
			InputReplayWindow.Snapshot<ChunkHashComparer.ChunkKey, InputPackets.BlockUpdate> window) {
	}

	/** One stop in flight: the unit, the boundary each member had, and the bookkeeping its lane held. */
	public static final class Pending {
		private final TransferUnit unit;
		private final Map<ChunkPos, Long> stoppedAt = new HashMap<>();
		private final Map<ChunkPos, SubServerChunkVersions.Boundary> frontier = new HashMap<>();
		private final Map<ChunkPos, byte[]> windows = new HashMap<>();
		/** What each member's lane held at the freeze, kept so an abort or a refused reply can put the lane back. */
		private final Map<ChunkPos, Frozen> frozen = new HashMap<>();
		private final List<ChunkPos> unbound = new ArrayList<>();
		private String refusal;
		private long capturedTick = Long.MIN_VALUE;
		/** The state id this attempt was answered with, so a retransmitted stop is not answered a second time. */
		private java.util.UUID stateId;

		private Pending(TransferUnit unit) {
			this.unit = unit;
		}

		public TransferUnit unit() { return unit; }
		public Map<ChunkPos, Long> stoppedAt() { return stoppedAt; }
		public Map<ChunkPos, SubServerChunkVersions.Boundary> frontier() { return frontier; }
		public Map<ChunkPos, byte[]> windows() { return Map.copyOf(windows); }

		/** The lane each member held when the unit was frozen, which is what an abort puts back. */
		public Map<ChunkPos, Frozen> frozen() { return Map.copyOf(frozen); }
		public String refusal() { return refusal; }

		/** Whether this attempt has been frozen, which is what {@link #capturedTick()} dates. */
		public boolean captured() { return capturedTick != Long.MIN_VALUE; }

		/** The tick this attempt was frozen at, or {@code Long.MIN_VALUE} when it has not been. */
		public long capturedTick() { return capturedTick; }

		/** The state id this attempt was answered with, or null when it has not been answered. */
		public java.util.UUID stateId() { return stateId; }
	}

	/**
	 * The most attempts this book holds at once. One entry per Stop frame that is only removed on commit or abort would
	 * otherwise grow without bound, each holding a window and a frozen lane per member.
	 */
	public static final int MAX_HELD_STOPS = 64;

	/** What happened to a stop that arrived: it is new, it repeats one already held, or the book is full. */
	public enum Admission { NEW, DUPLICATE, FULL }

	private final Map<Long, Pending> stops = new ConcurrentHashMap<>();

	public Admission stop(long attemptId, TransferUnit unit) {
		// A retransmission costs nothing, so it is answered as a duplicate even when the book is full; only a stop this
		// book would have to hold is refused for room.
		if (stops.containsKey(attemptId)) return Admission.DUPLICATE;
		if (stops.size() >= MAX_HELD_STOPS) return Admission.FULL;
		return stops.putIfAbsent(attemptId, new Pending(unit)) == null ? Admission.NEW : Admission.DUPLICATE;
	}

	/**
	 * Drops an aborted attempt and hands back what it froze, so the caller can put the unit's lanes back: an aborted
	 * hand-back leaves the unit this child's, and a lane that was never restored would stop applying outside inputs for
	 * good.
	 *
	 * @return the frozen attempt, or null when there was nothing to drop
	 */
	public Pending abort(long attemptId) {
		return stops.remove(attemptId);
	}

	public boolean isEmpty() {
		return stops.isEmpty();
	}

	/**
	 * Freezes every stop that arrived since the last tail: its members' completed ticks and the bookkeeping their lanes
	 * hold, encoded once, and then the lanes go. A stop already captured is left for {@link #nextToReport()}.
	 *
	 * @return how many attempts this call froze
	 */
	public int capture(SubServerChunkVersions versions, SubServerInputChannel inputs, long tick) {
		int captured = 0;
		for (var entry : stops.entrySet()) {
			var pending = entry.getValue();
			if (pending.captured()) continue;
			pending.capturedTick = tick;
			captureOne(pending, versions, inputs);
			captured++;
		}
		return captured;
	}

	private void captureOne(Pending pending, SubServerChunkVersions versions, SubServerInputChannel inputs) {
		// The frame bound is spent per member as the windows are encoded, so a unit too large to travel stops encoding
		// at the bound instead of encoding every member and refusing afterwards.
		long budget = SubServerStopReply.MAX_ENCODED_BYTES
			- ((long) SubServerStopReply.PER_MEMBER_BYTES * pending.unit.chunks().size()
				+ SubServerStopReply.STATE_OVERHEAD_BYTES);
		long encoded = 0L;
		for (var chunk : pending.unit.chunks()) {
			versions.boundary(pending.unit.dimension(), chunk).ifPresentOrElse(member -> {
				pending.stoppedAt.put(chunk, member.completedTick());
				pending.frontier.put(chunk, member);
			}, () -> pending.unbound.add(chunk));
			var key = new ChunkHashComparer.ChunkKey(pending.unit.dimension(), chunk);
			var lane = inputs.lane(key);
			var window = inputs.takeSnapshotAndForget(key);
			if (window.isPresent()) {
				lane.ifPresent(held -> pending.frozen.put(chunk,
					new Frozen(held.ownerSession(), held.generation(), window.get())));
				if (pending.refusal != null) continue;
				try {
					byte[] bytes = InputSnapshotCodecs.BLOCK_UPDATES.encode(window.get());
					encoded += bytes.length;
					if (encoded > budget) {
						pending.refusal = "bookkeeping does not fit the frame: " + encoded + " bytes";
						continue;
					}
					pending.windows.put(chunk, bytes);
				} catch (java.io.IOException | RuntimeException notEncodable) {
					pending.refusal = "bookkeeping for " + chunk + " does not encode: " + notEncodable.getMessage();
				}
			}
		}
		if (!pending.unbound.isEmpty()) {
			pending.refusal = "no completed boundary for " + pending.unbound;
		}
	}

	/**
	 * The next attempt to answer, or null when none is due. An attempt frozen at this very tail is not due: the reply
	 * names the completed tick after the stop, and that tick has to have completed before its version exists. The entry
	 * stays in the book once answered, so a retransmitted stop is not answered a second time with a second state id.
	 */
	public Map.Entry<Long, Pending> nextToReport(long tick) {
		for (var entry : stops.entrySet()) {
			var pending = entry.getValue();
			if (!pending.captured() || pending.stateId != null || pending.capturedTick >= tick) continue;
			return Map.entry(entry.getKey(), pending);
		}
		return null;
	}

	/** What answering one attempt did: the reply went out, or it was refused and the unit stays this child's. */
	public interface Answer {
		/**
		 * @return true when the reply went out, false when it was refused
		 */
		boolean answer(long attemptId, Pending pending);
	}

	/**
	 * Answers every attempt that is due, taking a refused one out of the book as it goes. A refusal that left its
	 * attempt in place would be selected again on the next pass - the selection is "not answered yet" - so a refusing
	 * reply inside the tick tail would spin there forever, which is the one thing a tail must never do.
	 *
	 * @return how many attempts were answered
	 */
	public int drain(long tick, Answer answer) {
		int answered = 0;
		Map.Entry<Long, Pending> next;
		while ((next = nextToReport(tick)) != null) {
			if (answer.answer(next.getKey(), next.getValue())) {
				answered++;
			} else {
				stops.remove(next.getKey());
			}
		}
		return answered;
	}

	/** Records the state id this attempt was answered with, which is what keeps a retransmission from answering again. */
	public void reported(long attemptId, java.util.UUID stateId) {
		var pending = stops.get(attemptId);
		if (pending != null) pending.stateId = stateId;
	}

	/** The attempt is the destination's now, so this child keeps nothing for it. */
	public void commit(long attemptId) {
		stops.remove(attemptId);
	}
}
