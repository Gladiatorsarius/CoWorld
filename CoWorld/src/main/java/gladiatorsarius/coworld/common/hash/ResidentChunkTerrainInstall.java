package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Installs a snapshot's terrain and block entities into a paused, resident chunk in place.
 *
 * <p>The one-slot path exists to prove that a destination continues a source exactly; it can only accept a chunk that
 * already matches the snapshot everywhere but one slot. A real destination never starts that way, so this is the
 * general step: every section, every heightmap and the chunk's block-entity set come from the snapshot, whatever the
 * destination held before.
 *
 * <p>A loaded {@code LevelChunk} cannot be replaced through any public API, so the state is written into the live
 * chunk: its sections are its own array, and its block entities are cleared before the snapshot's are registered,
 * because a general restore must also remove what the snapshot does not carry. Heightmaps and the chunk's other
 * metadata belong to {@link ResidentChunkMetadataRestore}, which the caller runs beside this.
 * The caller keeps the level paused throughout and verifies the result; nothing here decides that the chunk is
 * caught up, changes light, touches entities or scheduled queues, or marks ownership.
 *
 * <p>Fail closed in the same way the one-slot path is: a snapshot whose sections, heightmaps or block entities cannot
 * be staged for this destination refuses before anything is written, and a write that leaves the chunk disagreeing
 * with the staged state is a failure the caller must not resume from.
 *
 * <p>Server thread only, at a paused tail.
 */
public final class ResidentChunkTerrainInstall {
	private ResidentChunkTerrainInstall() {
	}

	/**
	 * Writes this snapshot's terrain, heightmaps and block entities into the resident chunk.
	 *
	 * @param root the decoded, clock-corrected snapshot root for exactly this chunk
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, CompoundTag root,
			SnapshotEnvelopeBatch batch) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(target, "target");
		Objects.requireNonNull(root, "root");
		Objects.requireNonNull(batch, "batch");
		ChunkPos position = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| target.getClass() != LevelChunk.class
			|| level.getChunkSource().getChunkNow(position.x(), position.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused terrain boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier())
			|| !batch.unit().chunks().equals(Set.of(position))) {
			throw new IllegalArgumentException("native terrain restore requires the exact singleton unit");
		}
		if (batch.blockRowsTick(position) != level.getGameTime()) {
			throw new IllegalArgumentException("native terrain restore tick mismatch");
		}
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		SnapshotAdapter.validateRootEnvelope(root, level.dimension().identifier(), position);

		var staged = ChunkTerrainRestore.stageTerrain(root, level, position);
		List<LevelChunkSection> sections = Arrays.asList(staged.chunk().getSections());
		LevelChunkSection[] live = target.getSections();
		if (sections.size() != live.length) {
			throw new IllegalArgumentException("native terrain restore section count differs from the destination");
		}
		for (int index = 0; index < live.length; index++) {
			if (sections.get(index) == null) {
				throw new IllegalArgumentException("native terrain restore has an empty section");
			}
		}
		// Everything the snapshot states is staged and checked before the first write; a refusal here leaves the
		// destination exactly as it was.
		var blockEntities = staged.blockEntities();
		for (var blockEntity : blockEntities) {
			if (!BlockEventCapture.inChunk(blockEntity.getBlockPos(), position.x(), position.z())) {
				throw new IllegalArgumentException("native terrain restore block entity outside its chunk");
			}
		}
		// The root's own inventory has to agree with what staging produced, or the two descriptions disagree.
		if (root.getList("block_entities").orElseThrow().size() != blockEntities.size()) {
			throw new IllegalArgumentException("native terrain restore block entity inventory mismatch");
		}

		LevelChunkSection[] before = live.clone();
		var beforeEntities = new java.util.ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();
		for (var pos : target.getBlockEntitiesPos()) {
			var blockEntity = target.getBlockEntity(pos);
			if (blockEntity != null) beforeEntities.add(blockEntity);
		}
		try {
			System.arraycopy(sections.toArray(LevelChunkSection[]::new), 0, live, 0, live.length);
			target.clearAllBlockEntities();
			for (var blockEntity : blockEntities) {
				target.setBlockEntity(blockEntity);
			}
			requireInstalled(target, sections, blockEntities);
			target.markUnsaved();
		} catch (RuntimeException failure) {
			try {
				System.arraycopy(before, 0, live, 0, live.length);
				target.clearAllBlockEntities();
				for (var blockEntity : beforeEntities) {
					target.setBlockEntity(blockEntity);
				}
			} catch (RuntimeException rollback) {
				throw new IllegalStateException("native terrain restore failed and could not be rolled back", rollback);
			}
			throw failure;
		}
	}

	private static void requireInstalled(LevelChunk target, List<LevelChunkSection> sections,
			List<net.minecraft.world.level.block.entity.BlockEntity> blockEntities) {
		LevelChunkSection[] live = target.getSections();
		for (int index = 0; index < live.length; index++) {
			if (live[index] != sections.get(index)) {
				throw new IllegalStateException("native terrain restore section was not installed");
			}
		}
		if (target.getBlockEntities().size() != blockEntities.size()) {
			throw new IllegalStateException("native terrain restore block entity count differs");
		}
	}
}
