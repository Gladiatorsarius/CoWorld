package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.AdmittedDelta;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Replays one admitted native slot substitution only when it produces the complete expected result. */
public final class ResidentChunkDeltaInstall {
	private static final Pattern CANONICAL_SHA256 = Pattern.compile("[0-9a-f]{64}");

	private ResidentChunkDeltaInstall() {}

	public enum SlotState {
		STONE("minecraft:stone"), ANDESITE("minecraft:andesite");

		private final String id;

		SlotState(String id) {
			this.id = id;
		}

		/** The canonical block id this slot state names. */
		public String id() {
			return id;
		}

		/** The slot state one canonical block id names, or empty when this producer does not support it. */
		public static java.util.Optional<SlotState> byId(String id) {
			for (SlotState state : values()) {
				if (state.id.equals(id)) return java.util.Optional.of(state);
			}
			return java.util.Optional.empty();
		}

		private BlockState nativeState() {
			return switch (this) {
				case STONE -> Blocks.STONE.defaultBlockState();
				case ANDESITE -> Blocks.ANDESITE.defaultBlockState();
			};
		}
	}

	/** Internal replay input, not a wire format or an authority check. */
	public record Change(ChunkCatchUp.Delta metadata, BlockPos selected, SlotState from, SlotState to,
			String fullResultSha256) {
		public Change {
			Objects.requireNonNull(metadata);
			selected = Objects.requireNonNull(selected).immutable();
			Objects.requireNonNull(from);
			Objects.requireNonNull(to);
			if (from == to || !CANONICAL_SHA256.matcher(Objects.requireNonNull(fullResultSha256)).matches()) {
				throw new IllegalArgumentException("invalid resident delta change or result digest");
			}
		}
	}

	/**
	 * Caller verifies and binds this exact change (including the producer's full result digest) to the original
	 * admitted receipt; the receipt alone identifies only metadata. Caller serializes against replacement,
	 * retirement, competing admissions and acknowledgment. Caller owns the current attempt, actual same completed
	 * native tail, exclusive pause, bounded full native entity/RNG inputs, and exclusion of relevant border,
	 * neighbor, queued, light and save effects. Everything other than the selected slot must already match the
	 * producer's complete result at this tick. No claim about network delivery, complete catch-up or ownership.
	 * A failure after claiming is terminal for this receipt; keep the destination paused pending recovery and do
	 * not acknowledge directly or retry this receipt. A refused acknowledgment after a write also needs recovery.
	 */
	public static void applyNextAtPausedTickTail(ServerLevel level, LevelChunk target, ChunkCatchUpSession session,
			UUID expectedAttempt, ChunkDeltaReceiver.Receipt receipt, Change change, CanonicalReader.Limits limits,
			List<? extends Entity> entities, RngCapture.Partitions partitions) {
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getClass() != LevelChunk.class) {
			throw new IllegalStateException("resident delta requires the paused native level tail");
		}
		var pos = target.getPos();
		var dimension = level.dimension().identifier();
		var slot = change.selected();
		var delta = change.metadata();
		long tick = delta.result().completedTick();
		if (!session.attempt().equals(expectedAttempt) || !delta.scope().dimension().equals(dimension)
			|| !delta.scope().position().equals(pos) || !BlockEventCapture.inChunk(slot, pos.x(), pos.z())
			|| target.isOutsideBuildHeight(slot) || target.getLevel() != level || level.getGameTime() != tick
			|| level.getChunkSource().getChunkNow(pos.x(), pos.z()) != target) {
			throw new IllegalArgumentException("resident delta attempt, scope or native tick mismatch");
		}
		var receiver = session.receiver().orElseThrow(() -> new IllegalStateException("resident delta receiver not installed"));
		var pending = receiver.pending().orElseThrow(() -> new IllegalArgumentException("resident delta is not pending"));
		if (pending.receipt() != receipt || !pending.delta().equals(delta)) {
			throw new IllegalArgumentException("resident delta does not match the current admission");
		}
		var nativeEntities = List.copyOf(entities);
		var binding = AdmittedDelta.bind(receiver, receipt);
		if (!binding.apply(() -> {
			var before = change.from().nativeState();
			if (target.getBlockState(slot) != before) throw new IllegalArgumentException("resident delta old state mismatch");
			// The digest the source stated is over the chunk without its published light, which is the form the source
			// captures in: the light read would take the publication gate on a path that installs a delta, and a delta
			// carries one block slot, so light is not part of what it can carry.
			var captured = ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(level, target, tick,
				nativeEntities, partitions);
			var desired = SnapshotAdapter.decodeRoot(captured, limits, dimension, pos);
			int index = (slot.getY() - target.getMinY()) * 256 + (slot.getZ() & 15) * 16 + (slot.getX() & 15);
			desired.getList("blocks").orElseThrow().getCompound(index).orElseThrow().putString("state", change.to().id);
			var writer = new CanonicalWriter().rootCompound();
			CanonicalNbt.putAll(desired, writer);
			var proposed = writer.end().toByteArray();
			if (!matches(proposed, change.fullResultSha256())) {
				throw new IllegalArgumentException("resident delta complete result differs before write");
			}
			var unit = new TransferUnit(dimension, Set.of(pos));
			var envelope = new SnapshotEnvelopeBatch.Envelope(pos, tick, delta.result().version(), delta.scope().generation(), desired);
			var batch = SnapshotEnvelopeBatch.stage(unit, List.of(envelope));
			ResidentChunkBlockRestore.replaceAtPausedTickTail(level, target, slot, before, batch, () -> {
				var installed = ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(level, target, tick,
					nativeEntities, partitions);
				if (!Arrays.equals(installed, proposed)) {
					throw new IllegalStateException("resident delta complete result differs after write");
				}
			});
		}) || !binding.acknowledge()) {
			throw new IllegalStateException("resident delta install not acknowledged; keep the destination paused pending recovery");
		}
	}

	private static boolean matches(byte[] bytes, String expected) {
		return CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(bytes)).equals(expected);
	}
}
