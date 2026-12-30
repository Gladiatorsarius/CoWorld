package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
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
	/** Where one member's completed boundary comes from: the driver that produced it, asked at the moment it is used. */
	public interface Boundaries {
		Optional<SubServerChunkVersions.Boundary> completed(Identifier dimension, ChunkPos position);
	}

	/**
	 * Where a member's install anchor comes from: the boundary the install itself put the chunk at, which no produced
	 * cycle moves. A stop compares it with the boundary the driver produced, so a produced boundary that still names the
	 * anchor is a member no cycle has reported a completed tick for.
	 */
	public interface Anchors {
		Optional<SubServerChunkVersions.Boundary> anchored(Identifier dimension, ChunkPos position);
	}

	/**
	 * One member of a stopping unit as the freeze found it: the tick it had reached, the lane it held and that lane's
	 * encoded window. Every field can be absent - a member with no completed boundary has no tick, a member with no lane
	 * has neither lane nor window - so one entry per chunk says everything the freeze learned, and the three questions
	 * the reply and the hand-back ask are answered by filtering it.
	 */
	public record Member(Long stoppedAt, SubServerInputChannel.Taken lane, byte[] window) {
	}

	/**
	 * One stop in flight: the unit, and one entry per member the freeze touched.
	 *
	 * <p>An entry names the tick the member had reached, the lane the freeze took and the window that lane held, and any
	 * of those can be absent - a member with no completed boundary has no tick, one with no lane has neither lane nor
	 * window. The reply refuses when a member has no tick, and the hand-back puts back every lane the freeze took.
	 */
	public static final class Pending {
		private final TransferUnit unit;
		/** One entry per chunk of the unit the freeze touched, whatever it found there. */
		private final Map<ChunkPos, Member> members = new HashMap<>();
		private String refusal;
		private long capturedTick = Long.MIN_VALUE;
		/** The state id this attempt was answered with, so a retransmitted stop is not answered a second time. */
		private java.util.UUID stateId;

		private Pending(TransferUnit unit) {
			this.unit = unit;
		}

		public TransferUnit unit() { return unit; }

		/** Every member the freeze touched, one entry per chunk, whether or not it had a boundary or a lane. */
		public Map<ChunkPos, Member> members() { return Map.copyOf(members); }

		/** The tick each member had reached, in the shape the reply is built from: the members that had one. */
		public Map<ChunkPos, Long> stoppedAt() {
			var ticks = new HashMap<ChunkPos, Long>();
			members.forEach((chunk, member) -> {
				if (member.stoppedAt() != null) ticks.put(chunk, member.stoppedAt());
			});
			return ticks;
		}

		/** The encoded window each member's lane held, for the members whose lane had one. */
		public Map<ChunkPos, byte[]> windows() {
			var windows = new HashMap<ChunkPos, byte[]>();
			members.forEach((chunk, member) -> {
				if (member.window() != null) windows.put(chunk, member.window());
			});
			return windows;
		}

		/** Every lane the freeze took, which is what an abort or a refused reply puts back. */
		public Map<ChunkPos, SubServerInputChannel.Taken> frozen() {
			var lanes = new HashMap<ChunkPos, SubServerInputChannel.Taken>();
			members.forEach((chunk, member) -> {
				if (member.lane() != null) lanes.put(chunk, member.lane());
			});
			return lanes;
		}

		/** The chunks of this unit the freeze found no completed boundary for, which is why a reply is refused. */
		private java.util.List<ChunkPos> unbound() {
			var unbound = new ArrayList<ChunkPos>();
			for (var entry : members.entrySet()) {
				if (entry.getValue().stoppedAt() == null) unbound.add(entry.getKey());
			}
			return unbound;
		}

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
	 * hold, encoded once, and then the lanes go. A stop already captured is left for {@link #nextToReport(long)}.
	 *
	 * @return how many attempts this call froze
	 */
	public int capture(Boundaries boundaries, Anchors anchors, SubServerInputChannel inputs, long tick) {
		int captured = 0;
		// A stable order, so which attempt is captured first does not depend on the map's layout, and a copy, so the
		// reader's aborts during this loop cannot change the set being walked.
		for (var entry : new java.util.TreeMap<>(stops).entrySet()) {
			var pending = entry.getValue();
			if (pending.captured()) continue;
			if (stops.get(entry.getKey()) != pending) {
				// The reader aborted this attempt after the copy was taken, and an aborted attempt has already been
				// handed back for its lanes to be restored: capturing it here would freeze lanes nothing puts back.
				continue;
			}
			pending.capturedTick = tick;
			captureOne(pending, boundaries, anchors, inputs);
			captured++;
		}
		return captured;
	}

	/**
	 * The attempts this book froze at one tail, keyed by attempt, for a caller that has work to do at the very tick the
	 * stop named: the hand-back's state has to be captured there, because a tail later is a different tick.
	 */
	public Map<Long, Pending> frozenAt(long tick) {
		var frozen = new HashMap<Long, Pending>();
		for (var entry : stops.entrySet()) {
			if (entry.getValue().capturedTick() == tick) frozen.put(entry.getKey(), entry.getValue());
		}
		return frozen;
	}

	private void captureOne(Pending pending, Boundaries boundaries, Anchors anchors,
			SubServerInputChannel inputs) {
		// The frame bound is spent per member as the windows are encoded, so a unit too large to travel stops encoding
		// at the bound instead of encoding every member and refusing afterwards.
		long budget = SubServerStopReply.room(pending.unit.chunks().size());
		long encoded = 0L;
		for (var chunk : pending.unit.chunks()) {
			var boundary = boundaries.completed(pending.unit.dimension(), chunk);
			var anchored = anchors.anchored(pending.unit.dimension(), chunk);
			if (boundary.isPresent() && anchored.isPresent()
					&& boundary.get().completedTick() == anchored.get().completedTick()) {
				// The boundary still names the tick an install anchored the chunk to, so no cycle has reported a
				// completed tick for it: either the unit has not ticked or the cycles run after this capture, and a reply
				// built now would name a tick nothing produced.
				pending.refusal = "no cycle has reported a completed tick for " + chunk;
			}
			var taken = inputs.takeSnapshot(new ChunkHashComparer.ChunkKey(pending.unit.dimension(), chunk));
			byte[] window = null;
			SubServerInputChannel.Taken lane = null;
			if (taken.isPresent()) {
				var held = taken.get();
				// The lane is kept whether or not this member's window can be encoded: a refused reply hands the unit
				// back, and every lane it froze has to come back with it, not only the ones that fitted the frame.
				lane = held;
				if (pending.refusal == null) {
					try {
						byte[] bytes = InputSnapshotCodecs.BLOCK_UPDATES.encode(held.window());
						encoded += bytes.length;
						if (encoded > budget) {
							pending.refusal = "bookkeeping does not fit the frame: " + encoded + " bytes";
						} else {
							window = bytes;
						}
					} catch (java.io.IOException | RuntimeException notEncodable) {
						pending.refusal = "bookkeeping for " + chunk + " does not encode: " + notEncodable.getMessage();
					}
				}
			}
			// One entry per chunk, whatever was found: the lane comes back on a hand-back whether or not the member had
			// a boundary, and a member with no boundary is what refuses the reply.
			pending.members.put(chunk, new Member(boundary.map(SubServerChunkVersions.Boundary::completedTick)
				.orElse(null), lane, window));
		}
		if (pending.refusal == null) {
			// A member with no boundary refuses the whole reply, and it says so here rather than leaving the report to
			// discover it from an entry that names no tick. A refusal already recorded above is the more specific one -
			// the boundary was there and named an anchored tick - so it is not replaced by this.
			var unbound = pending.unbound();
			if (!unbound.isEmpty()) pending.refusal = "no completed boundary for " + unbound;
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
		 * <p>Returning true obliges the caller to call {@link SubServerStops#reported} with the state id it sent. An answer
		 * that claims the reply went out and never records it leaves the attempt selected forever - {@link
		 * SubServerStops#drain} picks whatever is not answered yet - so the tick tail spins inside one tick instead of
		 * refusing and moving on.
		 *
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

	/**
	 * Records the state id this attempt was answered with, which is what keeps a retransmission from answering again.
	 *
	 * <p>What the freeze took stays in the book until the attempt commits or is aborted. An abort after the marker went
	 * out leaves the unit this child's and its lanes have to come back with it, so the lanes and the windows they
	 * carried are kept; the chunk keeps its frozen mark for the same reason, and that mark is also what refuses a
	 * delivery to a unit that is stopping.
	 */
	public void reported(long attemptId, java.util.UUID stateId) {
		var pending = stops.get(attemptId);
		if (pending != null) pending.stateId = stateId;
	}

	/** The attempt is the destination's now, so this child keeps nothing for it. */
	public void commit(long attemptId) {
		stops.remove(attemptId);
	}
}
