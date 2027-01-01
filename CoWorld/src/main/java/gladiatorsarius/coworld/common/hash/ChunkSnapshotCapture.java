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
	/**
	 * The canonical-bytes version this build writes and reads. It moves when the bytes or their interpretation change:
	 * 3 carries one palette-encoded row per non-air section instead of one row per block, and 4 carries a living
	 * entity's attribute map as its type's full set instead of the instances the entity had materialized.
	 */
	public static final int HASH_FORMAT = 4;

	private ChunkSnapshotCapture() {
	}

	/**
	 * Call on the server thread at the actual tail of {@code ServerLevel.tick} for this level. The
	 * thread, handling flag, level time and loaded chunk checks are guards, not proof of that call site.
	 * The caller first establishes eligibility: the exact entity set assigned to this chunk (including
	 * cross-chunk groups and separate player authority), no unsupported mod attachments, and the other
	 * supported simulation boundaries. Capture itself cross-checks both registered native scheduled-tick
	 * containers and their due indexes, and declines when the neighbor-update queue is not empty at this
	 * boundary, before writing anything. The caller supplies the authoritative partition
	 * store for this same dimension and boundary and excludes relevant target dispatcher and border work. The light
	 * read declines if native reconciliation/publication is in progress for any column; it does not drain the
	 * dispatcher or prove relevant work cannot arrive. Queued rows for other columns are allowed when the read can
	 * take the gate. Keep the caller-owned inputs stable through capture. No missing partition is seeded or replaced
	 * by the level-global random stream.
	 *
	 * <p>Returns detached canonical bytes only after every section has been written. The completed level
	 * tick belongs to the external boundary metadata, not the format-1 root. This does not select eligible
	 * chunks, prove input completeness or authority, start delta tracking, decode, or restore anything.
	 */
	public static byte[] captureAtTickTail(ServerLevel level, LevelChunk chunk, long completedTick,
			List<? extends Entity> entities, RngCapture.Partitions partitions) {
		return captureAtTickTail(level, chunk, completedTick, entities, partitions, true);
	}

	/**
	 * The same capture without the published light section, for a caller that compares everything but the light. The
	 * light read is the one part of a capture that can meet the engine's publication gate, so a caller that does not
	 * need it cannot be refused by a section the engine has queued but not published.
	 *
	 * <p>These bytes are not a snapshot: they carry no light rows, so they cannot be installed as one. They are
	 * compared with other light-less captures - the produce tail compares consecutive ticks of them - or against a
	 * snapshot by a caller that leaves the light out on both sides for the same reason. The delta replay hashes one for
	 * the change's complete-result digest, and the substitution that digest proves is light-neutral.
	 */
	public static byte[] captureAtTickTailWithoutPublishedLight(ServerLevel level, LevelChunk chunk,
			long completedTick, List<? extends Entity> entities, RngCapture.Partitions partitions) {
		return captureAtTickTail(level, chunk, completedTick, entities, partitions, false);
	}

	private static byte[] captureAtTickTail(ServerLevel level, LevelChunk chunk, long completedTick,
			List<? extends Entity> entities, RngCapture.Partitions partitions, boolean publishedLight) {
		boolean serverThread = level.getServer().isSameThread();
		boolean handlingTick = level.isHandlingTick();
		long levelTick = level.getGameTime();
		if (!serverThread || handlingTick || completedTick < 0 || levelTick != completedTick) {
			// Name every input the refusal rests on: a caller that is refused here has to be able to see which of the
			// four it broke, and the two tick numbers are the pair that differs most often.
			throw new IllegalStateException("not the supplied completed level tick: completed=" + completedTick
				+ " level=" + levelTick + " serverThread=" + serverThread + " handlingTick=" + handlingTick);
		}
		ChunkPos position = chunk.getPos();
		if (chunk.getLevel() != level || level.getChunkSource().getChunkNow(position.x(), position.z()) != chunk) {
			throw new IllegalStateException("not the loaded chunk for the capture level");
		}
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		NativeScheduledTickBoundary.requireScheduledTickBoundary(level, chunk);
		NeighborUpdateBoundary.requireEmpty(level);
		var partition = partitions.require(position).capture();
		for (Entity entity : entities) {
			if (entity.level() != level) throw new IllegalStateException("entity from another level");
		}
		Identifier dimension = level.dimension().identifier();
		long started = System.nanoTime();
		AdapterLog.logCaptureStart(dimension, completedTick);
		// The five counts are what each section wrote, in the order adapter.md's capture-end line names them.
		int[] written = new int[5];
		byte[] root = encodeRoot(dimension, position, partition, writer -> {
			written[0] = BlockCapture.capture(chunk, writer);
			written[1] = BlockEntityCapture.capture(chunk, writer);
			written[2] = EntityCapture.capture(entities, writer);
			written[3] = ScheduledTickCapture.captureBlockTicks(chunk, completedTick, writer);
			written[4] = ScheduledTickCapture.captureFluidTicks(chunk, completedTick, writer);
			if (publishedLight) {
				ExtraCapture.capture(chunk, writer);
			} else {
				ExtraCapture.captureWithoutPublishedLight(chunk, writer);
			}
		});
		AdapterLog.logCaptureEnd(dimension, completedTick, written[0], written[1], written[2], written[3], written[4],
			(System.nanoTime() - started) / 1_000L);
		return root;
	}

	// The native section writers remain the only production source of these six sections.
	static byte[] encodeRoot(Identifier dimension, ChunkPos position, RngCapture.PartitionState partition,
			Consumer<CanonicalWriter> nativeSections) {
		Objects.requireNonNull(partition, "partition");
		var writer = new CanonicalWriter().rootCompound()
			.putInt("hash_format", HASH_FORMAT).putString("dimension", dimension.toString())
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
