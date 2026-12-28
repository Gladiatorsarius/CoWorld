package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;

import java.util.Objects;
import java.util.Optional;

/**
 * The boundary a snapshot names for one chunk, read from the bookkeeping that already tracks it.
 *
 * <p>Three facts, three owners: the completed tick comes from the server's own tick counter, the version from
 * {@link ServerChunkVersions}, and the owner generation from the ownership record. This class only joins them, so a
 * snapshot can never name a tick, version or generation that nothing else agrees with.
 *
 * <p>A chunk nothing has anchored has no boundary, and that is empty rather than a guess: the sender then sends no
 * snapshot for it. It reads only; advancing a version is {@link ServerChunkTracking}'s job, and claiming ownership is
 * the ledger's.
 */
public final class ServerChunkBoundaries implements ChunkSnapshotSender.Boundaries {
	/** The server's completed tick, which is the tick a snapshot may name. */
	public interface Ticks {
		long completedTick();
	}

	/** The generation a chunk's owner holds it at. */
	public interface Generations {
		long generationOf(ChunkHashComparer.ChunkKey chunk);
	}

	private final Ticks ticks;
	private final ServerChunkVersions versions;
	private final Generations generations;

	public ServerChunkBoundaries(Ticks ticks, ServerChunkVersions versions, Generations generations) {
		this.ticks = Objects.requireNonNull(ticks, "ticks");
		this.versions = Objects.requireNonNull(versions, "versions");
		this.generations = Objects.requireNonNull(generations, "generations");
	}

	@Override
	public Optional<ChunkSnapshotSender.Boundary> boundaryOf(ChunkHashComparer.ChunkKey chunk) {
		Objects.requireNonNull(chunk, "chunk");
		Optional<ServerChunkVersions.Boundary> boundary = versions.boundary(chunk);
		if (boundary.isEmpty()) return Optional.empty();
		long generation = generations.generationOf(chunk);
		if (generation < 0) return Optional.empty();
		return Optional.of(new ChunkSnapshotSender.Boundary(boundary.get().completedTick(),
			boundary.get().version(), generation));
	}
}
