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
	 * The same root with the published light left empty, for a comparison that leaves the light to a later tail.
	 *
	 * <p>The light read takes the engine's publication gate, and the engine's worker holds it while it publishes any
	 * column of the level; a capture taken then is refused. A caller that never compares the light - the install's own
	 * comparison at the tail that wrote the chunk - must not be refused for a publication it does not read.
	 *
	 * <p>Comparison only: the bytes are a valid envelope with an empty light list, which is not any chunk's light.
	 * Never install them, send them, anchor from them or store them as a snapshot.
	 */
	public static byte[] captureAtTickTailWithoutPublishedLight(ServerLevel level, LevelChunk chunk,
			long completedTick, List<? extends Entity> entities, RngCapture.Partitions partitions) {
		return captureAtTickTail(level, chunk, completedTick, entities, partitions, false);
	}

	/**
	 * Refuses before the expensive sections when the engine's worker holds the publication gate. The light read at the
	 * end would refuse anyway; this only saves reading a chunk for an answer already known, and it is what makes the
	 * refusal reachable in a test that holds the gate.
	 */
	/**
	 * Refuses this tail when the engine's worker is publishing light, without reading anything else.
	 *
	 * <p>Public so a caller that is about to spend a full decode on a snapshot can look at the gate first: the capture
	 * that would refuse the tail anyway is the expensive way to find out, and the same refusal is what the caller's
	 * deferral is for.
	 */
	public static void requireFreeLightGate(ServerLevel level) {
		var engine = level.getLightEngine();
		// The same entry the guarded reads use, with nothing to read: it refuses this tail when the worker is
		// publishing, and it is the only way to ask the gate, so there is one answer to "can this tail read light".
		if (engine instanceof PublishedLightGate.Access access) {
			access.coworld$lightPublicationGate().read(() -> null);
		}
	}

	private static byte[] captureAtTickTail(ServerLevel level, LevelChunk chunk, long completedTick,
			List<? extends Entity> entities, RngCapture.Partitions partitions, boolean publishedLight) {
		if (!level.getServer().isSameThread() || level.isHandlingTick()
			|| completedTick < 0 || level.getGameTime() != completedTick) {
			throw new IllegalStateException("not the supplied completed level tick");
		}
		ChunkPos position = chunk.getPos();
		if (chunk.getLevel() != level || level.getChunkSource().getChunkNow(position.x(), position.z()) != chunk) {
			throw new IllegalStateException("not the loaded chunk for the capture level");
		}
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		if (publishedLight) requireFreeLightGate(level);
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
			if (publishedLight) {
				ExtraCapture.capture(chunk, writer);
			} else {
				ExtraCapture.captureWithoutPublishedLight(chunk, writer);
			}
		});
	}

	// The native section writers remain the only production source of these six sections.
	static byte[] encodeRoot(Identifier dimension, ChunkPos position, RngCapture.PartitionState partition,
			Consumer<CanonicalWriter> nativeSections) {
		Objects.requireNonNull(partition, "partition");
		var writer = new CanonicalWriter().rootCompound()
			.putInt("hash_format", 2).putString("dimension", dimension.toString())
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
