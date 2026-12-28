package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The random partitions this child owns, one per chunk it installed a baseline for.
 *
 * <p>A chunk's random streams are not fields a live chunk exposes: a simulator owns them, installs them from the
 * snapshot it accepted, and reads them back when it captures. Without a retained holder the child installed a
 * partition, used it to verify the install and let it go, so nothing could capture that chunk afterwards and the
 * producer lane had no entry point at all.
 *
 * <p>This is that entry point. `adopt` takes the partition the installed snapshot carries for one chunk - the same
 * `random` root the install itself reads - and keeps it. Capturing afterwards reads the owned streams, and releasing a
 * chunk hands the partition back so a later baseline can install a fresh one rather than reviving a stale stream.
 *
 * <p>Fail closed: adopting a chunk twice is refused rather than replacing a stream that is still in use, capturing or
 * releasing a chunk that was never adopted is refused rather than inventing one, and a snapshot with no random root is
 * refused. Server thread only, like the ownership that decides which chunks exist here. No production caller
 * constructs one yet.
 */
public final class SubServerChunkRandoms {
	private final RngCapture.Partitions partitions = new RngCapture.Partitions();

	/** The partition one installed snapshot carries for this chunk, without keeping it. */
	public static RngCapture.PartitionState partitionOf(byte[] canonical, CanonicalReader.Limits limits,
			Identifier dimension, ChunkPos position) {
		Objects.requireNonNull(canonical, "canonical");
		Objects.requireNonNull(limits, "limits");
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		var root = SnapshotAdapter.decodeRoot(canonical, limits, dimension, position);
		return RngCapture.PartitionState.read(root.getCompound("random")
			.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no random root")));
	}

	/** Take ownership of the partition this chunk's installed baseline carries. */
	public void adopt(Identifier dimension, ChunkPos position, byte[] canonical, CanonicalReader.Limits limits) {
		adopt(position, partitionOf(canonical, limits, dimension, position));
	}

	/** Take ownership of one chunk's partition. A chunk that already has one is refused. */
	public void adopt(ChunkPos position, RngCapture.PartitionState state) {
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(state, "state");
		partitions.install(position, state);
	}

	/** The streams this child owns, for a capture that needs to read them. */
	public RngCapture.Partitions partitions() {
		return partitions;
	}

	/** Capture the owned partitions, for verification or handover, while the child still owns them. */
	public Map<ChunkPos, RngCapture.PartitionState> capture(List<ChunkPos> chunks) {
		return partitions.captureAll(Objects.requireNonNull(chunks, "chunks"));
	}

	/** Hand one chunk's partition back, so a later baseline installs a fresh stream. */
	public RngCapture.PartitionState release(ChunkPos chunk) {
		return partitions.release(Objects.requireNonNull(chunk, "chunk"));
	}
}
