package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Streams the {@code blocks} root list in the sectioned, palette-encoded form {@link BlockSectionFormat} defines.
 * Snapshot-time only.
 *
 * <p>One section that holds only air writes nothing at all: {@link LevelChunkSection#hasOnlyAir()} answers that in
 * one field read, so a chunk's air sections cost no cells and no bytes. That field is the section's own count of
 * non-air blocks, which {@code setBlockState} maintains and the section constructor recomputes, so it is a fact about
 * the cells and not about the palette's history. A section that holds anything else is read
 * once per cell, and each distinct state it holds becomes one palette entry carrying the state name and properties
 * once instead of once per block. The cell pass remains - the palette read is the work this path cannot avoid
 * without an accessor into the section's own storage - but the bytes it produces are the palette plus one index per
 * cell, not a compound per cell.
 *
 * <p>Palette order follows the content: the distinct states are ordered by {@link BlockSectionFormat#key}, so the
 * same section encodes identically whichever order its states were first seen in.
 */
public final class BlockCapture {
	private BlockCapture() {
	}

	public static int capture(LevelChunk chunk, CanonicalWriter writer) {
		return capture(chunk.getSections(), chunk.getMinY(), writer);
	}

	/**
	 * Writes the sections of one chunk whose lowest section starts at {@code minY}, and answers how many sections it
	 * wrote, which is the number of rows the root's {@code blocks} list carries.
	 */
	public static int capture(LevelChunkSection[] sections, int minY, CanonicalWriter writer) {
		writer.beginList("blocks");
		int written = 0;
		for (int index = 0; index < sections.length; index++) {
			LevelChunkSection section = sections[index];
			if (section.hasOnlyAir()) continue;
			writeSection(writer, minY + index * BlockSectionFormat.SECTION_HEIGHT, section);
			written++;
		}
		writer.end();
		return written;
	}

	private static void writeSection(CanonicalWriter writer, int sectionY, LevelChunkSection section) {
		var states = section.getStates();
		var distinct = new ArrayList<BlockState>();
		var seen = new IdentityHashMap<BlockState, Integer>();
		var keys = new ArrayList<String>();
		var properties = new ArrayList<Map<String, String>>();
		int[] cells = new int[BlockSectionFormat.CELLS];
		for (int cell = 0; cell < cells.length; cell++) {
			int x = cell & 15;
			int z = (cell >>> 4) & 15;
			int y = cell >>> 8;
			BlockState state = states.get(x, y, z);
			Integer known = seen.get(state);
			if (known == null) {
				known = distinct.size();
				seen.put(state, known);
				distinct.add(state);
				Map<String, String> values = propertiesOf(state);
				properties.add(values);
				keys.add(BlockSectionFormat.key(stateName(state), values));
			}
			cells[cell] = known;
		}
		Integer[] order = new Integer[distinct.size()];
		for (int position = 0; position < order.length; position++) order[position] = position;
		Arrays.sort(order, Comparator.comparing(keys::get));
		int[] canonical = new int[order.length];
		for (int position = 0; position < order.length; position++) canonical[order[position]] = position;
		for (int cell = 0; cell < cells.length; cell++) cells[cell] = canonical[cells[cell]];
		writer.addCompound().putInt(BlockSectionFormat.Y, sectionY);
		writer.beginList(BlockSectionFormat.PALETTE);
		for (Integer position : order) {
			writer.addCompound().putString(BlockSectionFormat.STATE, stateName(distinct.get(position)));
			writer.beginCompound(BlockSectionFormat.PROPERTIES);
			for (Map.Entry<String, String> property : properties.get(position).entrySet()) {
				writer.putString(property.getKey(), property.getValue());
			}
			writer.end();
			writer.end();
		}
		writer.end();
		if (BlockSectionFormat.bits(order.length) > 0) {
			writer.putLongArray(BlockSectionFormat.DATA, BlockSectionFormat.pack(cells, order.length));
		}
		writer.end();
	}

	static String stateName(BlockState state) {
		ResourceKey<Block> key = BuiltInRegistries.BLOCK.getResourceKey(state.getBlock())
			.orElseThrow(() -> new IllegalStateException("block not registered"));
		return key.identifier().toString();
	}

	static Map<String, String> propertiesOf(BlockState state) {
		Map<String, String> properties = new HashMap<>();
		for (Property<?> property : state.getBlock().getStateDefinition().getProperties()) {
			properties.put(property.getName(), propertyValue(property, state));
		}
		return properties;
	}

	private static <T extends Comparable<T>> String propertyValue(Property<T> property, BlockState state) {
		return property.getName(state.getValue(property));
	}
}
