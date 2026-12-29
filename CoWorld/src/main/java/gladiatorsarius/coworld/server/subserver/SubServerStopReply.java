package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.deltasync.InputSnapshotCodecs;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.world.level.ChunkPos;

import java.io.IOException;
import java.util.HashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The final state a child reports when the real server stops a unit: the completed tick each member stopped at, the
 * frontier it stopped at, and the outside-input bookkeeping its lane holds for that member.
 *
 * <p>docs/delta-sync.md makes the child's own installed boundary the evidence of what it completed, and the input lane
 * the only place that knows which actions it has not applied yet. So a member this child never anchored is refused
 * rather than invented, and a member whose window does not fit the bound is refused too rather than truncated: the
 * destination would otherwise restore a history with actions missing. A member with no lane carries none, which is a
 * real answer - nothing was ever sequenced for it.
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
	 * The final state for one stopped unit, or empty when this child has not anchored a boundary for every member or a
	 * member's bookkeeping does not fit the bound.
	 *
	 * @param versions the boundaries this child's installs anchored, which is its own completion evidence
	 * @param inputs the lanes this child holds, which is where the unapplied actions are
	 * @param stateId the correlation id this stop's marker and its installed state share
	 */
	public static Optional<HandoverPackets.FinalState> stateFor(TransferUnit unit, SubServerChunkVersions versions,
			SubServerInputChannel inputs, UUID stateId) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(versions, "versions");
		Objects.requireNonNull(inputs, "inputs");
		Objects.requireNonNull(stateId, "stateId");
		var ticks = new HashMap<ChunkPos, Long>();
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		var carried = new HashMap<ChunkPos, byte[]>();
		long encoded = 0L;
		for (ChunkPos chunk : unit.chunks()) {
			var anchored = versions.boundary(chunk);
			if (anchored.isEmpty()) return Optional.empty();
			var member = anchored.get();
			ticks.put(chunk, member.completedTick());
			boundary.put(chunk, new HandoverPackets.Frontier(member.completedTick(), member.version()));
			var window = inputs.snapshot(new ChunkHashComparer.ChunkKey(unit.dimension(), chunk));
			if (window.isEmpty()) continue;
			try {
				byte[] bytes = InputSnapshotCodecs.BLOCK_UPDATES.encode(window.get());
				encoded = Math.addExact(encoded, bytes.length);
				if (encoded > MAX_ENCODED_BYTES) {
					// The frame carries the whole state, so the per-member bound is not the only one that matters: a
					// state that cannot travel is refused rather than truncated.
					return Optional.empty();
				}
				carried.put(chunk, bytes);
			} catch (IOException | ArithmeticException tooLarge) {
				// The destination would restore a history with actions missing, which is worse than no reply.
				return Optional.empty();
			}
		}
		return Optional.of(new HandoverPackets.FinalState(ticks, new HandoverPackets.Boundary(boundary), stateId,
			carried));
	}
}
