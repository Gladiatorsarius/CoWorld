package gladiatorsarius.coworld.common.hash;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Replaces only the existing native packed heightmaps and the inhabited time of one paused resident chunk. */
public final class ResidentChunkMetadataRestore {
	private ResidentChunkMetadataRestore() {}

	/**
	 * The caller establishes the actual completed tail, current attempt, independent destination pause and exact
	 * terrain agreement before this call. Heightmaps do not prove agreement with the resident blocks. Keep the pause
	 * through any remaining install and on failure. This changes no terrain, light, block entities, or event queues.
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, SnapshotEnvelopeBatch batch) {
		var chunk = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused metadata boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(chunk))) {
			throw new IllegalArgumentException("native chunk metadata restore requires the exact singleton unit");
		}
		var snapshot = batch.copyResidentMetadata(chunk);
		if (snapshot.completedTick() != level.getGameTime()) throw new IllegalArgumentException("native chunk metadata restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		var staged = ChunkHeightmapRestore.stage(snapshot.heightmaps(), target);
		ChunkTerrainRestore.requireFullHeightmaps(staged);
		var live = currentHeightmapsLive(target);
		var types = EnumSet.noneOf(Heightmap.Types.class);
		for (var layer : staged) types.add(layer.type());
		requireSameInventory(types, live.keySet());
		long beforeTime = checkedInhabitedTime(target.getInhabitedTime());
		long afterTime = checkedInhabitedTime(snapshot.inhabitedTime());
		var maps = new ArrayList<MapRows>(staged.size());
		boolean changed = beforeTime != afterTime;
		for (var layer : staged) {
			var before = live.get(layer.type()).getRawData();
			var after = layer.cells().getRaw();
			if (before.length != after.length) throw new IllegalStateException("live native heightmap length mismatch");
			maps.add(new MapRows(layer.type(), before.clone(), after));
			changed |= !Arrays.equals(before, after);
		}
		if (!changed) return;
		try {
			applyLive(target, live, maps, afterTime, false);
			target.markUnsaved();
		} catch (RuntimeException failure) {
			try {
				applyLive(target, live, maps, beforeTime, true);
			} catch (RuntimeException rollback) {
				failure.addSuppressed(rollback);
				throw new IllegalStateException("native chunk metadata rollback failed; keep the destination paused", failure);
			}
			throw new IllegalStateException("native chunk metadata replacement failed and was rolled back", failure);
		}
	}

	static void requireSameInventory(Set<Heightmap.Types> staged, Set<Heightmap.Types> live) {
		if (!staged.equals(live)) throw new IllegalArgumentException("native heightmap inventory differs from the resident chunk");
	}

	static long checkedInhabitedTime(long time) {
		if (time < 0) throw new IllegalArgumentException("negative inhabited time");
		return time;
	}

	private record MapRows(Heightmap.Types type, long[] before, long[] after) {
		long[] words(boolean rollback) {
			return rollback ? before : after;
		}
	}

	private static Map<Heightmap.Types, Heightmap> currentHeightmapsLive(LevelChunk target) {
		var maps = new EnumMap<Heightmap.Types, Heightmap>(Heightmap.Types.class);
		for (var entry : target.getHeightmaps()) maps.put(entry.getKey(), entry.getValue());
		return maps;
	}

	private static boolean sameHeightmapObjects(LevelChunk target, Map<Heightmap.Types, Heightmap> original) {
		var entries = target.getHeightmaps();
		if (entries.size() != original.size()) return false;
		for (var entry : entries) {
			if (original.get(entry.getKey()) != entry.getValue()) return false;
		}
		return true;
	}

	private static void applyLive(LevelChunk target, Map<Heightmap.Types, Heightmap> live, List<MapRows> maps,
			long time, boolean rollback) {
		// The pinned native setter copies exact-length words into each existing map. Refuse rather than trigger priming.
		if (!sameHeightmapObjects(target, live)) throw new IllegalStateException("live native heightmap identities changed");
		for (var map : maps) {
			if (live.get(map.type()).getRawData().length != map.words(rollback).length) {
				throw new IllegalStateException("live native heightmap length changed");
			}
		}
		for (var map : maps) target.setHeightmap(map.type(), map.words(rollback));
		target.setInhabitedTime(time);
		if (!sameHeightmapObjects(target, live) || target.getInhabitedTime() != time) {
			throw new IllegalStateException("installed native heightmap identities or inhabited time differ");
		}
		for (var map : maps) {
			if (!Arrays.equals(live.get(map.type()).getRawData(), map.words(rollback))) {
				throw new IllegalStateException("installed native heightmap words differ");
			}
		}
	}
}
