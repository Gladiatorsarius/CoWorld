package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
 * refused. Server thread only, like the ownership that decides which chunks exist here.
 *
 * <p>Keyed by dimension as well as position, like the ownership and the boundaries beside it: a child holds the same
 * position in several dimensions at once, and one dimension's streams are not the other's. Keyed by position alone, an
 * install into the nether released the overworld chunk's partition and adopted the nether's over it, and handing the
 * nether chunk back destroyed the overworld chunk's streams, whose next capture then had none.
 */
public final class SubServerChunkRandoms {
	private final Map<String, RngCapture.Partitions> byDimension = new HashMap<>();
	private final Set<ChunkHashComparer.ChunkKey> held = new HashSet<>();

	/** Take ownership of one chunk's partition. A chunk that already has one is refused. */
	public void adopt(Identifier dimension, ChunkPos position, RngCapture.PartitionState state) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(position, "position");
		Objects.requireNonNull(state, "state");
		partitions(dimension).install(position, state);
		held.add(new ChunkHashComparer.ChunkKey(dimension, position));
	}

	/** The streams this child owns in one dimension, for a capture that needs to read them. */
	public RngCapture.Partitions partitions(Identifier dimension) {
		Objects.requireNonNull(dimension, "dimension");
		return byDimension.computeIfAbsent(dimension.toString(), key -> new RngCapture.Partitions());
	}

	/** Capture the owned partitions, for verification or handover, while the child still owns them. */
	public Map<ChunkPos, RngCapture.PartitionState> capture(Identifier dimension, List<ChunkPos> chunks) {
		return partitions(dimension).captureAll(Objects.requireNonNull(chunks, "chunks"));
	}

	/** Whether this child holds a partition for this chunk, which a baseline replaces rather than refuses. */
	public boolean holds(Identifier dimension, ChunkPos position) {
		return dimension != null && position != null && held.contains(new ChunkHashComparer.ChunkKey(dimension, position));
	}

	/**
	 * The chunks this child holds a partition for, by dimension: what a store beside the world has to keep so a later
	 * session can reproduce the digests the client cached.
	 */
	public Map<Identifier, List<ChunkPos>> heldChunks() {
		Map<Identifier, List<ChunkPos>> byDimension = new java.util.LinkedHashMap<>();
		for (ChunkHashComparer.ChunkKey key : held) {
			byDimension.computeIfAbsent(key.dimension(), dimension -> new java.util.ArrayList<>()).add(key.position());
		}
		return byDimension;
	}

	/** Hand one chunk's partition back, so a later baseline installs a fresh stream. */
	public RngCapture.PartitionState release(Identifier dimension, ChunkPos chunk) {
		Objects.requireNonNull(dimension, "dimension");
		Objects.requireNonNull(chunk, "chunk");
		RngCapture.PartitionState state = partitions(dimension).release(chunk);
		held.remove(new ChunkHashComparer.ChunkKey(dimension, chunk));
		return state;
	}
}
