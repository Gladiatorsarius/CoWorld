package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Stages the sectioned {@code blocks} list into native block-state palettes, without touching a live chunk. */
public final class BlockSnapshotRestore {
	private BlockSnapshotRestore() {
	}

	/**
	 * The caller supplies the destination dimension's build height and stable decoded list. The list carries one row
	 * per section that holds a non-air block, in ascending Y order, in the form {@link BlockSectionFormat} defines; a
	 * section the list does not name is all air. Returned palettes are detached and ordered from the bottom section
	 * up. They are block-state input to a later section build, not complete native sections: this neither supplies
	 * biome state nor installs anything.
	 */
	public static List<PalettedContainer<BlockState>> stage(ListTag blocks, LevelHeightAccessor destination) {
		int minY = destination.getMinY();
		int height = destination.getHeight();
		if (height <= 0 || (height & 15) != 0 || (minY & 15) != 0
			|| (long) minY + height - 1 > Integer.MAX_VALUE) {
			throw new IllegalArgumentException("snapshot block section count or destination height mismatch");
		}
		int sectionCount = height >>> 4;
		var decoded = BlockSectionFormat.decode(blocks, minY, sectionCount);
		var sections = new ArrayList<PalettedContainer<BlockState>>(sectionCount);
		var strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
		var knownBlocks = new HashMap<String, Block>();
		BlockState air = Blocks.AIR.defaultBlockState();
		int next = 0;
		for (int section = 0; section < sectionCount; section++) {
			int sectionY = minY + section * BlockSectionFormat.SECTION_HEIGHT;
			var palette = new PalettedContainer<>(air, strategy);
			if (next < decoded.size() && decoded.get(next).y() == sectionY) {
				fill(decoded.get(next), palette, air, knownBlocks);
				next++;
			}
			sections.add(palette);
		}
		return List.copyOf(sections);
	}

	private static void fill(BlockSectionFormat.Section section, PalettedContainer<BlockState> palette, BlockState air,
			Map<String, Block> knownBlocks) {
		var states = new ArrayList<BlockState>(section.palette().size());
		for (BlockSectionFormat.PaletteEntry entry : section.palette()) {
			states.add(readState(entry.state(), entry.properties(), knownBlocks));
		}
		int[] cells = section.cells();
		for (int cell = 0; cell < cells.length; cell++) {
			BlockState state = states.get(cells[cell]);
			if (state != air) palette.getAndSetUnchecked(cell & 15, cell >>> 8, (cell >>> 4) & 15, state);
		}
	}

	private static BlockState readState(String id, CompoundTag values, Map<String, Block> knownBlocks) {
		Block block = knownBlocks.computeIfAbsent(id, BlockSnapshotRestore::readBlock);
		var properties = block.getStateDefinition().getProperties();
		if (properties.size() != values.size()) throw new IllegalArgumentException("snapshot block property count mismatch");
		BlockState state = block.defaultBlockState();
		for (Property<?> property : properties) {
			if (!(values.get(property.getName()) instanceof StringTag value)) {
				throw new IllegalArgumentException("missing or invalid snapshot block property");
			}
			state = withProperty(state, property, value.value());
		}
		return state;
	}

	private static Block readBlock(String name) {
		Identifier id = Identifier.tryParse(name);
		if (id == null || !id.toString().equals(name)) throw new IllegalArgumentException("invalid snapshot block ID");
		return BuiltInRegistries.BLOCK.getOptional(id)
			.orElseThrow(() -> new IllegalArgumentException("unknown snapshot block ID"));
	}

	private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property,
			String name) {
		T value = property.getValue(name)
			.orElseThrow(() -> new IllegalArgumentException("unknown snapshot block property value"));
		if (!property.getName(value).equals(name)) throw new IllegalArgumentException("non-canonical block property value");
		return state.setValue(property, value);
	}
}
