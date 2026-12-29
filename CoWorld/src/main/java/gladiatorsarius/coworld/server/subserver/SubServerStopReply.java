package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.protocol.HandoverPackets;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The final state a child reports when the real server stops a unit: the completed tick each member stopped at and
 * the frontier it stopped at, taken from the boundaries this child's installs anchored.
 *
 * <p>docs/delta-sync.md makes the child's own installed boundary the evidence of what it completed, and
 * docs/handover.md installs the final state from the state that was stopped. So a member this child never anchored is
 * refused rather than invented: a stop that named a tick nothing produced would hand the destination a baseline the
 * source never reached. The state id is fresh per stop and travels with the marker, so the state the destination
 * installs can be correlated with the exact marker it answers.
 *
 * <p>This builds the state only. It sends nothing; the caller owns the reply.
 */
public final class SubServerStopReply {
	private SubServerStopReply() {
	}

	/**
	 * The final state for one stopped unit, or empty when this child has not anchored a boundary for every member.
	 *
	 * @param versions the boundaries this child's installs anchored, which is its own completion evidence
	 * @param stateId the correlation id this stop's marker and its installed state share
	 */
	public static Optional<HandoverPackets.FinalState> stateFor(TransferUnit unit, SubServerChunkVersions versions,
			UUID stateId) {
		Objects.requireNonNull(unit, "unit");
		Objects.requireNonNull(versions, "versions");
		Objects.requireNonNull(stateId, "stateId");
		var ticks = new HashMap<ChunkPos, Long>();
		var boundary = new HashMap<ChunkPos, HandoverPackets.Frontier>();
		for (ChunkPos chunk : unit.chunks()) {
			var anchored = versions.boundary(chunk);
			if (anchored.isEmpty()) return Optional.empty();
			var member = anchored.get();
			ticks.put(chunk, member.completedTick());
			boundary.put(chunk, new HandoverPackets.Frontier(member.completedTick(), member.version()));
		}
		return Optional.of(new HandoverPackets.FinalState(ticks, new HandoverPackets.Boundary(boundary), stateId));
	}
}
