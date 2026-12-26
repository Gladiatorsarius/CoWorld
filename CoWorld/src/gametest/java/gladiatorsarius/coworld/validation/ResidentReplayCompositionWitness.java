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
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.*;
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
public final class ResidentReplayCompositionWitness implements ModInitializer {
	private static final String PREFIX = "COWORLD_RESIDENT_REPLAY_COMPOSITION ";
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
	public void composesActualSourceChangeAndResidentReceipt(GameTestHelper test) {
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
		Stream mismatched;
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
				aligned = new Stream(now, snapshot);
				mismatched = new Stream(now, snapshot);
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
			var change = aligned.emit(now, source);
			var otherChange = mismatched.emit(now, source);
			var receipt = aligned.admit(change);
			var otherReceipt = mismatched.admit(otherChange);
			swap(ANDESITE, STONE);
			byte[] destination = capture(now);
			require(Arrays.equals(old, destination) && counter(source) == counter(destination),
				"destination is not the exact isolated pre-source root with the observed aligned counter");
			System.out.println(PREFIX + "aligned_before_replay tick=" + now + " source_counter=" + counter(source)
				+ " destination_counter=" + counter(destination) + " destination_sha256=" + digest(destination));

			require(otherReceipt != receipt && otherChange.metadata().result().equals(change.metadata().result()),
				"substitute must be a different real receipt for the same boundary");
			refuse(() -> aligned.apply(otherReceipt), "wrong pending resident receipt");
			aligned.assertNotApplied(receipt);
			unchanged(now, destination, STONE);
			System.out.println(PREFIX + "substituted_receipt_refused exact_pending_retained=true write=false ack=false");

			aligned.apply(receipt);
			require(aligned.receiver().applied().equals(change.metadata().result()) && aligned.receiver().pending().isEmpty()
				&& aligned.binding.pendingReceipt(aligned.session.attempt()).isEmpty(), "exact receipt not acknowledged");
			unchanged(now, source, ANDESITE);
			System.out.println(PREFIX + "aligned_applied exact_bytes=true slot=andesite bytes=" + source.length
				+ " sha256=" + digest(source) + " acknowledged=" + aligned.receiver().applied());
			refuse(() -> aligned.apply(receipt), "no pending resident delta");
			require(aligned.receiver().applied().equals(change.metadata().result()) && aligned.receiver().pending().isEmpty(),
				"stale receipt changed acknowledgment state");
			unchanged(now, source, ANDESITE);
			System.out.println(PREFIX + "consumed_receipt_refused root_unchanged=true applied_boundary_unchanged=true");

			swap(ANDESITE, STONE);
			unchanged(now, destination, STONE);
			// Use the vanilla allocator for one unrelated order in this throwaway level. No direct counter write/reset.
			long allocated = level.nextSubTickCount();
			byte[] divergent = capture(now);
			require(allocated == counter(source) && counter(divergent) == allocated + 1
				&& sameExceptCounter(destination, divergent), "negative case changed more than the observed counter");
			refuse(() -> mismatched.apply(otherReceipt), "resident delta complete result differs before write");
			mismatched.assertNotApplied(otherReceipt);
			unchanged(now, divergent, STONE);
			try {
				mismatched.binding.pendingReceipt(mismatched.session.attempt());
				throw new AssertionError("wrong-counter failure did not retire binding");
			} catch (IllegalStateException retired) {
				require("resident delta binding is retired or stale".equals(retired.getMessage()), "unexpected binding failure");
			}
			System.out.println(PREFIX + "wrong_counter_refused source_counter=" + counter(source)
				+ " destination_counter=" + counter(divergent) + " write=false ack=false binding_retired=true");
			aligned.close();
			mismatched.close();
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
			final ResidentChunkSourceDriver driver = new ResidentChunkSourceDriver(level, LIMITS);
			final ChunkCatchUpSession session = new ChunkCatchUpSession(UUID.randomUUID());
			final Attempt attempt;
			final ResidentChunkDeltaBinding binding;
			final ChunkCatchUp.Scope scope = new ChunkCatchUp.Scope(UUID.randomUUID(),
				level.dimension().identifier(), chunk.getPos(), 3);
			final ChunkCatchUp.Boundary first;
			Output stage;

			Stream(long now, byte[] nativeBytes) {
				first = new ChunkCatchUp.Boundary(now, 7);
				attempt = driver.begin(chunk, scope, slot, first, partitions, Fixture.this::isolatedTail, this::offer);
				if (!(output() instanceof Baseline baseline)) throw new AssertionError("driver did not emit a baseline");
				require(baseline.scope().equals(scope) && baseline.boundary().equals(first)
					&& Arrays.equals(baseline.canonicalBytes(), nativeBytes), "driver baseline does not match native bytes");
				var expected = new ResidentChunkSnapshotInstall.ExpectedBaseline(session.attempt(), scope, first, slot, STONE);
				ResidentChunkSnapshotInstall.installFirstAtPausedTickTail(level, chunk, session, expected, scope.generation(),
					baseline.boundary(), baseline.canonicalBytes(), LIMITS, List.of(), partitions);
				require(session.installed().orElseThrow().equals(first) && receiver().applied().equals(first),
					"native exact baseline not published");
				binding = new ResidentChunkDeltaBinding(session);
			}

			boolean offer(Attempt actual, Output output) {
				require(actual == attempt && stage == null, "foreign or duplicate driver output");
				stage = output; // provisional until onTail returns true
				return true;
			}

			Output output() {
				try {
					require(driver.onTail(attempt, List.of()) && stage != null, "driver did not accept its native output");
					return stage;
				} finally {
					stage = null;
				}
			}

			Change emit(long now, byte[] source) {
				if (!(output() instanceof Changed changed)) throw new AssertionError("driver did not emit a supported change");
				var change = changed.change();
				require(change.metadata().equals(new ChunkCatchUp.Delta(scope, 7, new ChunkCatchUp.Boundary(now, 8)))
					&& change.selected().equals(slot) && change.from() == SlotState.STONE && change.to() == SlotState.ANDESITE
					&& change.fullResultSha256().equals(digest(source)), "wrong produced delta metadata, slot or digest");
				return change;
			}

			Receipt admit(Change original) {
				var accepted = binding.offer(session.attempt(), original, 128); // fixture accounting, no wire representation
				require(accepted.kind() == ChunkDeltaReceiver.Kind.READY, "producer change not admitted");
				assertNotApplied(accepted.receipt());
				require(binding.pendingReceipt(session.attempt()).orElseThrow() == accepted.receipt(), "receipt changed identity");
				return accepted.receipt();
			}

			ChunkDeltaReceiver receiver() { return session.receiver().orElseThrow(); }

			void assertNotApplied(Receipt receipt) {
				require(receiver().applied().equals(first) && receiver().pending().orElseThrow().receipt() == receipt,
					"receiver advanced or replaced the original receipt before successful application");
			}

			void apply(Receipt receipt) {
				binding.applyNextAtPausedTickTail(level, chunk, session.attempt(), receipt, LIMITS, List.of(), partitions);
			}

			void close() {
				driver.retire(attempt);
				binding.retire();
				session.retire();
			}
		}
	}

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

	private static void refuse(Runnable call, String expected) {
		try {
			call.run();
		} catch (IllegalArgumentException failure) {
			require(expected.equals(failure.getMessage()), "unexpected native refusal: " + failure.getMessage());
			return;
		}
		throw new AssertionError("expected a refusal: " + expected);
	}

	private static void require(boolean condition, String detail) {
		if (!condition) throw new AssertionError(detail);
	}
}
