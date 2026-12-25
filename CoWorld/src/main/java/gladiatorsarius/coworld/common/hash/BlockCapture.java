package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.HashMap;
import java.util.Map;

/**
 * Streams the {@code blocks} root list in {@code (y, z, x)} order, per adapter.md. Sections are
 * stored bottom-up, so the native iteration order is already canonical. Snapshot-time only.
 */
public final class BlockCapture {
	private BlockCapture() {
	}

	public static void capture(LevelChunk chunk, CanonicalWriter writer) {
		LevelChunkSection[] sections = chunk.getSections();
		int minY = chunk.getMinY();
		Map<String, String> properties = new HashMap<>();
		writer.beginList("blocks");
		for (int index = 0; index < sections.length; index++) {
			LevelChunkSection section = sections[index];
			int sectionY = minY + index * 16;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						BlockState state = section.getBlockState(x, y, z);
						ResourceKey<Block> key = BuiltInRegistries.BLOCK.getResourceKey(state.getBlock())
							.orElseThrow(() -> new IllegalStateException("block not registered"));
						properties.clear();
						for (Property<?> property : state.getBlock().getStateDefinition().getProperties()) {
							properties.put(property.getName(), propertyValue(property, state));
						}
						writeEntry(writer, x, sectionY + y, z, key.identifier().toString(), properties);
					}
				}
			}
		}
		writer.end();
	}

	static void writeEntry(CanonicalWriter writer, int x, int y, int z, String state,
						   Map<String, String> properties) {
		writer.addCompound();
		writer.putInt("x", x).putInt("y", y).putInt("z", z).putString("state", state);
		writer.beginCompound("properties");
		for (Map.Entry<String, String> property : properties.entrySet()) {
			writer.putString(property.getKey(), property.getValue());
		}
		writer.end().end();
	}

	private static <T extends Comparable<T>> String propertyValue(Property<T> property, BlockState state) {
		return property.getName(state.getValue(property));
	}
}
