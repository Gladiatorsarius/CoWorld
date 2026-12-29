package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.ChunkHeightmapRestore;
import gladiatorsarius.coworld.common.hash.ChunkLightRestore;
import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The {@code extra} metadata a live chunk carries: status, inhabited time, light flag, biomes, light and heightmaps.
 *
 * <p>adapter.md fixes the shape and the order of every one of these lists, and the light read goes through the native
 * publication gate rather than the queue-aware getter. A unit test cannot reach any of it: the values come from a
 * generated chunk, a real light engine and a real heightmap set, and the capture refuses while the level is handling a
 * tick.
 */
public final class ExtraMetadataGameTest {
	@GameTest
	public void extraCarriesTheLiveChunkMetadata(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "extra metadata", level ->
			problem(extraOf(level, GameTestCapture.chunkOf(target))));
	}

	@GameTest
	public void stagedMetadataComesFromTheCapturedRoot(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		GameTestCapture.onceAtServerTail(helper, "extra staging", level -> {
			var extra = extraOf(level, GameTestCapture.chunkOf(target));
			ListTag heightmaps = extra.getList("heightmaps").orElseThrow();
			List<ChunkHeightmapRestore.Layer> stagedMaps = ChunkHeightmapRestore.stage(heightmaps, level);
			var capturedCells = new HashMap<String, long[]>();
			for (Tag tag : heightmaps) {
				var row = (CompoundTag) tag;
				capturedCells.put(row.getString("type").orElseThrow(),
					((LongArrayTag) row.get("data")).getAsLongArray());
			}
			var stagedCells = new HashMap<String, long[]>();
			for (ChunkHeightmapRestore.Layer layer : stagedMaps) {
				stagedCells.put(layer.type().getSerializationKey(), layer.cells().getRaw());
			}
			String problem = sameKeys(capturedCells, stagedCells, "heightmap");
			if (problem != null) return problem;
			for (Map.Entry<String, long[]> entry : capturedCells.entrySet()) {
				if (!Arrays.equals(entry.getValue(), stagedCells.get(entry.getKey()))) {
					return "the staged " + entry.getKey() + " heightmap does not carry the captured cells";
				}
			}
			ListTag light = extra.getList("light").orElseThrow();
			List<ChunkLightRestore.Layer> stagedLight = ChunkLightRestore.stage(light, level.getLightEngine());
			var capturedLayers = new HashMap<String, byte[]>();
			for (Tag tag : light) {
				var row = (CompoundTag) tag;
				// The row carries the section's lowest block y, which is the section index shifted by four: the stage
				// reports the index, so the key is the index on both sides.
				capturedLayers.put((row.getInt("y").orElseThrow() >> 4) + "/" + row.getString("layer").orElseThrow(),
					((ByteArrayTag) row.get("data")).getAsByteArray());
			}
			var stagedLayers = new HashMap<String, byte[]>();
			for (ChunkLightRestore.Layer layer : stagedLight) {
				stagedLayers.put(layer.sectionY() + "/" + layer.light().name().toLowerCase(Locale.ROOT),
					layer.data().getData());
			}
			problem = sameKeys(capturedLayers, stagedLayers, "light");
			if (problem != null) return problem;
			for (Map.Entry<String, byte[]> entry : capturedLayers.entrySet()) {
				if (!Arrays.equals(entry.getValue(), stagedLayers.get(entry.getKey()))) {
					return "the staged light layer " + entry.getKey() + " does not carry the captured bytes";
				}
			}
			return "ok";
		});
	}

	/** The stage has to produce exactly the rows the root carries, keyed the same way. */
	private static String sameKeys(Map<String, ?> captured, Map<String, ?> staged, String what) {
		return captured.keySet().equals(staged.keySet()) ? null
			: "the stage produced " + what + " rows " + staged.keySet() + " for the root's " + captured.keySet();
	}

	private static String problem(CompoundTag extra) {
		if (!"minecraft:full".equals(extra.getString("chunk_status").orElse(""))) {
			return "the chunk status is " + extra.getString("chunk_status").orElse("<none>");
		}
		if (!(extra.get("inhabited_time") instanceof LongTag)) return "the chunk has no inhabited time";
		if (!(extra.get("light_correct") instanceof ByteTag flag) || (flag.value() != 0 && flag.value() != 1)) {
			return "the chunk has no light_correct flag";
		}
		String problem = biomeProblem(extra.getList("biomes").orElseThrow());
		if (problem != null) return problem;
		problem = lightProblem(extra.getList("light").orElseThrow());
		if (problem != null) return problem;
		problem = heightmapProblem(extra.getList("heightmaps").orElseThrow());
		return problem == null ? "ok" : problem;
	}

	private static String biomeProblem(ListTag rows) {
		if (rows.isEmpty()) return "the chunk carries no biome rows";
		int previousY = Integer.MIN_VALUE;
		for (Tag tag : rows) {
			var row = (CompoundTag) tag;
			int y = row.getInt("y").orElse(Integer.MIN_VALUE);
			if (y <= previousY) return "the biome rows are not sorted by y";
			previousY = y;
			if (row.getList("palette").orElseThrow().isEmpty()) return "a biome row has an empty palette";
			if (!(row.get("data") instanceof IntArrayTag data) || data.getAsIntArray().length != 64) {
				return "a biome row does not carry 64 quart cells";
			}
		}
		return null;
	}

	private static String lightProblem(ListTag rows) {
		if (rows.isEmpty()) return "the chunk carries no light rows";
		int previousY = Integer.MIN_VALUE;
		String previousLayer = "";
		for (Tag tag : rows) {
			var row = (CompoundTag) tag;
			int y = row.getInt("y").orElse(Integer.MIN_VALUE);
			String layer = row.getString("layer").orElse("");
			if (!"block".equals(layer) && !"sky".equals(layer)) return "a light row names layer " + layer;
			if (y < previousY || (y == previousY && layer.compareTo(previousLayer) <= 0)) {
				return "the light rows are not sorted by y and layer";
			}
			previousY = y;
			previousLayer = layer;
			if (!(row.get("data") instanceof ByteArrayTag data) || data.getAsByteArray().length != 2048) {
				return "a light row does not carry a packed 2048-byte layer";
			}
		}
		return null;
	}

	private static String heightmapProblem(ListTag rows) {
		if (rows.isEmpty()) return "the chunk carries no heightmap rows";
		String previous = "";
		for (Tag tag : rows) {
			var row = (CompoundTag) tag;
			String type = row.getString("type").orElse("");
			if (type.compareTo(previous) <= 0) return "the heightmap rows are not sorted by type";
			previous = type;
			if (!(row.get("data") instanceof LongArrayTag)) return "a heightmap row carries no packed data";
		}
		return null;
	}

	private static CompoundTag extraOf(ServerLevel level, ChunkPos position) {
		return GameTestCapture.rootAt(level, position).getCompound("extra").orElseThrow();
	}
}
