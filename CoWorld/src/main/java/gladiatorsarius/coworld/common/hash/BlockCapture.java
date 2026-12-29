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
 *
 * <p>A chunk writes one entry per block - 98,304 of them for a full-height chunk - and every entry for the same block
 * state differs only in its three coordinates. The entry's canonical bytes are therefore built once per block state
 * seen in the chunk, from {@link #writeEntry} itself, and each block is that template with three ints poked in and
 * copied to the writer. The bytes are what the per-value path writes; what is saved is one encoder call per value,
 * which put the capture at 31 ms per chunk on the benchmark box. A state whose coordinate values cannot be located
 * unambiguously in its own template falls back to the per-value path, so the fast path can never guess a layout.
 */
public final class BlockCapture {
	/** Coordinate values that a block state name and its property values cannot contain: 0x00 never appears in them. */
	private static final int X_SENTINEL = 0x7f5a0001;
	private static final int Y_SENTINEL = 0x7f5a0002;
	private static final int Z_SENTINEL = 0x7f5a0003;
	/** A root compound holding one member whose key is one byte: its value starts after five header and five key bytes. */
	private static final int COMPOUND_VALUE_PREFIX = 10;

	private BlockCapture() {
	}

	public static void capture(LevelChunk chunk, CanonicalWriter writer) {
		LevelChunkSection[] sections = chunk.getSections();
		int minY = chunk.getMinY();
		Map<BlockState, Template> templates = new HashMap<>();
		byte[] scratch = new byte[256];
		writer.beginList("blocks");
		for (int index = 0; index < sections.length; index++) {
			LevelChunkSection section = sections[index];
			int sectionY = minY + index * 16;
			for (int y = 0; y < 16; y++) {
				for (int z = 0; z < 16; z++) {
					for (int x = 0; x < 16; x++) {
						BlockState state = section.getBlockState(x, y, z);
						Template template = templates.get(state);
						if (template == null) {
							template = template(stateName(state), propertiesOf(state));
							templates.put(state, template);
						}
						if (template.bytes == null) {
							writeEntry(writer, x, sectionY + y, z, stateName(state), propertiesOf(state));
							continue;
						}
						if (scratch.length < template.bytes.length) {
							scratch = new byte[template.bytes.length];
						}
						System.arraycopy(template.bytes, 0, scratch, 0, template.bytes.length);
						writeInt(scratch, template.xOffset, x);
						writeInt(scratch, template.yOffset, sectionY + y);
						writeInt(scratch, template.zOffset, z);
						writer.addEntry(scratch, template.bytes.length);
					}
				}
			}
		}
		writer.end();
	}

	/**
	 * The canonical bytes of one block state's entry, and where its three coordinate values are in them, or the
	 * per-value path's marker when a value cannot be located exactly once.
	 */
	record Template(byte[] bytes, int xOffset, int yOffset, int zOffset) {
	}

	static Template template(String state, Map<String, String> properties) {
		// One root compound holding one member "e", so the entry's bytes are the root's value: five header bytes,
		// four key-length bytes and the single key byte.
		var writer = new CanonicalWriter().rootCompound();
		writer.beginCompound("e");
		putEntry(writer, X_SENTINEL, Y_SENTINEL, Z_SENTINEL, state, properties);
		byte[] root = writer.end().end().toByteArray();
		byte[] bytes = java.util.Arrays.copyOfRange(root, COMPOUND_VALUE_PREFIX, root.length);
		int x = offsetOf(bytes, X_SENTINEL);
		int y = offsetOf(bytes, Y_SENTINEL);
		int z = offsetOf(bytes, Z_SENTINEL);
		if (x < 0 || y < 0 || z < 0) return new Template(null, 0, 0, 0);
		return new Template(bytes, x, y, z);
	}

	/** Where this value's four bytes start, or -1 when it does not appear exactly once. */
	private static int offsetOf(byte[] bytes, int value) {
		int found = -1;
		for (int at = 0; at + 4 <= bytes.length; at++) {
			if (bytes[at] != (byte) (value >>> 24) || bytes[at + 1] != (byte) (value >>> 16)
				|| bytes[at + 2] != (byte) (value >>> 8) || bytes[at + 3] != (byte) value) {
				continue;
			}
			if (found >= 0) return -1;
			found = at;
		}
		return found;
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

	static void writeEntry(CanonicalWriter writer, int x, int y, int z, String state,
						   Map<String, String> properties) {
		writer.addCompound();
		putEntry(writer, x, y, z, state, properties);
		writer.end();
	}

	/** One block entry's members, for a caller that has already opened the compound they go in. */
	static void putEntry(CanonicalWriter writer, int x, int y, int z, String state,
						 Map<String, String> properties) {
		writer.putInt("x", x).putInt("y", y).putInt("z", z).putString("state", state);
		writer.beginCompound("properties");
		for (Map.Entry<String, String> property : properties.entrySet()) {
			writer.putString(property.getKey(), property.getValue());
		}
		writer.end();
	}

	private static <T extends Comparable<T>> String propertyValue(Property<T> property, BlockState state) {
		return property.getName(state.getValue(property));
	}

	private static void writeInt(byte[] out, int offset, int value) {
		out[offset] = (byte) (value >>> 24);
		out[offset + 1] = (byte) (value >>> 16);
		out[offset + 2] = (byte) (value >>> 8);
		out[offset + 3] = (byte) value;
	}
}
