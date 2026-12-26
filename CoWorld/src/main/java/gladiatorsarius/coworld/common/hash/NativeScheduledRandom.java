package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** One explicitly authorized scheduled block RNG path. Does not authorize a level or chunk tick. */
public final class NativeScheduledRandom {
	public interface Access {
		void coworld$runScheduledRandom(Claim claim);
	}

	private NativeScheduledRandom() {}

	/**
	 * The caller must own this loaded chunk and its RNG store, and be dispatching the exact already-dequeued
	 * scheduled entry with exclusive authority over its native reschedule and level sub-tick order. No normal
	 * level tick, other scheduled callback or chunk ownership grant is implied. Unknown blocks and routes
	 * must stay with the real server. A refusal never falls back to a global draw.
	 */
	public static void dispatch(ServerLevel level, LevelChunk chunk, BlockPos pos, Block type,
			RngCapture.Partitions partitions) {
		if (type != Blocks.FROSTED_ICE) throw new IllegalArgumentException("unsupported scheduled random route");
		if (level.getClass() != ServerLevel.class || !level.getServer().isSameThread() || chunk.getClass() != LevelChunk.class || chunk.getLevel() != level
			|| level.getChunkSource().getChunkNow(chunk.getPos().x(), chunk.getPos().z()) != chunk
			|| chunk.isOutsideBuildHeight(pos) || !(level instanceof Access access)
			|| level.getLightEngine().getClass() != ThreadedLevelLightEngine.class
			|| !(level.getLightEngine() instanceof PublishedLightGate.Access light)) {
			throw new IllegalStateException("no resident native authority for scheduled random");
		}
		if (SnapshotAdapter.load().isEmpty() || !NativeScheduledTickBoundary.hasRegisteredBlockContainer(level, chunk)) {
			throw new IllegalStateException("scheduled random requires the registered native block container");
		}
		var claim = claim(partitions, chunk.getPos(), pos);
		light.coworld$lightPublicationGate().read(() -> {
			var state = chunk.getBlockState(claim.pos());
			long beforeOrder = ExtraCapture.currentSubTickCount(level);
			var ticks = level.getBlockTicks();
			if (!state.is(type) || !canReschedule(beforeOrder) || ticks.hasScheduledTick(claim.pos(), type)) {
				throw new IllegalStateException("scheduled random state or native tick order is unavailable");
			}
			int brightness = level.dimension() == Level.END ? level.getBrightness(LightLayer.BLOCK, claim.pos())
				: level.getMaxLocalRawBrightness(claim.pos());
			if (!noMelt(brightness, state.getValue(FrostedIceBlock.AGE), state.getLightDampening())) {
				throw new IllegalStateException("scheduled random could melt ice and trigger unsupported updates");
			}
			access.coworld$runScheduledRandom(claim);
			if (ExtraCapture.currentSubTickCount(level) != beforeOrder + 1 || !ticks.hasScheduledTick(claim.pos(), type)) {
				throw new IllegalStateException("native scheduled random callback did not reschedule exactly once");
			}
			return null;
		});
	}

	static Claim claim(RngCapture.Partitions partitions, ChunkPos chunk, BlockPos pos) {
		BlockPos slot = pos.immutable();
		int x = slot.getX() & 15;
		int z = slot.getZ() & 15;
		if (ChunkPos.pack(slot) != chunk.pack() || x == 0 || x == 15 || z == 0 || z == 15) {
			throw new IllegalArgumentException("scheduled random requires a chunk interior position");
		}
		return new Claim(slot, partitions.require(chunk).draws());
	}

	static boolean canReschedule(long subTickCount) {
		// Vanilla's single reschedule post-increments the counter; the next snapshot must still accept it.
		return subTickCount >= 0 && subTickCount < Long.MAX_VALUE - 1;
	}

	static boolean noMelt(int brightness, int age, int dampening) {
		return brightness <= 11 - age - dampening;
	}

	public static RandomSource select(Claim claim, BlockPos pos, RandomSource vanilla, BlockState state) {
		if (claim == null) return vanilla;
		if (!state.is(Blocks.FROSTED_ICE)) throw new IllegalStateException("unsupported native scheduled random callback");
		return claim.take(pos);
	}

	public static final class Claim {
		private final BlockPos pos;
		private final RandomSource random;
		private boolean consumed;

		private Claim(BlockPos pos, RandomSource random) {
			this.pos = pos;
			this.random = random;
		}

		public BlockPos pos() { return pos; }
		public boolean consumed() { return consumed; }

		RandomSource take(BlockPos actual) {
			if (consumed || !pos.equals(actual)) throw new IllegalStateException("scheduled random claim mismatch");
			consumed = true;
			return random;
		}
	}
}
