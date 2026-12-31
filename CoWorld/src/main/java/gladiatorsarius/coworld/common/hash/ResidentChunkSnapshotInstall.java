package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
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
		long started = System.nanoTime();
		AdapterLog.logRestoreStart(dimension, captureTick);
		var input = SnapshotAdapter.decodeRoot(wantedBytes, limits, dimension, pos);
		var nativeEntities = List.copyOf(entities);
		if (captureTick < 0) throw new IllegalArgumentException("negative capture tick");
		long tick = captureTick;
		var beforeBytes = ChunkSnapshotCapture.captureAtTickTail(level, target, tick, nativeEntities, partitions);
		if (target.getBlockState(slot) != expected.oldState()) throw new IllegalArgumentException("resident snapshot old state mismatch");
		if (!Arrays.equals(beforeBytes, wantedBytes)) {
			var before = SnapshotAdapter.decodeRoot(beforeBytes, limits, dimension, pos);
			var incomingBlocks = input.getList("blocks")
				.orElseThrow(() -> new IllegalArgumentException("the snapshot carries no block list"));
			var nativeBlocks = before.getList("blocks")
				.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
			var only = SnapshotSlotDiff.between(level, pos, nativeBlocks, incomingBlocks).only().orElse(null);
			if (only == null || !only.slot().equals(slot)) {
				throw new IllegalArgumentException("resident snapshot block inventory mismatch");
			}
			// The selected slot is the one difference the install may write; every other field has to arrive as the
			// source has it, so the native blocks are replaced wholesale and the whole root is compared again.
			before.put("blocks", incomingBlocks);
			if (!Arrays.equals(encode(before), wantedBytes)) {
				// Which sections still differ, because "outside the selected slot" alone says nothing about the field a
				// destination has to be able to reproduce: a snapshot that refuses every install of one unit leaves the
				// chain waiting for a readiness that cannot come, and the name of the field is the whole diagnosis.
				throw new IllegalArgumentException("resident snapshot differs outside the selected slot: "
					+ differingKeys(before, input));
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
		AdapterLog.logRestoreEnd(dimension, captureTick, AdapterLog.countsOf(input),
			(System.nanoTime() - started) / 1_000L);
		if (!session.noteInstalled(scope, sourceBoundary)) {
			throw new IllegalStateException("resident snapshot session changed during install; keep the destination paused");
		}
	}

	/** Every top-level section these two captures disagree about, in name order. */
	private static String differingKeys(CompoundTag resident, CompoundTag incoming) {
		var keys = new java.util.TreeSet<String>();
		for (String key : resident.keySet()) {
			if (!java.util.Objects.equals(resident.get(key), incoming.get(key))) keys.add(key);
		}
		for (String key : incoming.keySet()) {
			if (!resident.contains(key)) keys.add(key);
		}
		return keys.isEmpty() ? "none" : String.join(",", keys);
	}

	private static byte[] encode(CompoundTag root) {
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}
}
