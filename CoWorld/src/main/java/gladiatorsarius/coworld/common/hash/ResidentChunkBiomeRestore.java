package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerRO;

import java.util.ArrayList;
import java.util.Set;

/** Replaces only the native biome quart cells of an independently paused resident singleton. */
public final class ResidentChunkBiomeRestore {
	private ResidentChunkBiomeRestore() {}

	/**
	 * The caller establishes the actual completed tail, current attempt and exclusive destination pause. Keep other
	 * readers and writers out through install and on failure. This does not change blocks, light or queues, and
	 * does not notify clients. A changed section retains its object but may get a new biome palette.
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, SnapshotEnvelopeBatch batch) {
		var pos = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| level.getChunkSource().getChunkNow(pos.x(), pos.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused biome boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(pos))) {
			throw new IllegalArgumentException("native chunk biome restore requires the exact singleton unit");
		}
		var snapshot = batch.copyBiomeRows(pos);
		if (snapshot.completedTick() != level.getGameTime()) throw new IllegalArgumentException("native chunk biome restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		var palettes = ChunkSectionRestore.stageBiomePalettes(snapshot.biomes(), target,
			level.registryAccess().lookupOrThrow(Registries.BIOME));
		var live = target.getSections().clone();
		if (live.length != palettes.size()) throw new IllegalStateException("native biome section inventory mismatch");
		int x = QuartPos.fromBlock(pos.getMinBlockX());
		int z = QuartPos.fromBlock(pos.getMinBlockZ());
		int minY = QuartPos.fromBlock(target.getMinY());
		var changes = new ArrayList<Change>();
		for (int i = 0; i < live.length; i++) {
			var before = live[i].getBiomes();
			var after = palettes.get(i);
			if (!sameCells(before, after)) changes.add(new Change(i, live[i], before, after));
		}
		if (changes.isEmpty()) return;
		int started = 0;
		try {
			for (var change : changes) {
				if (target.getSection(change.index()) != change.section() || change.section().getBiomes() != change.before()) {
					throw new IllegalStateException("native biome destination changed before install");
				}
				started++;
				fill(change.section(), x, minY + 4 * change.index(), z, change.after());
			}
			for (int i = 0; i < live.length; i++) {
				if (target.getSection(i) != live[i] || !sameCells(live[i].getBiomes(), palettes.get(i))) {
					throw new IllegalStateException("installed native biome sections or cells differ");
				}
			}
			target.markUnsaved();
		} catch (RuntimeException failure) {
			if (started == 0) throw failure;
			boolean restored = true;
			for (int i = started - 1; i >= 0; i--) {
				var change = changes.get(i);
				try {
					if (target.getSection(change.index()) != change.section()) throw new IllegalStateException("native biome section changed during rollback");
					if (!sameCells(change.section().getBiomes(), change.before())) {
						fill(change.section(), x, minY + 4 * change.index(), z, change.before());
					}
					if (!sameCells(change.section().getBiomes(), change.before())) throw new IllegalStateException("native biome cells differ after rollback");
				} catch (RuntimeException rollback) {
					if (failure != rollback) failure.addSuppressed(rollback);
					restored = false;
				}
			}
			throw new IllegalStateException(restored ? "native biome replacement failed and was rolled back"
				: "native biome rollback failed; keep the destination paused", failure);
		}
	}

	private record Change(int index, LevelChunkSection section, PalettedContainerRO<Holder<Biome>> before,
			PalettedContainerRO<Holder<Biome>> after) {}

	private static void fill(LevelChunkSection section, int x, int y, int z, PalettedContainerRO<Holder<Biome>> cells) {
		section.fillBiomesFromNoise((quartX, quartY, quartZ) -> cells.get(quartX - x, quartY - y, quartZ - z), x, y, z);
	}

	private static boolean sameCells(PalettedContainerRO<Holder<Biome>> first, PalettedContainerRO<Holder<Biome>> second) {
		for (int i = 0; i < 64; i++) {
			int x = i & 3, y = i >>> 4, z = (i >>> 2) & 3;
			if (first.get(x, y, z) != second.get(x, y, z)) return false;
		}
		return true;
	}
}
