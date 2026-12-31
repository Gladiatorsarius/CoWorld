package gladiatorsarius.coworld.server.subserver;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotPackets;
import gladiatorsarius.coworld.common.protocol.SnapshotParts;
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
 * marker cannot describe. {@link #stopped(Map)} takes the stop's own ticks for exactly that reason and never derives
 * one.
 *
 * <p>A capture that refuses is not a member this child gives up on. The light gate can be busy, a neighbour update can
 * be queued and a chunk can be briefly unloaded, all of which pass; the unit stays queued with the members it has not
 * sent yet and is asked again at the next tail, so a transient refusal costs a tail instead of the whole attempt. A
 * member is not sent twice at the same boundary: the receiving side would count a second state of that boundary as a
 * duplicate and spend the attempt's byte allowance on it. The attempt's own offer timeout is what ends the wait. The
 * state at the stop is different: it is captured once, at the tail that froze the stop, and a refusal there is not
 * retried, because the stop has already been answered and no later tail asks again.
 *
 * <p>The unit stays held until the attempt commits or aborts, because a stop always follows a readiness and the state at
 * the stop tick needs the generations the offer recorded. The preparation ends at the stop: nothing is prepared for the
 * unit again.
 *
 * <p>A member's generation is the one the offer recorded for it, because that is what the receiving gate checks. A
 * state too large for one link frame travels as parts, each carrying the same boundary, the same generation and its own
 * index: the receiving side reassembles them and refuses a repeat, a missing index or a total past its own bound, so
 * nothing is truncated. The wire allows a state up to the snapshot bound, which the part framing covers whole.
 *
 * <p>The reader thread puts offers and stops here and the tick thread captures and sends, so the queue is touched under
 * this object's lock and every capture happens on the caller's thread, at the tail it names. Server thread only for
 * {@link #prepare(long)} and {@link #stopped(Map)}.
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
		State capture(Identifier dimension, ChunkPos chunk, long completedTick);
	}

	/** One frame to the real server, answering whether it reached the link. */
	@FunctionalInterface
	public interface Send {
		boolean frame(byte[] frame);
	}

	/** The most units this child holds a preparation for at once. An offer is cheap to send, so the queue is bounded. */
	public static final int MAX_PREPARED = 64;
	/** One unit whose preparation is not complete yet, with the members it has already sent. */
	private static final class Prepared {
		private final TransferUnit unit;
		private final Map<ChunkPos, Long> generations;
		private final Set<ChunkPos> sent = new LinkedHashSet<>();

		private Prepared(TransferUnit unit, Map<ChunkPos, Long> generations) {
			this.unit = unit;
			this.generations = generations;
		}

		private boolean complete() {
			return sent.containsAll(unit.chunks());
		}
	}

	private final java.util.function.Supplier<UUID> session;
	private final Capture capture;
	private final Send send;
	/** Names the set a split state's parts share, so the receiving side can tell two states of one chunk apart. */
	private long nextSnapshotId = 1L;
	/** Units whose preparation is not complete yet, in the order the offers arrived. */
	private final ArrayDeque<Long> order = new ArrayDeque<>();
	private final Map<Long, Prepared> prepared = new HashMap<>();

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
		if (prepared.size() >= MAX_PREPARED && !prepared.containsKey(offer.attemptId())) {
			CoWorldLog.debug("[subserver] hand-back state not prepared attempt={} reason={}", offer.attemptId(),
				"the book is full");
			return false;
		}
		if (prepared.containsKey(offer.attemptId())) return true;
		prepared.put(offer.attemptId(), new Prepared(offer.unit(), Map.copyOf(offer.sourceGenerations())));
		order.addLast(offer.attemptId());
		return true;
	}

	/**
	 * Capture and send the members of every unit still waiting for a preparation state, at this completed tick. A
	 * member that cannot be captured stays queued for the next tail; a unit whose members all went out leaves the
	 * queue but stays held, because the stop's own state still needs its generations.
	 *
	 * @return how many members were sent
	 */
	public int prepare(long completedTick) {
		List<Long> taken;
		synchronized (this) {
			if (order.isEmpty()) return 0;
			taken = new ArrayList<>(order);
			order.clear();
		}
		int sent = 0;
		for (var attemptId : taken) {
			Prepared entry;
			synchronized (this) {
				entry = prepared.get(attemptId);
			}
			if (entry == null) continue;
			sent += members(attemptId, entry.unit, entry.generations, chunk -> completedTick, entry.sent,
				"preparation");
			synchronized (this) {
				if (prepared.get(attemptId) != entry) continue;
				// A capture that refused is asked again at the next tail: the reason it refused is one that passes, and
				// the attempt's own offer timeout is what ends the wait. A complete unit leaves the queue and stays
				// held: a stop always follows a readiness, and the state at the stop tick still needs its generations.
				if (!entry.complete()) order.addLast(attemptId);
			}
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
	public int stopped(Map<Long, SubServerStops.Pending> frozen) {
		int sent = 0;
		for (var entry : frozen.entrySet()) {
			var pending = entry.getValue();
			TransferUnit unit = pending.unit();
			Prepared held;
			synchronized (this) {
				// The unit is still held after its preparation completed, which is the ordinary path: the stop only
				// comes after readiness. The stop ends the preparation, so nothing is prepared for it again.
				held = prepared.get(entry.getKey());
				order.remove(entry.getKey());
			}
			if (unit == null || held == null) continue;
			// The tick the stop named for the member itself, never the tail this runs at and never the boundary one
			// past it.
			var stoppedAt = pending.stoppedAt();
			sent += members(entry.getKey(), unit, held.generations,
				chunk -> stoppedAt.getOrDefault(chunk, -1L), null, "stop");
		}
		return sent;
	}

	/** Forget an attempt's generations, when it committed or aborted. */
	public synchronized void forget(long attemptId) {
		order.remove(attemptId);
		prepared.remove(attemptId);
	}

	/** Forget everything, when the child stops. */
	public synchronized void clear() {
		order.clear();
		prepared.clear();
	}

	/**
	 * Capture and send every member of one unit. The tick each member is captured at comes from the caller, because a
	 * unit's members can have stopped at different ticks. A member the caller already sent is skipped.
	 */
	private int members(long attemptId, TransferUnit unit, Map<ChunkPos, Long> gens,
			java.util.function.ToLongFunction<ChunkPos> tickOf, Set<ChunkPos> alreadySent, String kind) {
		int sent = 0;
		for (var chunk : unit.chunks()) {
			if (alreadySent != null && alreadySent.contains(chunk)) continue;
			long completedTick = tickOf.applyAsLong(chunk);
			if (completedTick < 0) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "the member reached no completed tick");
				continue;
			}
			// The offer's own contract makes the generations cover the unit; the guard is here because a stop names a
			// unit of its own and a member without a generation must not take the tail down.
			Long generation = gens.get(chunk);
			if (generation == null) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "no generation is held for the member");
				continue;
			}
			var state = capture.capture(unit.dimension(), chunk, completedTick);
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
			var snapshot = new SnapshotPackets.Snapshot(session, unit.dimension(), chunk.x(), chunk.z(),
				completedTick, state.version(), generation, state.canonical());
			if (frames(attemptId, unit, chunk, kind, completedTick, state, snapshot) < 1) continue;
			if (alreadySent != null) alreadySent.add(chunk);
			sent++;
		}
		return sent;
	}

	/**
	 * Send one member's state and report how many frames carried it, or zero when it did not reach the link.
	 *
	 * <p>A state that fits one link frame goes out whole. One that does not travels as the parts the real server's gate
	 * reassembles: the wire allows a state up to the snapshot bound, which is larger than a link frame, and parts are
	 * what makes the difference carryable instead of truncated. Each part names the same boundary, the same generation
	 * and the state's own id, so the receiving assembly refuses a repeat, a missing index and a total past its bound.
	 *
	 * <p>A part stream that fails halfway is not a member sent: the receiving side holds a half-assembled member until
	 * its own bound, so this reports zero rather than letting the member look complete.
	 */
	private int frames(long attemptId, TransferUnit unit, ChunkPos chunk, String kind, long completedTick, State state,
			SnapshotPackets.Snapshot snapshot) {
		byte[] whole;
		try {
			whole = SnapshotRelay.frame(snapshot);
		} catch (IllegalArgumentException tooLarge) {
			return parts(attemptId, unit, chunk, kind, completedTick, state, snapshot);
		}
		if (!send.frame(whole)) {
			CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
				unit.dimension(), chunk.x(), chunk.z(), "the frame did not reach the link");
			return 0;
		}
		sent(attemptId, unit, chunk, kind, completedTick, state, 1);
		return 1;
	}

	/** The same state as the parts the real server reassembles, or zero when one of them did not reach the link. */
	private int parts(long attemptId, TransferUnit unit, ChunkPos chunk, String kind, long completedTick, State state,
			SnapshotPackets.Snapshot snapshot) {
		var parts = SnapshotParts.split(snapshot, nextSnapshotId++, SnapshotPackets.MAX_PART_BYTES);
		for (var part : parts) {
			if (!send.frame(SnapshotRelay.statePartFrame(part))) {
				CoWorldLog.debug("[subserver] hand-back state not sent attempt={} chunk={},{},{} reason={}", attemptId,
					unit.dimension(), chunk.x(), chunk.z(), "a part did not reach the link");
				return 0;
			}
		}
		sent(attemptId, unit, chunk, kind, completedTick, state, parts.size());
		return parts.size();
	}

	/** One line per member that went out, naming how many frames carried it. */
	private static void sent(long attemptId, TransferUnit unit, ChunkPos chunk, String kind, long completedTick,
			State state, int frames) {
		CoWorldLog.debug("[subserver] hand-back state sent attempt={} chunk={},{},{} kind={} tick={} version={} parts={}",
			attemptId, unit.dimension(), chunk.x(), chunk.z(), kind, completedTick, state.version(), frames);
	}
}
