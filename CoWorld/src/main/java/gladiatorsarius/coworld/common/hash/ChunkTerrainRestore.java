package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.EnumSet;
import java.util.List;

/** Composes the native terrain and scheduled queues of one decoded root without publishing a chunk. */
public final class ChunkTerrainRestore {
	private ChunkTerrainRestore() {
	}

	public record Staged(LevelChunk chunk, List<BlockEntity> blockEntities,
			List<ChunkLightRestore.Layer> light, boolean capturedLightCorrect) {
	}

	/**
	 * The caller supplies the independently expected destination chunk at a real completed tick tail.
	 * These thread and handling-state guards cannot prove that call site. The caller validates eligibility
	 * and retains exclusive access to the decoded root. The returned shell is not loaded or registered.
	 * The staged block entities and light layers remain separate and unbound.
	 * Entity state, block events, shared counters and random partitions are not restored here.
	 */
	public static Staged stageTerrain(CompoundTag root, ServerLevel destination, ChunkPos position) {
		if (!destination.getServer().isSameThread() || destination.isHandlingTick()) {
			throw new IllegalStateException("snapshot staging is not on the destination server thread outside level handling");
		}
		SnapshotAdapter.validateRootEnvelope(root, destination.dimension().identifier(), position);
		var extra = root.getCompound("extra").orElseThrow();
		var registries = destination.registryAccess();
		var sections = ChunkSectionRestore.stage(root.getList("blocks").orElseThrow(),
			extra.getList("biomes").orElseThrow(), destination, registries.lookupOrThrow(Registries.BIOME));
		var heightmaps = ChunkHeightmapRestore.stage(extra.getList("heightmaps").orElseThrow(), destination);
		requireFullHeightmaps(heightmaps);
		var light = ChunkLightRestore.stage(extra.getList("light").orElseThrow(), destination.getLightEngine());
		var blockEntities = ChunkBlockEntityRestore.stage(root.getList("block_entities").orElseThrow(),
			sections, position, destination, registries);
		var blocks = ScheduledTickCapture.restoreBlockTicks(position, root.getList("block_ticks").orElseThrow());
		var fluids = ScheduledTickCapture.restoreFluidTicks(position, root.getList("fluid_ticks").orElseThrow());
		var chunk = new LevelChunk(destination, position, UpgradeData.EMPTY, blocks, fluids,
			extra.getLong("inhabited_time").orElseThrow(), sections.toArray(LevelChunkSection[]::new), null, null);
		for (var layer : heightmaps) chunk.setHeightmap(layer.type(), layer.cells().getRaw());
		return new Staged(chunk, blockEntities, light, extra.getByte("light_correct").orElseThrow() == 1);
	}

	static void requireFullHeightmaps(List<ChunkHeightmapRestore.Layer> heightmaps) {
		var present = EnumSet.noneOf(Heightmap.Types.class);
		for (var layer : heightmaps) present.add(layer.type());
		if (!present.containsAll(ChunkStatus.FULL.heightmapsAfter())) {
			throw new IllegalArgumentException("full native chunk requires its default heightmap types");
		}
	}
}
