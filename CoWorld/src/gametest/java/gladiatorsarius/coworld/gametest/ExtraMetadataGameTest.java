package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkHeightmapRestore;
import gladiatorsarius.coworld.common.hash.ChunkLightRestore;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The {@code extra} metadata a live chunk carries: status, inhabited time, light flag, biomes, light and heightmaps.
 *
 * <p>adapter.md fixes the shape and the order of every one of these lists, and the light read goes through the native
 * publication gate rather than the queue-aware getter. A unit test cannot reach any of it: the values come from a
 * generated chunk, a real light engine and a real heightmap set, and the capture refuses while the level is handling a
 * tick.
 */
public final class ExtraMetadataGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);

	@GameTest
	public void extraCarriesTheLiveChunkMetadata(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				result.set(problem(extraOf(helper.getLevel(),
					new ChunkPos(target.getX() >> 4, target.getZ() >> 4))));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "extra metadata: " + result.get());
			helper.succeed();
		});
	}

	@GameTest
	public void stagedMetadataComesFromTheCapturedRoot(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var extra = extraOf(level, new ChunkPos(target.getX() >> 4, target.getZ() >> 4));
				ListTag heightmaps = extra.getList("heightmaps").orElseThrow();
				List<ChunkHeightmapRestore.Layer> stagedMaps = ChunkHeightmapRestore.stage(heightmaps, level);
				if (stagedMaps.size() != heightmaps.size()) {
					result.set("the heightmap stage kept " + stagedMaps.size() + " of " + heightmaps.size()
						+ " maps");
					return;
				}
				ListTag light = extra.getList("light").orElseThrow();
				List<ChunkLightRestore.Layer> stagedLight = ChunkLightRestore.stage(light, level.getLightEngine());
				result.set(stagedLight.size() == light.size() ? "ok" : "the light stage kept " + stagedLight.size()
					+ " of " + light.size() + " layers");
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "extra staging: " + result.get());
			helper.succeed();
		});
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
		byte[] bytes = capture(level, position);
		var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
		return root.getCompound("extra").orElseThrow();
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
