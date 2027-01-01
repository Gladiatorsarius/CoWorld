package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.protocol.SubServerLink;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The final state a child reports when the real server stops a unit: the tick each member had completed when the stop
 * arrived, the frontier it stopped at, and the outside-input bookkeeping its lane holds for that member.
 *
 * <p>docs/handover.md makes the reported tick the completed tick at the stop and the frontier the next completed tick
 * after it, and OwnershipLedger refuses a state whose frontier is not exactly one past the stop tick. So the caller
 * captures the stop boundary when the stop arrives and builds the state at the tail that completes the next tick; this
 * class never invents either number, and a member without a captured boundary or a frontier one tick on is refused.
 *
 * <p>A member this child never anchored is refused rather than given a tick nothing produced, and bookkeeping that
 * does not fit the frame refuses the whole reply rather than being cut down: a destination restoring a history with
 * actions missing is worse than no reply.
 *
 * <p>This builds the state only. It sends nothing; the caller owns the reply.
 */
public final class SubServerStopReply {
	/**
	 * The most a reply may encode, which is the link's frame bound. What the rest of the state needs is taken off it
	 * per member rather than as a flat slack: a unit of thirty members costs a thousand bytes before any bookkeeping,
	 * so a fixed reserve would let a reply pass here and be refused by the link.
	 */
	public static final int MAX_ENCODED_BYTES = SubServerLink.MAX_FRAME_BYTES;

	/** What the rest of a stop state costs per member: its stop tick, its frontier and their length prefixes. */
	public static final int PER_MEMBER_BYTES = 35;

	/** What the rest of a stop state costs once, whatever the member count: the state id, the counts and the tags. */
	public static final int STATE_OVERHEAD_BYTES = 32;

	/**
	 * How many bytes of bookkeeping a reply of this many members may carry, which is the frame bound less what the rest
	 * of the state costs. One owner for that arithmetic: the capture spends it while encoding and this class enforces
	 * it when the state is built, and the two must be the same number or a reply passes one check and fails the other.
	 */
	public static long room(int members) {
		return (long) MAX_ENCODED_BYTES - ((long) PER_MEMBER_BYTES * members + STATE_OVERHEAD_BYTES);
	}

	/**
	 * Whether a unit of this many members leaves no room for bookkeeping at all. The comparison is equivalent under
	 * mutation - room() steps by {@link #PER_MEMBER_BYTES}, which does not divide the room a zero-member unit has, so
	 * it never lands on zero and both arms refuse the same member counts - and the gate excludes this helper alone.
	 */
	private static boolean leavesNoRoom(int members) {
		return room(members) <= 0;
	}

	private SubServerStopReply() {
	}

	/** Either the state to send or the reason this child cannot send one. */
	public sealed interface Reply {
		/** The state to send. */
		record Sent(HandoverPackets.FinalState state) implements Reply {
			public Sent {
				Objects.requireNonNull(state, "state");
			}
		}

		/** No state to send, and why. A reply nothing retries has to say what went wrong, not stay silent. */
		record Refused(String reason) implements Reply {
			public Refused {
				Objects.requireNonNull(reason, "reason");
			}
		}
	}

	/**
	 * The final state for one stopped unit.
	 *
	 * @param stoppedAt the completed tick each member had when the stop arrived, captured at that tail
	 * @param stoppedFrontier the frontier each member stopped at, which has to be exactly one tick past {@code stoppedAt}
	 * @param windows the bookkeeping each member's lane held when it was frozen at the stop, already encoded
	 * @param stateId the correlation id this stop's marker and its installed state share
	 */
	public static Reply stateFor(TransferUnit unit, Map<ChunkPos, Long> stoppedAt,
			Map<ChunkPos, SubServerChunkVersions.Boundary> stoppedFrontier, Map<ChunkPos, byte[]> windows,
			UUID stateId) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(stoppedAt, "stoppedAt");
		Objects.requireNonNull(stoppedFrontier, "stoppedFrontier");
		Objects.requireNonNull(windows, "windows");
		Objects.requireNonNull(stateId, "stateId");
		var ticks = new HashMap<ChunkPos, Long>();
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		var carried = new HashMap<ChunkPos, HandoverPackets.InputBookkeeping>();
		long room = room(unit.chunks().size());
		if (leavesNoRoom(unit.chunks().size())) {
			return new Reply.Refused("a unit of " + unit.chunks().size() + " members leaves no room for bookkeeping");
		}
		long encoded = 0L;
		for (ChunkPos chunk : unit.chunks()) {
			var atStop = stoppedAt.get(chunk);
			var frontier = stoppedFrontier.get(chunk);
			if (atStop == null || frontier == null || frontier.completedTick() != atStop + 1) {
				// A frontier that is not the tick after the stop is a state the ledger refuses, so it is refused here
				// rather than sent to be refused there.
				return new Reply.Refused("member " + chunk + " has no frontier one tick past its stop");
			}
			ticks.put(chunk, atStop);
			boundary.put(chunk, new HandoverPackets.Frontier(frontier.completedTick(), frontier.version()));
			byte[] bytes = windows.get(chunk);
			if (bytes == null) continue;
			// The loop returns as soon as encoded passes room, and room never exceeds the frame bound, so this sum stays
			// far inside a long and cannot overflow.
			encoded += bytes.length;
			if (encoded > room) {
				return new Reply.Refused("bookkeeping does not fit the frame: " + encoded + " bytes");
			}
			carried.put(chunk, new HandoverPackets.InputBookkeeping(bytes));
		}
		return new Reply.Sent(new HandoverPackets.FinalState(ticks, new HandoverPackets.Boundary(boundary), stateId,
			carried));
	}
}
