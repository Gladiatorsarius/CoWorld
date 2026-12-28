package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Installs an exact baseline onto an equivalent paused resident chunk, then publishes its catch-up receiver. */
public final class ResidentChunkSnapshotInstall {
	private ResidentChunkSnapshotInstall() {}

	/** The active attempt, independently authorized snapshot boundary and expected old slot; not supplied by the producer. */
	public record ExpectedBaseline(UUID attempt, ChunkCatchUp.Scope scope, ChunkCatchUp.Boundary boundary,
			BlockPos selected, BlockState oldState) {
		public ExpectedBaseline {
			Objects.requireNonNull(attempt);
			Objects.requireNonNull(scope);
			Objects.requireNonNull(boundary);
			selected = Objects.requireNonNull(selected).immutable();
			Objects.requireNonNull(oldState);
		}
	}

	/**
	 * The caller owns the real completed tail, active attempt, exclusive destination pause, bounded stable source
	 * bytes and current producer authority. It independently supplies the full eligible native entity/RNG inputs,
	 * bounds the native capture inputs, and excludes relevant border, neighbor, queued, light and save effects
	 * throughout recapture and installation.
	 * This first-install slice allows an exact existing root or one supported slot replacement. No replacement
	 * attempt, ownership change, delta application, client notification or general snapshot installation occurs here.
	 * If the write path fails, keep the destination paused until the caller has verified it or recovered it.
	 *
	 * <p>{@code captureTick} is the destination level's own completed tick, which every native capture and restore
	 * reads the level at; {@code sourceBoundary} is the boundary the source stated and the catch-up session records.
	 * They are two clocks, and the canonical bytes carry neither.
	 */
	public static void installFirstAtPausedTickTail(ServerLevel level, LevelChunk target, ChunkCatchUpSession session,
			ExpectedBaseline expected, long sourceGeneration, ChunkCatchUp.Boundary sourceBoundary, long captureTick,
			byte[] sourceBytes, CanonicalReader.Limits limits, List<? extends Entity> entities,
			RngCapture.Partitions partitions) {
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getClass() != LevelChunk.class) {
			throw new IllegalStateException("resident snapshot requires the paused native level tail");
		}
		var pos = target.getPos();
		var dimension = level.dimension().identifier();
		var scope = expected.scope();
		var slot = expected.selected();
		if (session.state() != ChunkCatchUpSession.State.AWAITING_SNAPSHOT || !session.attempt().equals(expected.attempt())
			|| !scope.dimension().equals(dimension) || !scope.position().equals(pos)
			|| scope.generation() != sourceGeneration || !expected.boundary().equals(sourceBoundary)) {
			throw new IllegalArgumentException("resident snapshot baseline or attempt mismatch");
		}
		if (!BlockEventCapture.inChunk(slot, pos.x(), pos.z()) || target.isOutsideBuildHeight(slot)) {
			throw new IllegalArgumentException("resident snapshot slot is outside the destination");
		}
		if (sourceBytes.length == 0 || sourceBytes.length > limits.bytes()) {
			throw new IllegalArgumentException("resident snapshot length exceeds decode bounds");
		}
		var wantedBytes = sourceBytes.clone();
		var input = SnapshotAdapter.decodeRoot(wantedBytes, limits, dimension, pos);
		var nativeEntities = List.copyOf(entities);
		if (captureTick < 0) throw new IllegalArgumentException("negative capture tick");
		long tick = captureTick;
		var beforeBytes = ChunkSnapshotCapture.captureAtTickTail(level, target, tick, nativeEntities, partitions);
		if (target.getBlockState(slot) != expected.oldState()) throw new IllegalArgumentException("resident snapshot old state mismatch");
		if (!Arrays.equals(beforeBytes, wantedBytes)) {
			var before = SnapshotAdapter.decodeRoot(beforeBytes, limits, dimension, pos);
			int index = blockIndex(target, slot);
			var incomingBlocks = input.getList("blocks").orElseThrow();
			var nativeBlocks = before.getList("blocks").orElseThrow();
			if (incomingBlocks.size() != nativeBlocks.size() || index < 0 || index >= nativeBlocks.size()) {
				throw new IllegalArgumentException("resident snapshot block inventory mismatch");
			}
			nativeBlocks.set(index, incomingBlocks.get(index));
			if (!Arrays.equals(encode(before), wantedBytes)) {
				throw new IllegalArgumentException("resident snapshot differs outside the selected slot");
			}
			var unit = new TransferUnit(dimension, Set.of(pos));
			var envelope = new SnapshotEnvelopeBatch.Envelope(pos, tick, sourceBoundary.version(), sourceGeneration, input);
			var batch = SnapshotEnvelopeBatch.stage(unit, List.of(envelope));
			ResidentChunkBlockRestore.replaceAtPausedTickTail(level, target, slot, expected.oldState(), batch, () -> {
				if (!Arrays.equals(ChunkSnapshotCapture.captureAtTickTail(level, target, tick, nativeEntities, partitions), wantedBytes)) {
					throw new IllegalStateException("resident snapshot did not match after native write");
				}
			});
		}
		if (!session.noteInstalled(scope, sourceBoundary)) {
			throw new IllegalStateException("resident snapshot session changed during install; keep the destination paused");
		}
	}

	/**
	 * The index of a slot in a chunk's flat block list, which is the order the canonical root carries. One place
	 * decides this: the install compares at this index, and a caller that has to find a differing slot asks here
	 * rather than re-deriving the arithmetic.
	 */
	public static int blockIndex(LevelHeightAccessor level, BlockPos slot) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(slot, "slot");
		return (slot.getY() - level.getMinY()) * 256 + (slot.getZ() & 15) * 16 + (slot.getX() & 15);
	}

	/** The slot a block-list index names in this chunk, the inverse of {@link #blockIndex}. */
	public static BlockPos slotOf(LevelHeightAccessor level, ChunkPos chunk, int index) {
		Objects.requireNonNull(level, "level");
		Objects.requireNonNull(chunk, "chunk");
		if (index < 0) throw new IllegalArgumentException("negative block index");
		int within = index % 256;
		return new BlockPos(chunk.getMinBlockX() + within % 16, level.getMinY() + index / 256,
			chunk.getMinBlockZ() + within / 16);
	}

	private static byte[] encode(CompoundTag root) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}
}
