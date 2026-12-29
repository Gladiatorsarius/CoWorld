package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.world.level.ChunkPos;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
	 * The most bookkeeping one reply may carry, which is the link's frame bound less the room the rest of the state
	 * needs. A state that does not fit refuses the whole reply rather than being cut down.
	 */
	public static final int MAX_ENCODED_BYTES = gladiatorsarius.coworld.common.protocol.SubServerLink.MAX_FRAME_BYTES
		- 1024;

	private SubServerStopReply() {
	}

	/**
	 * The final state for one stopped unit.
	 *
	 * @param stoppedAt the completed tick each member had when the stop arrived, captured at that tail
	 * @param stoppedFrontier the frontier each member stopped at, which has to be exactly one tick past {@code stoppedAt}
	 * @param inputs the lanes this child holds, which is where the unapplied actions are
	 * @param stateId the correlation id this stop's marker and its installed state share
	 */
	public static Optional<HandoverPackets.FinalState> stateFor(TransferUnit unit, Map<ChunkPos, Long> stoppedAt,
			Map<ChunkPos, SubServerChunkVersions.Boundary> stoppedFrontier, SubServerInputChannel inputs, UUID stateId) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(stoppedAt, "stoppedAt");
		Objects.requireNonNull(stoppedFrontier, "stoppedFrontier");
		Objects.requireNonNull(inputs, "inputs");
		Objects.requireNonNull(stateId, "stateId");
		var ticks = new HashMap<ChunkPos, Long>();
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		var carried = new HashMap<ChunkPos, HandoverPackets.InputBookkeeping>();
		long encoded = 0L;
		for (ChunkPos chunk : unit.chunks()) {
			var atStop = stoppedAt.get(chunk);
			var frontier = stoppedFrontier.get(chunk);
			if (atStop == null || frontier == null || frontier.completedTick() != atStop + 1) {
				// A frontier that is not the tick after the stop is a state the ledger refuses, so it is refused here
				// rather than sent to be refused there.
				return Optional.empty();
			}
			ticks.put(chunk, atStop);
			boundary.put(chunk, new HandoverPackets.Frontier(frontier.completedTick(), frontier.version()));
			var window = inputs.snapshot(new ChunkHashComparer.ChunkKey(unit.dimension(), chunk));
			if (window.isEmpty()) continue;
			try {
				byte[] bytes = InputSnapshotCodecs.BLOCK_UPDATES.encode(window.get());
				encoded = Math.addExact(encoded, bytes.length);
				if (encoded > MAX_ENCODED_BYTES) return Optional.empty();
				carried.put(chunk, new HandoverPackets.InputBookkeeping(bytes));
			} catch (IOException | ArithmeticException tooLarge) {
				return Optional.empty();
			}
		}
		return Optional.of(new HandoverPackets.FinalState(ticks, new HandoverPackets.Boundary(boundary), stateId,
			carried));
	}
}
