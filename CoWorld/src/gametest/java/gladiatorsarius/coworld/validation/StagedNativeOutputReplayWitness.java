package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaBinding;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.Change;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.SlotState;
import gladiatorsarius.coworld.common.hash.ResidentChunkSnapshotInstall;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Attempt;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Baseline;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Changed;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.Output;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceOutputStaging;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import gladiatorsarius.coworld.common.sync.ChunkCatchUpSession;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver;
import gladiatorsarius.coworld.common.sync.ChunkDeltaReceiver.Receipt;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Disposable dedicated-server evidence, never part of the production source set. */
public final class StagedNativeOutputReplayWitness implements ModInitializer {
	private static final String PREFIX = "COWORLD_STAGED_NATIVE_OUTPUT_REPLAY ";
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 64, 1_500_000);
	private static final BlockState STONE = Blocks.STONE.defaultBlockState();
	private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
	private static Fixture fixture;

	@Override
	public void onInitialize() {
		ServerTickEvents.START_LEVEL_TICK.register(level -> {
			if (fixture != null && fixture.level == level) fixture.setup();
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (fixture != null && fixture.level == level) fixture.tail();
		});
	}

	@GameTest(maxTicks = 160, required = true)
	public void consumesOnlyAcceptedStagedChangeThenReplaysExactNativeReceipt(GameTestHelper test) {
		require(fixture == null, "fixture already active");
		fixture = new Fixture(test);
	}

	private static final class Fixture {
		final GameTestHelper test;
		final ServerLevel level;
		final BlockPos marker;
		final RngCapture.Partitions partitions = new RngCapture.Partitions();
		LevelChunk chunk;
		BlockPos slot;
		Stream aligned;
		Stream refused;
		Stream throwing;
		byte[] previous;
		int settled;
		long baselineTick = -1;

		Fixture(GameTestHelper test) {
			this.test = test;
			level = test.getLevel();
			marker = test.absolutePos(new BlockPos(3, 2, 3));
		}

		void setup() {
			if (chunk != null) return;
			require(level.getServer().getPlayerList().getPlayers().isEmpty(), "fixture server has a player");
			// The harness chunk contains its own structure/command blocks. Never alter it or reuse its state.
			var outsideHarness = new BlockPos(marker.getX() + 128, 37, marker.getZ());
			chunk = level.getChunkAt(outsideHarness);
			require(Math.abs(chunk.getPos().x() - (marker.getX() >> 4)) >= 8, "fixture touches the GameTest harness");
			var pos = chunk.getPos();
			level.setChunkForced(pos.x(), pos.z(), true);
			slot = new BlockPos(pos.getMinBlockX() + 7, 37, pos.getMinBlockZ() + 9);
			require(level.setBlock(slot, STONE, Block.UPDATE_CLIENTS), "fixture could not place stone");
			partitions.install(pos, new RngCapture.PartitionState(
				new RngCapture.State(RngCapture.State.LEGACY, 41, false, 0.0), -17));
		}

		boolean isolatedTail() {
			var pos = chunk.getPos();
			if (!level.getServer().isSameThread() || level.isHandlingTick() || chunk.getClass() != LevelChunk.class
				|| chunk.getLevel() != level || level.getChunkSource().getChunkNow(pos.x(), pos.z()) != chunk
				|| !level.getServer().getPlayerList().getPlayers().isEmpty() || !chunk.isLightCorrect()) return false;
			for (var entity : level.getAllEntities()) {
				var entityPos = entity.chunkPosition();
				if (Math.abs(entityPos.x() - pos.x()) <= 1 && Math.abs(entityPos.z() - pos.z()) <= 1) return false;
			}
			for (var direction : Direction.values()) {
				if (!chunk.getBlockState(slot.relative(direction)).isAir()) return false;
			}
			return true;
		}

		void tail() {
			if (chunk == null) return;
			long now = level.getGameTime();
			if (baselineTick < 0) {
				byte[] snapshot;
				try {
					if (!isolatedTail()) {
						previous = null;
						settled = 0;
						return;
					}
					snapshot = capture(now);
				} catch (IllegalStateException | IllegalArgumentException unsettled) {
					previous = null;
					settled = 0;
					return;
				}
				settled = previous != null && sameExceptCounter(previous, snapshot) ? settled + 1 : 0;
				previous = snapshot;
				if (settled < 3) return;
				baselineTick = now;
				aligned = new Stream(now, snapshot, FinalGuard.ACCEPT);
				refused = new Stream(now, snapshot, FinalGuard.REFUSE);
				throwing = new Stream(now, snapshot, FinalGuard.THROW);
				System.out.println(PREFIX + "isolated_native_baseline tick=" + now + " stable_intervals=" + settled
					+ " counter=" + counter(snapshot) + " sha256=" + digest(snapshot));
				return;
			}

			require(now == baselineTick + 1, "not the next actual completed level tick");
			byte[] old = capture(now);
			require(sameExceptCounter(previous, old), "pre-source root drifted outside the counter");
			// No intervening world tick, player, save, neighbor notification, queue dispatch or production hold.
			// Only this callback touches the resident fixture slot. Native capture also checks queue/light consistency.
			swap(STONE, ANDESITE);
			byte[] source = capture(now);
			refused.driveChange(now, old, source);
			refused.assertSuppressed();
			unchanged(now, source, ANDESITE);
			System.out.println(PREFIX + "post_staging_refusal final_guard_reads=3 consumer_calls=0 receiver_unchanged=true root_unchanged=true");

			try {
				throwing.driveChange(now, old, source);
				throw new AssertionError("post-staging exception was swallowed");
			} catch (IllegalStateException failure) {
				require(failure == throwing.sentinel, "wrong post-staging exception");
			}
			throwing.assertSuppressed();
			unchanged(now, source, ANDESITE);
			System.out.println(PREFIX + "post_staging_throw final_guard_reads=3 consumer_calls=0 receiver_unchanged=true root_unchanged=true");

			aligned.driveChange(now, old, source);
			require(aligned.guardReads == 3 && aligned.consumerCalls == 1, "accepted change not consumed exactly once");
			aligned.close();
			refused.close();
			throwing.close();
			var pos = chunk.getPos();
			level.setChunkForced(pos.x(), pos.z(), false);
			fixture = null;
			test.succeed();
			System.out.println(PREFIX + "all assertions passed");
		}

		private byte[] capture(long tick) {
			require(isolatedTail(), "target is not isolated at its actual completed tail");
			byte[] snapshot = ChunkSnapshotCapture.captureAtTickTail(level, chunk, tick, List.of(), partitions);
			var root = CanonicalReader.decodeRoot(snapshot, LIMITS);
			for (String key : List.of("entities", "block_entities", "block_ticks", "fluid_ticks")) {
				require(root.getList(key).orElseThrow().isEmpty(), "fixture contains " + key);
			}
			require(root.getCompound("extra").orElseThrow().getList("block_events").orElseThrow().isEmpty(),
				"fixture contains target block events");
			return snapshot;
		}

		private void swap(BlockState old, BlockState next) {
			require(isolatedTail(), "unsafe fixture slot setup");
			var section = chunk.getSection(chunk.getSectionIndex(slot.getY()));
			require(chunk.getBlockState(slot) == old && section.setBlockState(slot.getX() & 15,
				slot.getY() & 15, slot.getZ() & 15, next) == old && chunk.getBlockState(slot) == next,
				"fixture slot transition did not match");
		}

		private void unchanged(long tick, byte[] expected, BlockState state) {
			require(chunk.getBlockState(slot) == state && Arrays.equals(capture(tick), expected),
				"complete native bytes or exact slot differ");
		}

		private final class Stream {
			final ResidentChunkSourceOutputStaging staging = new ResidentChunkSourceOutputStaging(level, LIMITS);
			final ChunkCatchUpSession session = new ChunkCatchUpSession(UUID.randomUUID());
			final Attempt attempt;
			final ResidentChunkDeltaBinding binding;
			final ChunkCatchUp.Scope scope = new ChunkCatchUp.Scope(UUID.randomUUID(),
				level.dimension().identifier(), chunk.getPos(), 3);
			final ChunkCatchUp.Boundary first;
			final FinalGuard finalGuard;
			final IllegalStateException sentinel = new IllegalStateException("fixture final guard threw after staging");
			boolean changedTail;
			int guardReads;
			int consumerCalls;

			Stream(long now, byte[] nativeBytes, FinalGuard finalGuard) {
				this.finalGuard = finalGuard;
				first = new ChunkCatchUp.Boundary(now, 7);
				attempt = staging.begin(chunk, scope, slot, first, partitions, this::current);
				Output output = staging.onTail(attempt, List.of()).orElseThrow();
				if (!(output instanceof Baseline baseline)) throw new AssertionError("staging did not return a baseline");
				require(baseline.scope().equals(scope) && baseline.boundary().equals(first)
					&& Arrays.equals(baseline.canonicalBytes(), nativeBytes), "staged baseline does not match native bytes");
				var expected = new ResidentChunkSnapshotInstall.ExpectedBaseline(session.attempt(), scope, first, slot, STONE);
				ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected, scope.generation(),
					baseline.boundary(), baseline.canonicalBytes(), LIMITS, List.of(), partitions);
				require(session.installed().orElseThrow().equals(first) && receiver().applied().equals(first),
					"native exact baseline not published");
				binding = new ResidentChunkDeltaBinding(session);
			}

			boolean current() {
				if (!isolatedTail()) return false;
				if (!changedTail) return true;
				// Exact pinned driver/track: two reads bracket native capture, the third follows real Stage.accept.
				if (++guardReads != 3) return true;
				if (finalGuard == FinalGuard.THROW) throw sentinel;
				return finalGuard == FinalGuard.ACCEPT;
			}

			void driveChange(long now, byte[] preSource, byte[] source) {
				changedTail = true;
				staging.onTail(attempt, List.of()).ifPresent(output -> consume(now, preSource, source, output));
			}

			void assertSuppressed() {
				require(guardReads == 3 && consumerCalls == 0 && receiver().applied().equals(first)
					&& receiver().pending().isEmpty() && receiver().retainedRecords() == 0
					&& receiver().stalled().isEmpty() && binding.pendingReceipt(session.attempt()).isEmpty(),
					"provisional change escaped or did not reach the final guard");
				require(staging.onTail(attempt, List.of()).isEmpty() && guardReads == 3,
					"rejected attempt was not retired");
			}

			void consume(long now, byte[] preSource, byte[] source, Output output) {
				++consumerCalls;
				require(consumerCalls == 1 && finalGuard == FinalGuard.ACCEPT, "suppressed or duplicate output reached consumer");
				if (!(output instanceof Changed changed)) throw new AssertionError("staging did not return a supported change");
				Change change = changed.change();
				var result = new ChunkCatchUp.Boundary(now, 8);
				require(change.metadata().equals(new ChunkCatchUp.Delta(scope, 7, result))
					&& change.selected().equals(slot) && change.from() == SlotState.STONE && change.to() == SlotState.ANDESITE
					&& change.fullResultSha256().equals(digest(source)), "wrong staged change metadata, slot or digest");

				// Restore only the throwaway fixture slot; no world advancement or counter mutation is permitted here.
				swap(ANDESITE, STONE);
				byte[] destination = capture(now);
				require(Arrays.equals(preSource, destination) && counter(source) == counter(destination)
					&& level.getGameTime() == result.completedTick() && receiver().applied().equals(first)
					&& receiver().pending().isEmpty() && binding.pendingReceipt(session.attempt()).isEmpty(),
					"observed resident root, counter or replay boundary did not align");
				System.out.println(PREFIX + "aligned_before_replay tick=" + now + " source_counter=" + counter(source)
					+ " destination_counter=" + counter(destination) + " destination_sha256=" + digest(destination));

				var accepted = binding.offer(session.attempt(), change, 128); // fixture accounting only, no wire
				require(accepted.kind() == ChunkDeltaReceiver.Kind.READY, "exact staged change was not admitted");
				Receipt receipt = accepted.receipt();
				require(receiver().applied().equals(first) && receiver().pending().orElseThrow().receipt() == receipt
					&& binding.pendingReceipt(session.attempt()).orElseThrow() == receipt,
					"exact receipt changed identity or was acknowledged before native application");
				unchanged(now, destination, STONE);
				binding.applyNextAtPausedTickTail(level, chunk, session.attempt(), receipt, LIMITS, List.of(), partitions);
				require(receiver().applied().equals(result) && receiver().pending().isEmpty()
					&& binding.pendingReceipt(session.attempt()).isEmpty(), "exact receipt was not acknowledged after application");
				unchanged(now, source, ANDESITE);
				System.out.println(PREFIX + "aligned_applied consumer_calls=1 exact_bytes=true slot=andesite bytes=" + source.length
					+ " sha256=" + digest(source) + " acknowledged=" + receiver().applied());
			}

			ChunkDeltaReceiver receiver() { return session.receiver().orElseThrow(); }

			void close() {
				staging.retire(attempt);
				binding.retire();
				session.retire();
			}
		}
	}

	private enum FinalGuard { ACCEPT, REFUSE, THROW }

	private static long counter(byte[] bytes) {
		return CanonicalReader.decodeRoot(bytes, LIMITS).getCompound("extra").orElseThrow()
			.getLong("sub_tick_count").orElseThrow();
	}

	private static String digest(byte[] bytes) {
		return CanonicalChunkHasher.hex(CanonicalChunkHasher.hash(bytes));
	}

	private static boolean sameExceptCounter(byte[] before, byte[] after) {
		var left = CanonicalReader.decodeRoot(before, LIMITS);
		left.getCompound("extra").orElseThrow().putLong("sub_tick_count", counter(after));
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(left, writer);
		return Arrays.equals(writer.end().toByteArray(), after);
	}

	private static void require(boolean condition, String detail) {
		if (!condition) throw new AssertionError(detail);
	}
}
