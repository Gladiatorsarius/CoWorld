package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The child's own ownership, answering for one chunk's input lane.
 *
 * <p>A lane exists only where this child holds a committed unit that contains the chunk, at the generation the
 * delivery names, under the session the real server accepted for this connection. Anything else gets no lane, so a
 * delivery cannot bring a chunk into existence, cannot arrive before a commit, and cannot be attributed to a session
 * this child does not have. A commit naming another session drops the unit, so the lane for that chunk stops being
 * offered at the same moment.
 *
 * <p>Server thread only, like the ownership it reads. The lane it builds writes through the caller's
 * {@link SubServerInputLane.WorldEdit}.
 */
public final class OwnedChunkLanes implements SubServerInputChannel.Lanes {
	private final SubServerOwnership ownership;
	private final SubServerInputLane.WorldEdit edit;

	public OwnedChunkLanes(SubServerOwnership ownership, SubServerInputLane.WorldEdit edit) {
		this.ownership = Objects.requireNonNull(ownership, "ownership");
		this.edit = Objects.requireNonNull(edit, "edit");
	}

	@Override
	public Optional<SubServerInputLane> laneFor(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
		return owns(chunk, ownerSession, generation)
			? Optional.of(new SubServerInputLane(chunk, ownerSession, generation, edit))
			: Optional.empty();
	}

	/**
	 * Whether this child holds the chunk at that session and generation. The same question {@link #laneFor} answers, for
	 * a caller that wants the answer without a lane - a hand-back asks it before rebuilding one.
	 */
	public boolean owns(ChunkHashComparer.ChunkKey chunk, UUID ownerSession, long generation) {
		Objects.requireNonNull(chunk, "chunk");
		Objects.requireNonNull(ownerSession, "ownerSession");
		Optional<UUID> session = ownership.session();
		if (session.isEmpty() || !session.get().equals(ownerSession)) return false;
		for (TransferUnit unit : ownership.units()) {
			if (!unit.dimension().equals(chunk.dimension()) || !unit.chunks().contains(chunk.position())) continue;
			var ownedGeneration = ownership.generation(unit);
			return ownedGeneration.isPresent() && ownedGeneration.getAsLong() == generation;
		}
		return false;
	}
}
