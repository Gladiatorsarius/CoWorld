package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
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
		replaceAtPausedTickTail(level, target, Map.of(Objects.requireNonNull(selected, "selected").immutable(),
			Objects.requireNonNull(expectedOld, "expectedOld")), batch, verifyBeforeDirty);
	}

	/**
	 * Replaces every slot of one tick's change set in one paused-tail step: each cell must still hold the state the
	 * caller says it replaced, every other cell of the chunk must already equal the staged capture, and a failure
	 * anywhere puts every replaced cell back before it is reported. A redstone tick moves many slots of one chunk at
	 * once, and a chunk that installed only part of that set would hold a state no producer ever produced, so the set
	 * is all-or-nothing rather than a loop of independent single-slot restores.
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target,
			Map<BlockPos, BlockState> expectedOld, SnapshotEnvelopeBatch batch) {
		replaceAtPausedTickTail(level, target, expectedOld, batch, () -> {});
	}

	/**
	 * The same, with a read-only verifier that runs inside the rollback scope, after every slot is written and before
	 * the chunk is marked dirty: a verifier that throws rolls the whole set back, which is what the full-root install
	 * needs for its own post-write checks and what a test uses to force a failure after the writes.
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, Map<BlockPos, BlockState> expectedOld,
			SnapshotEnvelopeBatch batch, Runnable verifyBeforeDirty) {
		Objects.requireNonNull(expectedOld, "expectedOld");
		Objects.requireNonNull(batch, "batch");
		Objects.requireNonNull(verifyBeforeDirty, "verifyBeforeDirty");
		if (expectedOld.isEmpty() || expectedOld.size() > ResidentChangeRecord.MAX_SLOTS) {
			throw new IllegalArgumentException("native block restore requires 1.." + ResidentChangeRecord.MAX_SLOTS
				+ " slots");
		}
		var positions = new ArrayList<BlockPos>(expectedOld.size());
		for (var entry : expectedOld.entrySet()) {
			positions.add(Objects.requireNonNull(entry.getKey(), "position").immutable());
			Objects.requireNonNull(entry.getValue(), "expected old state");
		}
		var chunk = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| target.getClass() != LevelChunk.class || level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused block boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(chunk))) {
			throw new IllegalArgumentException("native block restore requires the exact singleton unit");
		}
		if (batch.blockRowsTick(chunk) != level.getGameTime()) throw new IllegalArgumentException("native block restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		var seen = new HashSet<Long>();
		for (var pos : positions) {
			int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
			if (!BlockEventCapture.inChunk(pos, chunk.x(), chunk.z()) || target.isOutsideBuildHeight(pos)
				|| x == 0 || x == 15 || z == 0 || z == 15) {
				throw new IllegalArgumentException("native block restore requires interior positions in the exact singleton unit");
			}
			if (!seen.add((long) target.getSectionIndex(pos.getY()) << 20 | (long) BlockSectionFormat.cellIndex(x, y, z))) {
				throw new IllegalArgumentException("native block restore names one cell twice");
			}
			if (target.getBlockState(pos) != expectedOld.get(pos)) {
				throw new IllegalArgumentException("native block restore old state mismatch");
			}
			if (target.getBlockEntities().containsKey(pos) || target.getBlockEntityNbt(pos) != null) {
				throw new IllegalArgumentException("native block restore selected slot has a live or packed block entity");
			}
		}
		var staged = batch.stageBlockPalettesLive(chunk, positions, target);
		var live = target.getSections().clone();
		var expectedNew = new HashMap<BlockPos, BlockState>();
		var sectionIndex = new HashMap<BlockPos, Integer>();
		for (var pos : positions) {
			int si = target.getSectionIndex(pos.getY());
			var expected = staged.get(si).get(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
			if (live[si].getClass() != LevelChunkSection.class
				|| !supported(level, pos, expectedOld.get(pos), expected)) {
				throw new UnsupportedBlockPairException("native block restore unsupported block pair");
			}
			expectedNew.put(pos, expected);
			sectionIndex.put(pos, si);
		}
		if (!matches(target, live, staged, expectedOld)) {
			throw new IllegalArgumentException("native block restore found other block differences");
		}
		try {
			for (var pos : positions) {
				int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
				var section = live[sectionIndex.get(pos)];
				if (section.setBlockState(x, y, z, expectedNew.get(pos)) != expectedOld.get(pos)
					|| target.getBlockState(pos) != expectedNew.get(pos)) {
					throw new IllegalStateException("native installed block state differs");
				}
			}
			if (!matches(target, live, staged, expectedNew)) {
				throw new IllegalStateException("native installed block state differs");
			}
			verifyBeforeDirty.run();
			target.markUnsaved();
		} catch (RuntimeException failure) {
			try {
				for (var pos : positions) {
					int si = sectionIndex.get(pos);
					int x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
					if (target.getSection(si) != live[si]) {
						throw new IllegalStateException("native block section changed during rollback");
					}
					if (live[si].getBlockState(x, y, z) != expectedOld.get(pos)) {
						live[si].setBlockState(x, y, z, expectedOld.get(pos));
					}
					if (target.getBlockState(pos) != expectedOld.get(pos)) {
						throw new IllegalStateException("native block restore rollback state differs");
					}
				}
				if (!matches(target, live, staged, expectedOld)) {
					throw new IllegalStateException("native block restore rollback state differs");
				}
			} catch (RuntimeException rollback) {
				if (failure != rollback) failure.addSuppressed(rollback);
				throw new IllegalStateException("native block restore rollback failed; keep the destination paused", failure);
			}
			throw new IllegalStateException("native block replacement failed and was rolled back", failure);
		}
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

	private static boolean matches(LevelChunk target, LevelChunkSection[] live,
			List<PalettedContainer<BlockState>> staged, Map<BlockPos, BlockState> replaced) {
		if (target.getSections().length != live.length || live.length != staged.size()) return false;
		// One lookup per cell rather than a scan of the replaced set, so a full tick's change set stays a cheap check.
		var byCell = new HashMap<Long, BlockState>(replaced.size() * 2);
		for (var entry : replaced.entrySet()) {
			var pos = entry.getKey();
			byCell.put((long) target.getSectionIndex(pos.getY()) << 20
				| BlockSectionFormat.cellIndex(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15), entry.getValue());
		}
		for (int i = 0; i < live.length; i++) {
			var section = target.getSection(i);
			if (section != live[i]) return false;
			var palette = staged.get(i);
			for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
				var expected = palette.get(x, y, z);
				var replacedState = byCell.get((long) i << 20 | BlockSectionFormat.cellIndex(x, y, z));
				if (replacedState != null) expected = replacedState;
				if (section.getBlockState(x, y, z) != expected) return false;
			}
		}
		return true;
	}
}
