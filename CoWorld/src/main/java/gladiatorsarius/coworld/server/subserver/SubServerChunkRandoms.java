package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The random partitions this child owns, one per chunk it installed a baseline for, keyed by dimension and position.
 *
 * <p>A chunk's random streams are not fields a live chunk exposes: a simulator owns them, installs them from the
 * snapshot it accepted, and reads them back when it captures. Without a retained holder the child installed a
 * partition, used it to verify the install and let it go, so nothing could capture that chunk afterwards and the
 * producer lane had no entry point at all.
 *
 * <p>This is that entry point. {@code adopt} takes the partition the installed snapshot carries for one chunk - the same
 * {@code random} root the install itself reads - and keeps it. Capturing afterwards reads the owned streams, and
 * releasing a chunk hands the partition back so a later baseline installs a fresh one rather than reviving a stale one.
 *
 * <p>Keyed by dimension as well as position, like the ownership and the boundaries beside it: a child holds the same
 * position in several dimensions at once, and one dimension's streams are not the other's. Keyed by position alone, an
 * install into the nether released the overworld chunk's partition and adopted the nether's over it, and handing the
 * nether chunk back destroyed the overworld chunk's streams, whose next capture then had none.
 *
 * <p>Fail closed: adopting a chunk twice is refused rather than replacing a stream that is still in use, capturing or
 * releasing a chunk that was never adopted is refused rather than inventing one, and a snapshot with no random root is
 * refused. Server thread only, like the ownership that decides which chunks exist here.
 */
public final class SubServerChunkRandoms {
	private final Map<String, RngCapture.Partitions> byDimension = new HashMap<>();
	private final Set<Chunk> held = new HashSet<>();

	/** The identity the ownership and the boundaries beside it use: the same position in two dimensions is two chunks. */
	private static Chunk chunk(String dimension, ChunkPos position) {
		return new Chunk(dimension, position.x(), position.z());
	}

	/** Take ownership of one chunk's partition. A chunk that already has one is refused. */
	public void adopt(String dimension, ChunkPos position, RngCapture.PartitionState state) {
		Objects.requireNonNull(state, "state");
		var key = chunk(dimension, position);
		partitions(dimension).install(position, state);
		held.add(key);
	}

	/**
	 * The streams this child owns in one dimension, for a capture that needs to read them.
	 *
	 * <p>This is the read the production path uses: {@code SubServerCycleDriver.forLevel} hands it to the staging that
	 * captures a produced chunk, so a produced capture reads the streams the install adopted rather than a simulator
	 * state that may have moved on. {@code RngCapture.Partitions.captureAll} is the per-chunk form of the same read,
	 * for a caller that has a list of positions rather than the whole dimension.
	 */
	public RngCapture.Partitions partitions(String dimension) {
		Objects.requireNonNull(dimension, "dimension");
		return byDimension.computeIfAbsent(dimension, key -> new RngCapture.Partitions());
	}

	/** Whether this child holds a partition for this chunk, which a baseline replaces rather than refuses. */
	public boolean holds(String dimension, ChunkPos position) {
		return dimension != null && position != null && held.contains(chunk(dimension, position));
	}

	/** Hand one chunk's partition back, so a later baseline installs a fresh stream. */
	public RngCapture.PartitionState release(String dimension, ChunkPos position) {
		Objects.requireNonNull(position, "chunk");
		held.remove(chunk(dimension, position));
		return partitions(dimension).release(position);
	}
}
