package gladiatorsarius.coworld.common.hash;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Assembles one format-1 chunk root; {@link NativeTailCapture} supplies the opt-in native tail entry point. */
public final class ChunkSnapshotCapture {
	private ChunkSnapshotCapture() {
	}

	/**
	 * Call on the server thread at the actual tail of {@code ServerLevel.tick} for this level. The
	 * thread, handling flag, level time and loaded chunk checks are guards, not proof of that call site.
	 * The caller first establishes eligibility: the exact entity set assigned to this chunk (including
	 * cross-chunk groups and separate player authority), no unsupported mod attachments, empty neighbor
	 * updates, and the other supported simulation boundaries. Capture cross-checks both registered native
	 * scheduled-tick containers and their due indexes before writing. The caller supplies the authoritative partition
	 * store for this same dimension and boundary, and excludes overlapping reconciliation of the shared light storage
	 * queues for every column, not only lighting for this one. Reconciliation removes queued entries without holding
	 * the storage monitor, so a still-queued target row can be missed while another column is being reconciled. The
	 * native light check refuses queued target rows and a changed publication, but it is a point-in-time guard, not
	 * proof the queues are quiescent; queued rows nothing is reconciling are supported. Keep those inputs stable
	 * through capture. No missing
	 * partition is seeded or replaced by the level-global random stream.
	 *
	 * <p>Returns detached canonical bytes only after every section has been written. The completed level
	 * tick belongs to the external boundary metadata, not the format-1 root. This does not select eligible
	 * chunks, prove input completeness or authority, start delta tracking, decode, or restore anything.
	 */
	public static byte[] captureAtTickTail(ServerLevel level, LevelChunk chunk, long completedTick,
			List<? extends Entity> entities, RngCapture.Partitions partitions) {
		if (!level.getServer().isSameThread() || level.isHandlingTick()
			|| completedTick < 0 || level.getGameTime() != completedTick) {
			throw new IllegalStateException("not the supplied completed level tick");
		}
		ChunkPos position = chunk.getPos();
		if (chunk.getLevel() != level || level.getChunkSource().getChunkNow(position.x(), position.z()) != chunk) {
			throw new IllegalStateException("not the loaded chunk for the capture level");
		}
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		NativeScheduledTickBoundary.requireScheduledTickBoundary(level, chunk);
		var partition = partitions.require(position).capture();
		for (Entity entity : entities) {
			if (entity.level() != level) throw new IllegalStateException("entity from another level");
		}
		return encodeRoot(level.dimension().identifier(), position, partition, writer -> {
			BlockCapture.capture(chunk, writer);
			BlockEntityCapture.capture(chunk, writer);
			EntityCapture.capture(entities, writer);
			ScheduledTickCapture.captureBlockTicks(chunk, completedTick, writer);
			ScheduledTickCapture.captureFluidTicks(chunk, completedTick, writer);
			ExtraCapture.capture(chunk, writer);
		});
	}

	// The native section writers remain the only production source of these six sections.
	static byte[] encodeRoot(Identifier dimension, ChunkPos position, RngCapture.PartitionState partition,
			Consumer<CanonicalWriter> nativeSections) {
		Objects.requireNonNull(partition, "partition");
		var writer = new CanonicalWriter().rootCompound()
			.putInt("hash_format", 1).putString("dimension", dimension.toString())
			.putInt("chunk_x", position.x()).putInt("chunk_z", position.z());
		writer.beginCompound("redstone").end();
		writer.beginCompound("random");
		partition.writeTo(writer);
		writer.end();
		writer.beginCompound("mod_data").end();
		nativeSections.accept(writer);
		return writer.end().toByteArray();
	}
}
