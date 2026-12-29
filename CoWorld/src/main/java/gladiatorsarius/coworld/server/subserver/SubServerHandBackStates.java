package gladiatorsarius.coworld.server.subserver;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotRelay;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

/**
 * The child's side of a hand-back that the real server receives: it captures the unit's complete state and sends it up
 * the link, once while the source is still ticking and once at the tick the stop named.
 *
 * <p>The two states answer two different questions. The preparation is what the real server acknowledges readiness on
 * while this child keeps simulating, so it is captured at the tail it is taken at. The installation is the state at the
 * completed tick the stop named - the tick the member actually reached, which the reply also reports - and never the
 * stopped boundary one tick past it: that boundary exists for continuation, and a state captured there is a tick the
 * marker cannot describe. {@link #stopped(Map, long)} takes the stop's own ticks for exactly that reason and never
 * derives one.
 *
 * <p>A member's generation is the one the offer recorded for it, because that is what the receiving gate checks; a
 * member this child was offered no generation for is not sent at all. A state too large for one link frame is refused
 * with its reason rather than truncated: the part framing the other direction uses does not exist upwards yet, and a
 * truncated state would install as corruption.
 *
 * <p>The reader thread puts offers and stops here and the tick thread captures and sends, so the queue is touched under
 * this object's lock and every capture happens on the caller's thread, at the tail it names. Server thread only for
 * {@link #prepare(long)} and {@link #stopped(Map, long)}.
 */
public final class SubServerHandBackStates {
	/** One member's complete state at one completed tick, with the version that tick produced. */
	public record State(byte[] canonical, long version) {
		public State {
			Objects.requireNonNull(canonical, "canonical");
		}
	}

	/** Where a member's state comes from: null when the chunk cannot be captured at that tick. */
	@FunctionalInterface
	public interface Capture {
		State capture(Identifier dimension, ChunkPos chunk, long completedTick, long generation);
	}

	/** One frame to the real server, answering whether it reached the link. */
	@FunctionalInterface
	public interface Send {
		boolean frame(byte[] frame);
	}

	/** The most units this child holds a preparation for at once. An offer is cheap to send, so the queue is bounded. */
	public static final int MAX_PREPARED = 64;

	private final java.util.function.Supplier<UUID> session;
	private final Capture capture;
	private final Send send;
	/** Units whose preparation state has not been captured yet, in the order the offers arrived. */
	private final ArrayDeque<Long> prepared = new ArrayDeque<>();
	/** The generation each member of each attempt was offered at, which is what the receiving gate checks. */
	private final Map<Long, Map<ChunkPos, Long>> generations = new HashMap<>();
	private final Map<Long, TransferUnit> units = new HashMap<>();

	public SubServerHandBackStates(java.util.function.Supplier<UUID> session, Capture capture, Send send) {
		this.session = Objects.requireNonNull(session, "session");
		this.capture = Objects.requireNonNull(capture, "capture");
		this.send = Objects.requireNonNull(send, "send");
	}

	/**
	 * An offer this child sources and the real server receives. Its unit is captured at the next tail; an offer for any
	 * other destination is not this class's, because a transfer to another child sends no state here.
	 *
	 * @return whether the offer was taken
	 */
	public synchronized boolean offered(HandoverPackets.Offer offer) {
		if (offer == null || offer.unit() == null || offer.sourceGenerations() == null) return false;
		if (!HandoverPackets.OwnerRef.REAL_SERVER.equals(offer.destination())) return false;
		if (prepared.size() >= MAX_PREPARED && !prepared.contains(offer.attemptId())) return false;
		generations.put(offer.attemptId(), Map.copyOf(offer.sourceGenerations()));
		units.put(offer.attemptId(), offer.unit());
		if (!prepared.contains(offer.attemptId())) prepared.addLast(offer.attemptId());
		return true;
	}

	/**
	 * Capture and send every unit waiting for a preparation state, at this completed tick.
	 *
	 * @return how many members were sent
	 */
	public int prepare(long completedTick) {
		List<Long> taken;
		synchronized (this) {
			taken = new ArrayList<>(prepared);
			prepared.clear();
		}
		int sent = 0;
		for (var attemptId : taken) {
			TransferUnit unit;
			Map<ChunkPos, Long> gens;
			synchronized (this) {
				unit = units.get(attemptId);
				gens = generations.get(attemptId);
			}
			if (unit == null || gens == null) continue;
			sent += members(attemptId, unit, gens, chunk -> completedTick, "preparation");
		}
		return sent;
	}

	/**
	 * Capture and send the state of every member of a unit this tail just froze, at the tick the stop named for that
	 * member. The stop's own ticks are the only source of that boundary: a member the stop named no tick for is not
	 * sent, and the reply refuses the attempt for the same reason.
	 *
	 * @return how many members were sent
	 */
	public int stopped(Map<Long, SubServerStops.Pending> frozen, long completedTick) {
		int sent = 0;
		for (var entry : frozen.entrySet()) {
			var pending = entry.getValue();
			TransferUnit unit = pending.unit();
			Map<ChunkPos, Long> gens;
			synchronized (this) {
				gens = generations.get(entry.getKey());
			}
			if (unit == null || gens == null) continue;
			// The tick the stop named for the member itself, never the tail this runs at and never the boundary one
			// past it.
			var stoppedAt = pending.stoppedAt();
			sent += members(entry.getKey(), unit, gens, chunk -> stoppedAt.getOrDefault(chunk, -1L), "stop");
		}
		return sent;
	}

	/** Forget an attempt's generations, when it committed or aborted. */
	public synchronized void forget(long attemptId) {
		prepared.remove(attemptId);
		generations.remove(attemptId);
		units.remove(attemptId);
	}

	/** Forget everything, when the child stops. */
	public synchronized void clear() {
		prepared.clear();
		generations.clear();
		units.clear();
	}

	/**
	 * Capture and send every member of one unit. The completed tick is the one the state must describe; a member the
	 * stop named another tick for is captured at that member's own tick, because a unit's members can have stopped at
	 * different ticks.
	 */
	private int members(long attemptId, TransferUnit unit, Map<ChunkPos, Long> gens,
			java.util.function.ToLongFunction<ChunkPos> tickOf, String kind) {
		int sent = 0;
		for (var chunk : unit.chunks()) {
			long completedTick = tickOf.applyAsLong(chunk);
			if (completedTick < 0) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "the member reached no completed tick");
				continue;
			}
			Long generation = gens.get(chunk);
			if (generation == null) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "no generation was offered for the member");
				continue;
			}
			var state = capture.capture(unit.dimension(), chunk, completedTick, generation);
			if (state == null) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "the chunk cannot be captured at that tick");
				continue;
			}
			UUID session = this.session.get();
			if (session == null) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "no session has been accepted");
				continue;
			}
			byte[] frame;
			try {
				frame = SnapshotRelay.frame(new SnapshotPackets.Snapshot(session, unit.dimension(), chunk.x(),
					chunk.z(), completedTick, state.version(), generation, state.canonical()));
			} catch (IllegalArgumentException tooLarge) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "the state does not fit a link frame");
				continue;
			}
			if (!send.frame(frame)) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "the frame did not reach the link");
				continue;
			}
			sent++;
			CoWorldLog.debug("[subserver] hand-back state sent attempt={} chunk={},{},{} kind={} tick={} version={}",
				attemptId, unit.dimension(), chunk.x(), chunk.z(), kind, completedTick, state.version());
		}
		return sent;
	}
}
