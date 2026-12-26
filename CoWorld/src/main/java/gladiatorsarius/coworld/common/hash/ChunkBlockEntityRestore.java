package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Restores detached block entities for already staged blocks, without binding a level or tickers. */
public final class ChunkBlockEntityRestore {
	private ChunkBlockEntityRestore() {
	}

	/** Only interpret eligible vanilla state, with stable rows and sections for the independently expected chunk. */
	public static List<BlockEntity> stage(ListTag rows, List<LevelChunkSection> sections, ChunkPos chunk,
			LevelHeightAccessor destination, HolderLookup.Provider registries) {
		int minY = destination.getMinY();
		int height = destination.getHeight();
		if (height <= 0 || (height & 15) != 0 || (minY & 15) != 0 || sections.size() != height / 16
			|| rows.size() > (long) height * 256) {
			throw new IllegalArgumentException("block entity destination mismatch");
		}
		var result = new ArrayList<BlockEntity>(rows.size());
		BlockPos previous = null;
		for (var item : rows) {
			if (!(item instanceof CompoundTag row) || row.size() != 4
				|| !(row.get("x") instanceof IntTag x) || !(row.get("y") instanceof IntTag y)
				|| !(row.get("z") instanceof IntTag z) || !(row.get("data") instanceof CompoundTag data)
				|| data.contains("x") || data.contains("y") || data.contains("z") || data.contains("keepPacked")
				|| !(data.get("id") instanceof StringTag key)) {
				throw new IllegalArgumentException("invalid snapshot block entity row");
			}
			long yOffset = (long) y.value() - minY;
			var pos = new BlockPos(x.value(), y.value(), z.value());
			if ((pos.getX() >> 4) != chunk.x() || (pos.getZ() >> 4) != chunk.z() || yOffset < 0 || yOffset >= height
				|| (previous != null && BlockEntityCapture.BY_YZX.compare(previous, pos) >= 0)) {
				throw new IllegalArgumentException("outside, duplicate or unordered snapshot block entity position");
			}
			Identifier id = Identifier.tryParse(key.value());
			if (id == null || !id.toString().equals(key.value()) || !"minecraft".equals(id.getNamespace())) {
				throw new IllegalArgumentException("invalid vanilla snapshot block entity ID");
			}
			var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(id)
				.orElseThrow(() -> new IllegalArgumentException("unknown snapshot block entity ID"));
			var state = sections.get((int) yOffset >> 4).getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
			if (!type.isValid(state)) throw new IllegalArgumentException("snapshot block entity type does not match block");
			var entity = type.create(pos, state);
			if (entity == null || entity.getType() != type || !entity.getBlockPos().equals(pos) || entity.getLevel() != null) {
				throw new IllegalArgumentException("could not stage detached snapshot block entity");
			}
			if (entity instanceof PistonMovingBlockEntity && (!(data.get("progress") instanceof FloatTag)
				|| !(data.get("progress_o") instanceof FloatTag) || !(data.get("last_ticked") instanceof LongTag)
				|| !(data.get("death_ticks") instanceof IntTag))) {
				throw new IllegalArgumentException("invalid snapshot piston overlay");
			}
			var problems = new ProblemReporter.Collector();
			entity.loadWithComponents(TagValueInput.create(problems, registries, data.copy()));
			if (!problems.isEmpty() || entity.getLevel() != null || entity.getBlockState() != state || entity.isRemoved()) {
				throw new IllegalArgumentException("could not read detached snapshot block entity data");
			}
			if (entity instanceof PistonMovingBlockEntity piston) BlockEntityCapture.restorePistonOverlay(data, piston);
			if (!Arrays.equals(canonical(data), canonical(BlockEntityCapture.savedCanonicalData(entity, registries)))) {
				throw new IllegalArgumentException("snapshot block entity data changed on native round trip");
			}
			result.add(entity);
			previous = pos;
		}
		return List.copyOf(result);
	}

	private static byte[] canonical(CompoundTag data) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(data, writer);
		return writer.end().toByteArray();
	}
}
