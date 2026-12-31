package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.sync.AdmittedDelta;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Arrays;
import java.util.LinkedHashMap;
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

	/** One plain-slot change the replay performs: the position, the state it held and the state it now holds. */
	public record Slot(BlockPos position, SlotState from, SlotState to) {
		public Slot {
			position = Objects.requireNonNull(position, "position").immutable();
			Objects.requireNonNull(from, "from");
			Objects.requireNonNull(to, "to");
			if (from == to) throw new IllegalArgumentException("a slot change names two different states");
		}
	}

	/** Internal replay input, not a wire format or an authority check. */
	public record Change(ChunkCatchUp.Delta metadata, List<Slot> slots, String fullResultSha256) {
		public Change {
			Objects.requireNonNull(metadata);
			Objects.requireNonNull(slots, "slots");
			slots = List.copyOf(slots);
			if (slots.isEmpty() || slots.size() > ResidentChangeRecord.MAX_SLOTS) {
				throw new IllegalArgumentException("invalid resident delta change slot count");
			}
			var positions = new java.util.HashSet<BlockPos>();
			for (Slot slot : slots) {
				Objects.requireNonNull(slot, "slot");
				if (!positions.add(slot.position())) {
					throw new IllegalArgumentException("resident delta change names one position twice");
				}
			}
			if (!CANONICAL_SHA256.matcher(Objects.requireNonNull(fullResultSha256)).matches()) {
				throw new IllegalArgumentException("invalid resident delta change or result digest");
			}
		}

		/** The one change a single-slot replay carries. */
		public Change(ChunkCatchUp.Delta metadata, BlockPos selected, SlotState from, SlotState to,
				String fullResultSha256) {
			this(metadata, List.of(new Slot(selected, from, to)), fullResultSha256);
		}

		/** The position of a change that carries exactly one slot. */
		public BlockPos selected() {
			return onlySlot().position();
		}

		/** The state the slot of a single-slot change held. */
		public SlotState from() {
			return onlySlot().from();
		}

		/** The state the slot of a single-slot change now holds. */
		public SlotState to() {
			return onlySlot().to();
		}

		private Slot onlySlot() {
			if (slots.size() != 1) {
				throw new IllegalStateException("change carries " + slots.size() + " slots, not one");
			}
			return slots.get(0);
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
	public static void applyNextAtPausedTickTailLive(ServerLevel level, LevelChunk target, ChunkCatchUpSession session,
			UUID expectedAttempt, ChunkDeltaReceiver.Receipt receipt, Change change, CanonicalReader.Limits limits,
			List<? extends Entity> entities, RngCapture.Partitions partitions) {
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getClass() != LevelChunk.class) {
			throw new IllegalStateException("resident delta requires the paused native level tail");
		}
		var pos = target.getPos();
		var dimension = level.dimension().identifier();
		var slots = change.slots();
		var delta = change.metadata();
		long tick = delta.result().completedTick();
		if (!session.attempt().equals(expectedAttempt) || !delta.scope().dimension().equals(dimension)
			|| !delta.scope().position().equals(pos) || target.getLevel() != level || level.getGameTime() != tick
			|| level.getChunkSource().getChunkNow(pos.x(), pos.z()) != target) {
			throw new IllegalArgumentException("resident delta attempt, scope or native tick mismatch");
		}
		for (var slot : slots) {
			if (!BlockEventCapture.inChunk(slot.position(), pos.x(), pos.z())
				|| target.isOutsideBuildHeight(slot.position())) {
				throw new IllegalArgumentException("resident delta slot is not one this chunk may carry");
			}
		}
		var receiver = session.receiver().orElseThrow(() -> new IllegalStateException("resident delta receiver not installed"));
		var pending = receiver.pending().orElseThrow(() -> new IllegalArgumentException("resident delta is not pending"));
		if (pending.receipt() != receipt || !pending.delta().equals(delta)) {
			throw new IllegalArgumentException("resident delta does not match the current admission");
		}
		var nativeEntities = List.copyOf(entities);
		var binding = AdmittedDelta.bind(receiver, receipt);
		if (!binding.apply(() -> {
			var before = new LinkedHashMap<BlockPos, BlockState>();
			for (var slot : slots) {
				var expected = slot.from().nativeState();
				if (target.getBlockState(slot.position()) != expected) {
					throw new IllegalArgumentException("resident delta old state mismatch");
				}
				before.put(slot.position(), expected);
			}
			// Light-less on both ends: the producer's capture carries no light section, and this one may not read it
			// either - the substitution it proves is light-neutral, so the light is neither transferred nor compared.
			var captured = ChunkSnapshotCapture.captureAtTickTailWithoutPublishedLight(level, target, tick,
				nativeEntities, partitions);
			var desired = SnapshotAdapter.decodeRootWithoutPublishedLight(captured, limits, dimension, pos);
			var blocks = desired.getList("blocks")
				.orElseThrow(() -> new IllegalArgumentException("the chunk capture carries no block list"));
			// Every slot of the record is replaced in the staged root before the digest is checked, because the
			// producer's digest covers the chunk with the whole change set applied, not one slot at a time.
			for (var slot : slots) {
				var position = slot.position();
				BlockSectionFormat.setState(blocks, position.getY() & ~(BlockSectionFormat.SECTION_HEIGHT - 1),
					BlockSectionFormat.cellIndex(position.getX() & 15, position.getY() & 15, position.getZ() & 15),
					slot.to().id(), new CompoundTag());
			}
			var writer = new CanonicalWriter().rootCompound();
			CanonicalNbt.putAll(desired, writer);
			var proposed = writer.end().toByteArray();
			if (!matches(proposed, change.fullResultSha256())) {
				throw new IllegalArgumentException("resident delta complete result differs before write");
			}
			var unit = new TransferUnit(dimension, Set.of(pos));
			var envelope = new SnapshotEnvelopeBatch.Envelope(pos, tick, delta.result().version(), delta.scope().generation(), desired);
			var batch = SnapshotEnvelopeBatch.stageWithoutPublishedLight(unit, List.of(envelope));
			ResidentChunkBlockRestore.replaceAtPausedTickTail(level, target, before, batch, () -> {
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
