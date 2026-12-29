package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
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

	/** Where the boundary an install anchored a member to comes from, which tells a produced tick from an anchored one. */
	public interface Anchors {
		Optional<SubServerChunkVersions.Boundary> anchored(Identifier dimension, ChunkPos position);
	}

	/**
	 * One member of a stopping unit that had a completed boundary when it was frozen: the tick it had reached, the lane
	 * it held and that lane's encoded window.
	 */
	public record Member(long stoppedAt, SubServerInputChannel.Taken lane, byte[] window) {
	}

	/**
	 * One stop in flight: the unit, and one entry per member that had a completed boundary when it was frozen.
	 *
	 * <p>A member with no boundary has no entry, which is how "this unit cannot be reported" is stored rather than a
	 * list kept in step with the others: the report refuses when the map does not name every chunk of the unit.
	 */
	public static final class Pending {
		private final TransferUnit unit;
		private final Map<ChunkPos, Member> members = new HashMap<>();
		/** Every lane the freeze took, including members with no boundary: a hand-back has to put all of them back. */
		private final Map<ChunkPos, SubServerInputChannel.Taken> lanes = new HashMap<>();
		private String refusal;
		private long capturedTick = Long.MIN_VALUE;
		/** The state id this attempt was answered with, so a retransmitted stop is not answered a second time. */
		private java.util.UUID stateId;

		private Pending(TransferUnit unit) {
			this.unit = unit;
		}

		public TransferUnit unit() { return unit; }

		/** The members that had a completed boundary at the freeze, one entry per chunk. */
		public Map<ChunkPos, Member> members() { return Map.copyOf(members); }

		/** The tick each member had reached, in the shape the reply is built from. */
		public Map<ChunkPos, Long> stoppedAt() {
			var ticks = new HashMap<ChunkPos, Long>();
			members.forEach((chunk, member) -> ticks.put(chunk, member.stoppedAt()));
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
		public Map<ChunkPos, SubServerInputChannel.Taken> frozen() { return Map.copyOf(lanes); }

		public String refusal() { return refusal; }

		/** Whether this attempt has been frozen, which is what {@link #capturedTick()} dates. */
		public boolean captured() { return capturedTick != Long.MIN_VALUE; }

		/** The tick this attempt was frozen at, or {@code Long.MIN_VALUE} when it has not been. */
		public long capturedTick() { return capturedTick; }

		/** The state id this attempt was answered with, or null when it has not been answered. */
		public java.util.UUID stateId() { return stateId; }

		/**
		 * Drops the lanes and the encoded windows: the reply that carried them went out, so the destination owns that
		 * bookkeeping now and there is nothing left for this child to put back.
		 */
		private void handedOver() {
			lanes.clear();
			members.replaceAll((chunk, member) -> new Member(member.stoppedAt(), member.lane(), null));
		}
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
		for (var entry : stops.entrySet()) {
			var pending = entry.getValue();
			if (pending.captured()) continue;
			pending.capturedTick = tick;
			captureOne(pending, boundaries, anchors, inputs);
			captured++;
		}
		return captured;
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
			// The lane is kept whether or not this member has a boundary: a member with no boundary refuses the reply,
			// and a refusal hands the unit back, so its lane has to come back too.
			if (lane != null) pending.lanes.put(chunk, lane);
			if (boundary.isEmpty()) {
				// No entry is the record of "this member cannot be reported"; the report refuses on the missing entry.
				continue;
			}
			pending.members.put(chunk, new Member(boundary.get().completedTick(), lane, window));
		}
		if (pending.members.size() != pending.unit.chunks().size() && pending.refusal == null) {
			// A member with no boundary refuses the whole reply, and it says so here rather than leaving the report to
			// discover it from a map that is one entry short. A refusal already recorded above is the more specific
			// one - the boundary was there and named an anchored tick - so it is not replaced by this.
			var unbound = new ArrayList<ChunkPos>(pending.unit.chunks());
			unbound.removeAll(pending.members.keySet());
			pending.refusal = "no completed boundary for " + unbound;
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
	 * Records the state id this attempt was answered with, which is what keeps a retransmission from answering again,
	 * and drops what the reply carried: up to the frame bound of windows per attempt, kept until commit or abort for a
	 * hand-back that can no longer happen.
	 */
	public void reported(long attemptId, java.util.UUID stateId) {
		var pending = stops.get(attemptId);
		if (pending == null) return;
		pending.stateId = stateId;
		pending.handedOver();
	}

	/** The attempt is the destination's now, so this child keeps nothing for it. */
	public void commit(long attemptId) {
		stops.remove(attemptId);
	}
}
