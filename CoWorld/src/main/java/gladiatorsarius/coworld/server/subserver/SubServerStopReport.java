package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.handover.HandoverRelay;
import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Objects;
import java.util.UUID;

/**
 * One answer to one frozen stop: build the final state, send the marker, and say what happened.
 *
 * <p>It lives here rather than inside the agent because it is the half of the stop path with the rules in it - a reply
 * is recorded as sent only when the marker reached the link, every other way out puts the lanes back, and a sent marker
 * changes nothing else. A rule that only the agent's own tail could reach was a rule nothing could test: a forget put
 * back here after the marker would silently strand the chunk, and no unit test would notice.
 *
 * <p>Server thread only. The boundaries it reads are the driver's own, which only a tail may ask.
 */
public final class SubServerStopReport {
	/** One frame to the real server, answering whether it reached the link. */
	public interface Send {
		boolean frame(byte[] frame);
	}

	private final SubServerStops stops;
	private final SubServerStops.Boundaries completed;
	private final SubServerInputChannel inputs;
	private final SubServerInputChannel.Lanes lanes;
	private final SubServerInputLane.WorldEdit worldEdit;
	private final Send send;

	public SubServerStopReport(SubServerStops stops, SubServerStops.Boundaries completed, SubServerInputChannel inputs,
			SubServerInputChannel.Lanes lanes, SubServerInputLane.WorldEdit worldEdit, Send send) {
		this.stops = Objects.requireNonNull(stops, "stops");
		this.completed = Objects.requireNonNull(completed, "completed");
		this.inputs = Objects.requireNonNull(inputs, "inputs");
		this.lanes = Objects.requireNonNull(lanes, "lanes");
		this.worldEdit = Objects.requireNonNull(worldEdit, "worldEdit");
		this.send = Objects.requireNonNull(send, "send");
	}

	/**
	 * Builds and sends the reply for one frozen unit, or says loudly why this child cannot.
	 *
	 * <p>Every way out that is not a sent marker puts the lanes back, because the unit is still this child's: a refusal,
	 * a member whose boundary is missing, and a reply that cannot be built are the same answer here. The book is marked
	 * reported only after the marker actually reached the link, since a reply recorded as sent that never left is a
	 * stop this child will never answer again. A marker that did go out changes nothing else: the freeze stays until
	 * the attempt commits or is aborted.
	 *
	 * @return true when the reply went out, false when it was refused and the unit stayed this child's
	 */
	public boolean answer(long attemptId, SubServerStops.Pending pending) {
		Objects.requireNonNull(pending, "pending");
		if (pending.refusal() != null) {
			refuse(attemptId, pending, pending.refusal());
			return false;
		}
		try {
			var frontier = new HashMap<ChunkPos, SubServerChunkVersions.Boundary>();
			// Read once: the book hands out copies, so asking it inside the loop would copy the members for every member.
			var stoppedAt = pending.stoppedAt();
			for (var chunk : pending.unit().chunks()) {
				var atStop = stoppedAt.get(chunk);
				if (atStop == null) continue;
				// The tick this tail completed for the member, with the version that tick produced. There is no
				// substitute for it: a version the child did not produce would claim a tick nothing reported, and the
				// ledger would accept it only because it takes anything at or after the ready boundary.
				var reached = completed.completed(pending.unit().dimension(), chunk)
					.filter(member -> member.completedTick() == atStop + 1);
				if (reached.isEmpty()) {
					refuse(attemptId, pending, "no completed tick after the stop for " + chunk);
					return false;
				}
				frontier.put(chunk, new SubServerChunkVersions.Boundary(atStop + 1, reached.get().version()));
			}
			var stateId = UUID.randomUUID();
			var reply = SubServerStopReply.stateFor(pending.unit(), stoppedAt, frontier, pending.windows(), stateId);
			switch (reply) {
				case SubServerStopReply.Reply.Sent sent -> {
					if (!send.frame(HandoverRelay.frame(new HandoverPackets.FinalMarker(attemptId, sent.state())))) {
						// The book must not record a reply the link never carried: the attempt would never be answered
						// again, and the lanes would stay frozen behind a state nothing received.
						refuse(attemptId, pending, "the reply could not be written to the link");
						return false;
					}
					stops.reported(attemptId, stateId);
					CoWorldLog.debug("[subserver] stop reported attempt={} unit={}", attemptId, pending.unit());
					return true;
				}
				case SubServerStopReply.Reply.Refused refused -> {
					refuse(attemptId, pending, refused.reason());
					return false;
				}
			}
		} catch (RuntimeException refused) {
			// A reply that cannot be built or framed is a refusal, never a reason to stop reading the link.
			refuse(attemptId, pending, refused.getMessage());
			return false;
		}
	}

	/** Refuses one reply: the unit stays this child's, so every lane the freeze took goes back before this returns. */
	private void refuse(long attemptId, SubServerStops.Pending pending, String reason) {
		CoWorldLog.warn("[subserver] stop reply refused attempt={} unit={} reason={}", attemptId, pending.unit(),
			reason);
		restore(pending);
	}

	/**
	 * Puts a frozen unit's lanes back, so a unit that stays this child's - an aborted attempt, or a reply this child
	 * could not send - goes on applying its outside inputs from where it was rather than starting again at zero.
	 *
	 * @return how many lanes came back
	 */
	public int restore(SubServerStops.Pending pending) {
		Objects.requireNonNull(pending, "pending");
		int restored = 0;
		for (var entry : pending.frozen().entrySet()) {
			var frozen = entry.getValue();
			var key = new ChunkHashComparer.ChunkKey(pending.unit().dimension(), entry.getKey());
			// The ownership check comes first: a commit that moved the unit away in the meantime means this child must
			// not resume applying its inputs.
			if (!lanes.owns(key, frozen.ownerSession(), frozen.generation())) continue;
			var lane = SubServerInputLane.restore(key, frozen.ownerSession(), frozen.generation(), worldEdit,
				frozen.window());
			if (inputs.restore(key, lane)) restored++;
		}
		if (restored == 0) {
			CoWorldLog.debug("[subserver] stop lanes restored unit={} members=0", pending.unit());
		} else {
			CoWorldLog.info("[subserver] stop lanes restored unit={} members={}", pending.unit(), restored);
		}
		return restored;
	}

}
