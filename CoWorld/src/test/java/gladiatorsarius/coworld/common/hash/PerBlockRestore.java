package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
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

/** The removed per-block {@code blocks} reader, kept only for the before/after harness. Stages the format-1 blocks list into native block-state palettes, without touching a live chunk. */
public final class PerBlockRestore {
	private PerBlockRestore() {
	}

	/**
	 * The caller supplies the destination dimension's build height and stable decoded list. The list
	 * must contain every position, including air, in canonical order. Returned palettes are detached
	 * and ordered from the bottom section up. They are block-state input to a later section build,
	 * not complete native sections: this neither supplies biome state nor installs anything.
	 */
	public static List<PalettedContainer<BlockState>> stage(ListTag blocks, LevelHeightAccessor destination) {
		int minY = destination.getMinY();
		int height = destination.getHeight();
		if (height <= 0 || (height & 15) != 0 || (minY & 15) != 0
			|| (long) minY + height - 1 > Integer.MAX_VALUE || (long) height * 256 != blocks.size()) {
			throw new IllegalArgumentException("snapshot block count or destination height mismatch");
		}
		int sectionCount = height >>> 4;
		var sections = new ArrayList<PalettedContainer<BlockState>>(sectionCount);
		var strategy = Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY);
		var knownBlocks = new HashMap<String, Block>();
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int section = 0; section < sectionCount; section++) {
			var palette = new PalettedContainer<>(air, strategy);
			for (int index = 0; index < 4096; index++) {
				int x = index & 15;
				int y = index >>> 8;
				int z = (index >>> 4) & 15;
				int rowIndex = (section << 12) + index;
				if (!(blocks.get(rowIndex) instanceof CompoundTag row) || row.size() != 5
					|| !(row.get("x") instanceof IntTag rowX) || rowX.value() != x
					|| !(row.get("y") instanceof IntTag rowY) || rowY.value() != minY + section * 16 + y
					|| !(row.get("z") instanceof IntTag rowZ) || rowZ.value() != z
					|| !(row.get("state") instanceof StringTag id)
					|| !(row.get("properties") instanceof CompoundTag properties)) {
					throw new IllegalArgumentException("invalid snapshot block row " + rowIndex);
				}
				Block block = knownBlocks.computeIfAbsent(id.value(), PerBlockRestore::readBlock);
				BlockState state = readState(block, properties);
				if (state != air) palette.getAndSetUnchecked(x, y, z, state);
			}
			sections.add(palette);
		}
		return List.copyOf(sections);
	}

	private static Block readBlock(String name) {
		Identifier id = Identifier.tryParse(name);
		if (id == null || !id.toString().equals(name)) throw new IllegalArgumentException("invalid snapshot block ID");
		return BuiltInRegistries.BLOCK.getOptional(id)
			.orElseThrow(() -> new IllegalArgumentException("unknown snapshot block ID"));
	}

	private static BlockState readState(Block block, CompoundTag values) {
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

	private static <T extends Comparable<T>> BlockState withProperty(BlockState state, Property<T> property,
			String name) {
		T value = property.getValue(name)
			.orElseThrow(() -> new IllegalArgumentException("unknown snapshot block property value"));
		if (!property.getName(value).equals(name)) throw new IllegalArgumentException("non-canonical block property value");
		return state.setValue(property, value);
	}
}
