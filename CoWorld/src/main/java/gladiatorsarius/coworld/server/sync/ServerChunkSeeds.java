package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.util.RandomSource;

/**
 * The server-provided seed for a chunk's random partition.
 *
 * <p>adapter.md says a partition is created once from server-provided seed and position state. The seed comes from a
 * random source this class owns, deliberately separate from the level's own: drawing from `Level.random` would shift
 * vanilla's sequence for every other consumer of it, and deriving the seed from the world seed would hand a client a
 * value that says something about the world it must not learn. A fresh draw per adopted chunk keeps both properties.
 *
 * <p>Server thread only.
 */
public final class ServerChunkSeeds implements ServerChunkRandoms.Seeds {
	private final RandomSource source;

	public ServerChunkSeeds(RandomSource source) {
		this.source = java.util.Objects.requireNonNull(source, "source");
	}

	@Override
	public RngCapture.PartitionState seedFor(ChunkHashComparer.ChunkKey chunk) {
		java.util.Objects.requireNonNull(chunk, "chunk");
		return new RngCapture.PartitionState(
			new RngCapture.State(RngCapture.State.LEGACY, source.nextLong(), false, 0.0), source.nextInt());
	}
}
