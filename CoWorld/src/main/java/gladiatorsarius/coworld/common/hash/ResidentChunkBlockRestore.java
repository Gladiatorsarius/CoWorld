package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.List;
import java.util.Set;

/** Installs one supported block-state difference without replacing a resident section. */
public final class ResidentChunkBlockRestore {
	private ResidentChunkBlockRestore() {}

	/**
	 * Thrown when the one-slot restore is asked for a block pair it does not handle. The restore currently supports
	 * exactly stone and andesite, so this is a documented limit rather than a failure: a caller can refuse the
	 * snapshot and keep going, where a generic exception would read as a broken install.
	 */
	public static final class UnsupportedBlockPairException extends IllegalArgumentException {
		public UnsupportedBlockPairException(String message) {
			super(message);
		}
	}

	/**
	 * Caller owns the actual completed tail, attempt, exclusive pause and supported vanilla runtime. Keep gameplay,
	 * saves and other readers/writers out until the enclosing operation completes. Caller independently excludes
	 * relevant neighbor, border, light and queued effects, and validates the entire block_entities field and other
	 * snapshot fields. Local X and Z 1-14 excludes directly face-adjacent chunks, not the redstone border band.
	 * This does not notify neighbors or clients, edit scheduled ticks or block events, or change ownership. Dirty
	 * state and vanilla save scheduling are not rolled back if reached. On failed rollback, keep the destination
	 * paused pending recovery; do not resume as though no write occurred.
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, BlockPos selected,
			BlockState expectedOld, SnapshotEnvelopeBatch batch) {
		replaceAtPausedTickTail(level, target, selected, expectedOld, batch, () -> {});
	}

	// The full-root install can add a read-only verifier inside the same rollback scope, before dirty marking.
	static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, BlockPos selected,
			BlockState expectedOld, SnapshotEnvelopeBatch batch, Runnable verifyBeforeDirty) {
		var pos = selected.immutable();
		var chunk = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| target.getClass() != LevelChunk.class || level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused block boundary");
		}
		int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(chunk))
			|| !BlockEventCapture.inChunk(pos, chunk.x(), chunk.z()) || target.isOutsideBuildHeight(pos)
			|| x == 0 || x == 15 || z == 0 || z == 15) {
			throw new IllegalArgumentException("native block restore requires an interior position in the exact singleton unit");
		}
		if (batch.blockRowsTick(chunk) != level.getGameTime()) throw new IllegalArgumentException("native block restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		if (target.getBlockState(pos) != expectedOld) throw new IllegalArgumentException("native block restore old state mismatch");
		if (target.getBlockEntities().containsKey(pos) || target.getBlockEntityNbt(pos) != null) {
			throw new IllegalArgumentException("native block restore selected slot has a live or packed block entity");
		}
		var staged = batch.stageBlockPalettes(chunk, pos, target);
		var live = target.getSections().clone();
		int si = target.getSectionIndex(pos.getY());
		var section = live[si];
		var expectedNew = staged.get(si).get(x, y, z);
		if (section.getClass() != LevelChunkSection.class || !supported(level, pos, expectedOld, expectedNew)) {
			throw new UnsupportedBlockPairException("native block restore unsupported block pair");
		}
		if (!matches(target, live, staged, si, x, y, z, expectedOld)) {
			throw new IllegalArgumentException("native block restore found other block differences");
		}
		try {
			if (section.setBlockState(x, y, z, expectedNew) != expectedOld
				|| target.getBlockState(pos) != expectedNew || !matches(target, live, staged, si, x, y, z, expectedNew)) {
				throw new IllegalStateException("native installed block state differs");
			}
			verifyBeforeDirty.run();
			target.markUnsaved();
		} catch (RuntimeException failure) {
			try {
				if (target.getSection(si) != section) throw new IllegalStateException("native block section changed during rollback");
				if (section.getBlockState(x, y, z) != expectedOld) section.setBlockState(x, y, z, expectedOld);
				if (target.getBlockState(pos) != expectedOld || !matches(target, live, staged, si, x, y, z, expectedOld)) {
					throw new IllegalStateException("native block restore rollback state differs");
				}
			} catch (RuntimeException rollback) {
				if (failure != rollback) failure.addSuppressed(rollback);
				throw new IllegalStateException("native block restore rollback failed; keep the destination paused", failure);
			}
			throw afterRollback(failure);
		}
	}

	/**
	 * What to throw once the write has been rolled back. The destination is exactly its old state again, so a light
	 * publication that refused the verification read is the caller's to retry at a later tail, and it has to see it as
	 * that refusal rather than as a failed replacement: anything else is a failure, and keeps its cause.
	 */
	static RuntimeException afterRollback(RuntimeException failure) {
		if (failure instanceof PublishedLightGate.Busy busy) return busy;
		return new IllegalStateException("native block replacement failed and was rolled back", failure);
	}

	private static boolean supported(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
		var stone = Blocks.STONE.defaultBlockState();
		var andesite = Blocks.ANDESITE.defaultBlockState();
		if (!(before == stone && after == andesite || before == andesite && after == stone)) return false;
		for (var state : List.of(before, after)) {
			if (state.getBlock().getClass() != Block.class || state.isAir() || state.isRandomlyTicking()
				|| !state.getFluidState().isEmpty() || state.hasBlockEntity() || state.isSignalSource()
				|| state.hasAnalogOutputSignal() || state.getBlock().hasDynamicShape() || !state.isSolidRender()
				|| !Block.isShapeFullBlock(state.getOcclusionShape()) || !state.isCollisionShapeFullBlock(level, pos)) return false;
		}
		if (before.getLightEmission() != after.getLightEmission() || before.getLightDampening() != after.getLightDampening()
			|| before.propagatesSkylightDown() != after.propagatesSkylightDown()
			|| before.isLightPermeable() != after.isLightPermeable()
			|| before.useShapeForLightOcclusion() != after.useShapeForLightOcclusion()
			|| before.getMapColor(level, pos) != after.getMapColor(level, pos)
			|| before.instrument() != after.instrument()
			|| before.isRedstoneConductor(level, pos) != after.isRedstoneConductor(level, pos)) return false;
		for (var kind : Heightmap.Types.values()) {
			if (kind.isOpaque().test(before) != kind.isOpaque().test(after)) return false;
		}
		return true;
	}

	private static boolean matches(LevelChunk target, LevelChunkSection[] live, List<PalettedContainer<BlockState>> staged,
			int selectedIndex, int sx, int sy, int sz, BlockState selectedState) {
		if (target.getSections().length != live.length || live.length != staged.size()) return false;
		for (int i = 0; i < live.length; i++) {
			var section = target.getSection(i);
			if (section != live[i]) return false;
			var palette = staged.get(i);
			for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
				var expected = i == selectedIndex && x == sx && y == sy && z == sz ? selectedState : palette.get(x, y, z);
				if (section.getBlockState(x, y, z) != expected) return false;
			}
		}
		return true;
	}
}
