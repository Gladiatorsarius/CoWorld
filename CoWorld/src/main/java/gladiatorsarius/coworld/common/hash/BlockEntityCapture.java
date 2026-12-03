package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Streams the {@code block_entities} root list, per adapter.md. Live and pending block entities
 * share one save path, and chunk-storage plumbing is removed before canonicalisation.
 */
public final class BlockEntityCapture {
	static final Comparator<BlockPos> BY_YZX = Comparator.comparingInt((BlockPos pos) -> pos.getY())
		.thenComparingInt(pos -> pos.getZ())
		.thenComparingInt(pos -> pos.getX());

	private BlockEntityCapture() {
	}

	public static void capture(LevelChunk chunk, CanonicalWriter writer) {
		List<BlockPos> positions = new ArrayList<>(chunk.getBlockEntitiesPos());
		positions.sort(BY_YZX);
		HolderLookup.Provider registries = chunk.getLevel().registryAccess();
		writer.beginList("block_entities");
		for (BlockPos pos : positions) {
			CompoundTag data = chunk.getBlockEntityNbtForSaving(pos, registries);
			if (data == null) throw new IllegalStateException("missing block entity data");
			writeEntry(writer, pos.getX(), pos.getY(), pos.getZ(), data);
		}
		writer.end();
	}

	static void writeEntry(CanonicalWriter writer, int x, int y, int z, CompoundTag source) {
		CompoundTag data = normalize(source);
		if (!data.contains("id")) throw new IllegalStateException("block entity missing id");
		writer.addCompound();
		writer.putInt("x", x).putInt("y", y).putInt("z", z);
		CanonicalNbt.put("data", data, writer);
		writer.end();
	}

	static CompoundTag normalize(CompoundTag source) {
		CompoundTag data = source.copy();
		data.remove("keepPacked");
		data.remove("x");
		data.remove("y");
		data.remove("z");
		return data;
	}
}
