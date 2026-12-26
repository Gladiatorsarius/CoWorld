package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.util.ArrayList;
import java.util.List;

/** Combines validated snapshot blocks and biomes into detached native sections, not a live chunk. */
public final class ChunkSectionRestore {
	private ChunkSectionRestore() {
	}

	/**
	 * Supply independently established destination height and the destination's biome registry.
	 * Keep the decoded lists stable during staging. The sections are bottom-up and own their palettes;
	 * no data is installed, and no other required snapshot field is validated here.
	 */
	public static List<LevelChunkSection> stage(ListTag blocks, ListTag biomes, LevelHeightAccessor destination,
			Registry<Biome> registry) {
		var blockPalettes = BlockSnapshotRestore.stage(blocks, destination);
		var biomePalettes = stageBiomePalettes(biomes, destination, registry);
		var sections = new ArrayList<LevelChunkSection>(biomePalettes.size());
		for (int section = 0; section < biomePalettes.size(); section++) {
			sections.add(new LevelChunkSection(blockPalettes.get(section), biomePalettes.get(section)));
		}
		return List.copyOf(sections);
	}

	static List<PalettedContainer<Holder<Biome>>> stageBiomePalettes(ListTag rows, LevelHeightAccessor destination,
			Registry<Biome> registry) {
		int minY = destination.getMinY();
		int height = destination.getHeight();
		if (height <= 0 || (height & 15) != 0 || (minY & 15) != 0 || (long) minY + height - 1 > Integer.MAX_VALUE
			|| rows.size() != height / 16) {
			throw new IllegalArgumentException("snapshot biome section count or destination height mismatch");
		}
		var strategy = Strategy.createForBiomes(registry.asHolderIdMap());
		var palettes = new ArrayList<PalettedContainer<Holder<Biome>>>(rows.size());
		for (int section = 0; section < rows.size(); section++) {
			palettes.add(readBiomes(rows, section, minY + section * 16, registry, strategy));
		}
		return List.copyOf(palettes);
	}

	private static PalettedContainer<Holder<Biome>> readBiomes(ListTag rows, int index, int sectionY,
			Registry<Biome> registry, Strategy<Holder<Biome>> strategy) {
		if (!(rows.get(index) instanceof CompoundTag row) || row.size() != 3
			|| !(row.get("y") instanceof IntTag y) || y.value() != sectionY
			|| !(row.get("palette") instanceof ListTag palette) || palette.isEmpty() || palette.size() > 64
			|| !(row.get("data") instanceof IntArrayTag data) || data.size() != 64) {
			throw new IllegalArgumentException("invalid snapshot biome section " + index);
		}
		var holders = new ArrayList<Holder<Biome>>(palette.size());
		String previous = null;
		for (var node : palette) {
			if (!(node instanceof StringTag name)) throw new IllegalArgumentException("invalid snapshot biome ID");
			Identifier id = Identifier.tryParse(name.value());
			if (id == null || !id.toString().equals(name.value())) throw new IllegalArgumentException("invalid snapshot biome ID");
			// Valid namespaced Minecraft IDs are ASCII, so this is also unsigned UTF-8 order.
			if (previous != null && previous.compareTo(name.value()) >= 0) {
				throw new IllegalArgumentException("duplicate or unordered snapshot biome ID");
			}
			holders.add(registry.get(id).orElseThrow(() -> new IllegalArgumentException("unknown snapshot biome ID")));
			previous = name.value();
		}
		int[] cells = data.getAsIntArray();
		long used = 0;
		for (int cell : cells) {
			if (cell < 0 || cell >= holders.size()) throw new IllegalArgumentException("snapshot biome palette index out of range");
			used |= 1L << cell;
		}
		if (Long.bitCount(used) != holders.size()) throw new IllegalArgumentException("unused snapshot biome ID");
		Holder<Biome> initial = holders.get(cells[0]);
		var result = new PalettedContainer<>(initial, strategy);
		for (int cell = 0; cell < cells.length; cell++) {
			Holder<Biome> value = holders.get(cells[cell]);
			if (value != initial) result.getAndSetUnchecked(cell & 3, cell >>> 4, (cell >>> 2) & 3, value);
		}
		return result;
	}
}
