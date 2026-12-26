package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;

/** Stages the native packed heightmap data without priming or mutating a chunk. */
public final class ChunkHeightmapRestore {
	private static final int CELLS = 256;
	private static final Heightmap.Types[] TYPES = Heightmap.Types.values();

	private ChunkHeightmapRestore() {
	}

	public record Layer(Heightmap.Types type, SimpleBitStorage cells) {
	}

	/** The destination's build height determines the packing, not the row's array size. */
	public static List<Layer> stage(ListTag rows, LevelHeightAccessor destination) {
		int height = destination.getHeight();
		if (height <= 0 || height == Integer.MAX_VALUE || rows.size() > TYPES.length) {
			throw new IllegalArgumentException("invalid snapshot heightmap range or count");
		}
		int bits = Mth.ceillog2(height + 1);
		int perWord = Long.SIZE / bits;
		int words = (CELLS + perWord - 1) / perWord;
		String previous = null;
		var result = new ArrayList<Layer>(rows.size());
		for (var item : rows) {
			if (!(item instanceof CompoundTag row) || row.size() != 2
				|| !(row.get("type") instanceof StringTag key)
				|| !(row.get("data") instanceof LongArrayTag data) || data.size() != words) {
				throw new IllegalArgumentException("invalid snapshot heightmap row");
			}
			var type = fromKey(key.value());
			// Vanilla serialization keys are ASCII, so natural string order matches unsigned UTF-8.
			if (previous != null && previous.compareTo(key.value()) >= 0) {
				throw new IllegalArgumentException("duplicate or unordered snapshot heightmap type");
			}
			var cells = new SimpleBitStorage(bits, CELLS, data.getAsLongArray().clone());
			for (int cell = 0; cell < CELLS; cell++) {
				if (cells.get(cell) > height) throw new IllegalArgumentException("snapshot heightmap cell out of range");
			}
			result.add(new Layer(type, cells));
			previous = key.value();
		}
		return List.copyOf(result);
	}

	private static Heightmap.Types fromKey(String key) {
		for (var type : TYPES) {
			if (type.getSerializationKey().equals(key)) return type;
		}
		throw new IllegalArgumentException("unknown snapshot heightmap type");
	}
}
