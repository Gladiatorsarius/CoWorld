package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.SlotState;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceOutputStaging;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver.*;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.sync.ChunkCatchUp;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public final class ResidentSourceOutputStagingWitness implements ModInitializer {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(16 * 1024 * 1024, 64, 1_500_000);
	private static Fixture fixture;

	@Override
	public void onInitialize() {
		ServerTickEvents.START_LEVEL_TICK.register(level -> {
			if (fixture != null && fixture.level == level) fixture.beforeTick();
		});
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (fixture != null && fixture.level == level) fixture.tail();
		});
	}

	@GameTest(maxTicks = 160, required = true)
	public void stagesOneRealNativeTailStream(GameTestHelper test) {
		require(fixture == null, "fixture already active");
		fixture = new Fixture(test);
	}

	private static final class Fixture {
		final GameTestHelper test;
		final ServerLevel level;
		final BlockPos marker;
		final ResidentChunkSourceOutputStaging staging;
		final RngCapture.Partitions partitions = new RngCapture.Partitions();
		LevelChunk chunk;
		BlockPos slot;
		Attempt attempt;
		ChunkCatchUp.Scope scope;
		byte[] last;
		int settled;
		long firstTail = -1;

		Fixture(GameTestHelper test) {
			this.test = test;
			level = test.getLevel();
			marker = test.absolutePos(new BlockPos(3, 2, 3));
			staging = new ResidentChunkSourceOutputStaging(level, LIMITS);
		}

		void beforeTick() {
			if (chunk == null) {
				chunk = level.getChunkAt(marker);
				var pos = chunk.getPos();
				level.setChunkForced(pos.x(), pos.z(), true);
				slot = new BlockPos(pos.getMinBlockX() + 7, 37, pos.getMinBlockZ() + 9);
				require(level.setBlock(slot, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS), "place stone");
				partitions.install(pos, new RngCapture.PartitionState(
					new RngCapture.State(RngCapture.State.LEGACY, 41, false, -0.0), -17));
			}
			if (firstTail >= 0 && level.getGameTime() + 1 == firstTail + 2) {
				var section = chunk.getSection(chunk.getSectionIndex(slot.getY()));
				require(section.setBlockState(slot.getX() & 15, slot.getY() & 15, slot.getZ() & 15,
					Blocks.ANDESITE.defaultBlockState()) == Blocks.STONE.defaultBlockState(), "replace stone");
			}
		}

		void tail() {
			if (chunk == null) return;
			require(!level.isHandlingTick(), "not at the native level tail");
			for (var entity : level.getAllEntities()) {
				require(!entity.chunkPosition().equals(chunk.getPos()), "fixture target contains an entity");
			}
			long now = level.getGameTime();
			if (firstTail < 0) {
				byte[] direct;
				try {
					direct = nativeSnapshot(now);
				} catch (IllegalStateException | IllegalArgumentException unsettled) {
					last = null;
					settled = 0;
					return;
				}
				settled = last != null && sameApartFromCounter(last, direct) ? settled + 1 : 0;
				last = direct;
				if (settled < 3) return;
				firstTail = now;
				last = null;
				begin(now, 7, () -> true);
			}
			switch ((int) (now - firstTail)) {
				case 0 -> baseline(now, 7);
				case 1 -> unchanged(now, 7);
				case 2 -> {
					var received = staging.onTail(attempt, List.of()).orElseThrow();
					require(received instanceof Changed changed
						&& changed.change().metadata().equals(new ChunkCatchUp.Delta(scope, 7, boundary(now, 8)))
						&& changed.change().selected().equals(slot) && changed.change().from() == SlotState.STONE
						&& changed.change().to() == SlotState.ANDESITE
						&& changed.change().fullResultSha256().equals(CanonicalChunkHasher.hex(
							CanonicalChunkHasher.hash(nativeSnapshot(now)))), "wrong changed result");
					System.out.println("COWORLD_SOURCE_STAGING_WITNESS baseline unchanged changed verified");
				}
				case 3 -> unchanged(now, 8);
				case 4 -> {
					var old = attempt;
					int[] reads = {0};
					// Two checks bracket capture; the third is reachable only after the real sink accepted.
					begin(now, 8, () -> {
						if (++reads[0] == 3) {
							staging.retire(attempt);
							return false;
						}
						return true;
					});
					require(staging.onTail(old, List.of()).isEmpty() && reads[0] == 0, "old token reached replacement");
					require(staging.onTail(attempt, List.of()).isEmpty() && reads[0] == 3,
						"post-staging invalidation published or did not reach the final guard");
					require(staging.onTail(attempt, List.of()).isEmpty(), "invalidated attempt survived");
					System.out.println("COWORLD_SOURCE_STAGING_WITNESS final guard invalidated after staging");
				}
				case 5 -> {
					var old = attempt;
					begin(now, 8, () -> true);
					staging.retire(old);
					require(staging.onTail(old, List.of()).isEmpty(), "stale handle published after restart");
					baseline(now, 8);
				}
				case 6 -> {
					int[] reads = {0};
					var sentinel = new IllegalStateException("post-staging guard failure");
					begin(now, 8, () -> {
						if (++reads[0] == 3) throw sentinel;
						return true;
					});
					try {
						staging.onTail(attempt, List.of());
						throw new AssertionError("post-staging failure was swallowed");
					} catch (IllegalStateException failure) {
						require(failure == sentinel && reads[0] == 3, "wrong failure or guard phase");
					}
					var failed = attempt;
					require(staging.onTail(failed, List.of()).isEmpty(), "throwing attempt survived");
					begin(now, 8, () -> true);
					require(staging.onTail(failed, List.of()).isEmpty(), "throwing attempt reached replacement");
					baseline(now, 8);
					System.out.println("COWORLD_SOURCE_STAGING_WITNESS final guard threw after staging and clean restart verified");
				}
				case 7 -> { /* Leave a gap deliberately. */ }
				case 8 -> {
					expectFailure(() -> staging.onTail(attempt, List.of()), IllegalArgumentException.class);
					require(staging.onTail(attempt, List.of()).isEmpty(), "gapped attempt survived");
					var limited = new ResidentChunkSourceOutputStaging(level, new CanonicalReader.Limits(1, 64, 1_500_000));
					var small = limited.begin(chunk, newScope(), slot, boundary(now, 8), partitions, () -> true);
					expectFailure(() -> limited.onTail(small, List.of()), IllegalArgumentException.class);
					require(limited.onTail(small, List.of()).isEmpty(), "over-budget attempt survived");
					begin(now, 8, () -> true);
					baseline(now, 8);
					staging.retire(attempt);
					require(staging.onTail(attempt, List.of()).isEmpty(), "explicit retirement did not suppress output");
					var pos = chunk.getPos();
					level.setChunkForced(pos.x(), pos.z(), false);
					fixture = null;
					System.out.println("COWORLD_SOURCE_STAGING_WITNESS gap and baseline capacity refused");
					System.out.println("COWORLD_SOURCE_STAGING_WITNESS all assertions passed");
					test.succeed();
				}
				default -> throw new AssertionError("unexpected tail");
			}
		}

		ChunkCatchUp.Scope newScope() {
			return new ChunkCatchUp.Scope(UUID.randomUUID(), level.dimension().identifier(), chunk.getPos(), 3);
		}

		void begin(long now, long version, BooleanSupplier guard) {
			scope = newScope();
			attempt = staging.begin(chunk, scope, slot, boundary(now, version), partitions, guard);
		}

		void baseline(long now, long version) {
			var received = staging.onTail(attempt, List.of()).orElseThrow();
			if (!(received instanceof Baseline baseline)) throw new AssertionError("missing baseline");
			require(baseline.scope().equals(scope) && baseline.boundary().equals(boundary(now, version))
				&& Arrays.equals(baseline.canonicalBytes(), nativeSnapshot(now)), "baseline does not match real native tail");
		}

		void unchanged(long now, long version) {
			require(staging.onTail(attempt, List.of()).orElseThrow().equals(
				new CheckedUnchanged(scope, boundary(now, version))), "wrong checked-unchanged result");
		}

		byte[] nativeSnapshot(long now) {
			return ChunkSnapshotCapture.captureAtTickTail(level, chunk, now, List.of(), partitions);
		}
	}

	private static ChunkCatchUp.Boundary boundary(long now, long version) {
		return new ChunkCatchUp.Boundary(now, version);
	}

	private static boolean sameApartFromCounter(byte[] previous, byte[] next) {
		var left = CanonicalReader.decodeRoot(previous, LIMITS);
		var right = CanonicalReader.decodeRoot(next, LIMITS);
		left.getCompound("extra").orElseThrow().putLong("sub_tick_count",
			right.getCompound("extra").orElseThrow().getLongOr("sub_tick_count", -1L));
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(left, writer);
		return Arrays.equals(writer.end().toByteArray(), next);
	}

	private static void expectFailure(Runnable call, Class<? extends RuntimeException> type) {
		try {
			call.run();
		} catch (RuntimeException failure) {
			if (!type.isInstance(failure)) throw failure;
			return;
		}
		throw new AssertionError("expected " + type.getSimpleName());
	}

	private static void require(boolean condition, String detail) {
		if (!condition) throw new AssertionError(detail);
	}
}
