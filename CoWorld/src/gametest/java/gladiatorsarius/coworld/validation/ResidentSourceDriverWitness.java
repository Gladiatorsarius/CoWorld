package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.hash.CanonicalChunkHasher;
import gladiatorsarius.coworld.common.hash.CanonicalNbt;
import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.CanonicalWriter;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.ResidentChunkDeltaInstall.SlotState;
import gladiatorsarius.coworld.common.hash.ResidentChunkSourceDriver;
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
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.ticks.LevelChunkTicks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public final class ResidentSourceDriverWitness implements ModInitializer {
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
	public void drivesOneRealNativeTailStream(GameTestHelper test) {
		require(fixture == null, "fixture already active");
		fixture = new Fixture(test);
	}

	private static final class Fixture {
		final GameTestHelper test;
		final ServerLevel level;
		final BlockPos marker;
		final ResidentChunkSourceDriver driver;
		final RngCapture.Partitions partitions = new RngCapture.Partitions();
		final ArrayList<Output> accepted = new ArrayList<>();
		LevelChunk chunk;
		BlockPos slot;
		Attempt attempt;
		ChunkCatchUp.Scope scope;
		byte[] last;
		int settled;
		int declined;
		long firstTail = -1;
		boolean current = true;

		Fixture(GameTestHelper test) {
			this.test = test;
			level = test.getLevel();
			marker = test.absolutePos(new BlockPos(3, 2, 3));
			driver = new ResidentChunkSourceDriver(level, LIMITS);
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
				begin(now, 7, () -> current, (token, output) -> {
					if (level.getGameTime() == firstTail + 4) {
						declined++;
						return false;
					}
					return accept(token, output);
				});
			}
			switch ((int) (now - firstTail)) {
				case 0 -> baseline(now, 7, 0);
				case 1 -> unchanged(now, 7, 1);
				case 2 -> {
					require(deliver(attempt), "changed tick rejected");
					require(accepted.get(2) instanceof Changed changed
						&& changed.change().metadata().equals(new ChunkCatchUp.Delta(scope, 7, boundary(now, 8)))
						&& changed.change().selected().equals(slot) && changed.change().from() == SlotState.STONE
						&& changed.change().to() == SlotState.ANDESITE
						&& changed.change().fullResultSha256().equals(CanonicalChunkHasher.hex(
							CanonicalChunkHasher.hash(nativeSnapshot(now)))), "wrong changed result");
				}
				case 3 -> unchanged(now, 8, 3);
				case 4 -> require(!deliver(attempt) && declined == 1 && accepted.size() == 4, "sink refused output");
				case 5 -> {
					Attempt old = attempt;
					begin(now, 8, () -> current, this::accept);
					require(!deliver(old) && accepted.size() == 4, "failed attempt escaped into replacement");
					baseline(now, 8, 4);
				}
				case 6 -> { /* A missed tail must not become an unchanged result. */ }
				case 7 -> {
					expectFailure(() -> deliver(attempt), IllegalArgumentException.class);
					require(!deliver(attempt) && accepted.size() == 5, "gapped attempt emitted output");
					begin(now, 8, () -> current, this::accept);
					baseline(now, 8, 5);
				}
				case 8 -> {
					current = false;
					expectFailure(() -> deliver(attempt), IllegalStateException.class);
					require(!deliver(attempt) && accepted.size() == 6, "expired attempt emitted output");
					current = true;
					begin(now, 8, () -> {
						expectFailure(() -> deliver(attempt), IllegalStateException.class);
						return true;
					}, this::accept);
					expectFailure(() -> deliver(attempt), IllegalStateException.class);
					require(!deliver(attempt) && accepted.size() == 6, "reentrant guard emitted output");
					begin(now, 8, () -> current, this::accept);
					baseline(now, 8, 6);
				}
				case 9 -> {
					Attempt old = attempt;
					begin(now, 8, () -> current, this::accept);
					driver.retire(old);
					require(!deliver(old), "live replacement did not retire old handle");
					baseline(now, 8, 7);
					driver.retire(attempt);
					require(!deliver(attempt), "explicit retirement did not suppress output");
				}
				case 10 -> {
					int[] staged = {0};
					begin(now, 8, () -> current, (token, output) -> {
						require(token == attempt && output instanceof Baseline, "wrong staged output");
						staged[0]++;
						driver.retire(token);
						return true;
					});
					require(!deliver(attempt) && !deliver(attempt) && staged[0] == 1,
						"sink invalidation committed or retried provisional output");
					var thrown = new IllegalStateException("test sink failure");
					begin(now, 8, () -> current, (token, output) -> { throw thrown; });
					try {
						deliver(attempt);
						throw new AssertionError("sink failure was swallowed");
					} catch (IllegalStateException failure) {
						require(failure == thrown, "wrong sink exception");
					}
					require(!deliver(attempt) && accepted.size() == 8, "throwing sink attempt survived");
					begin(now, 8, () -> current, this::accept);
					baseline(now, 8, 8);
					System.out.println("COWORLD_SOURCE_DRIVER_WITNESS sink invalidation and exception retired");
				}
				case 11 -> {
					int[] guardCalls = {0};
					begin(now, 8, () -> {
						if (++guardCalls[0] == 2) expectFailure(() -> deliver(attempt), IllegalStateException.class);
						return true;
					}, this::accept);
					expectFailure(() -> deliver(attempt), IllegalStateException.class);
					require(guardCalls[0] == 2 && !deliver(attempt) && accepted.size() == 9,
						"after-capture guard reentry offered a baseline");
					System.out.println("COWORLD_SOURCE_DRIVER_WITNESS after-capture reentry retired before sink");
				}
				case 12 -> {
					var detached = new LevelChunk(level, chunk.getPos(), UpgradeData.EMPTY,
						new LevelChunkTicks<>(), new LevelChunkTicks<>(), 0L, null, null, null);
					require(detached != chunk && detached.getLevel() == level && detached.getPos().equals(chunk.getPos()),
						"fixture did not make a distinct native chunk at the same coordinates");
					begin(detached, now, 8, () -> current, this::accept);
					expectFailure(() -> deliver(attempt), IllegalStateException.class);
					require(!deliver(attempt) && accepted.size() == 9, "same-coordinate nonresident chunk was admitted");
					begin(now, 8, () -> current, this::accept);
					baseline(now, 8, 9);
					driver.retire(attempt);
					System.out.println("COWORLD_SOURCE_DRIVER_WITNESS same-coordinate foreign chunk identity refused");
					var pos = chunk.getPos();
					level.setChunkForced(pos.x(), pos.z(), false);
					fixture = null;
					System.out.println("COWORLD_SOURCE_DRIVER_WITNESS all assertions passed");
					test.succeed();
				}
				default -> throw new AssertionError("unexpected tail");
			}
		}

		boolean accept(Attempt token, Output output) {
			require(token == attempt, "sink saw the wrong attempt");
			accepted.add(output);
			return true;
		}

		void begin(long now, long version, BooleanSupplier guard, Sink sink) {
			begin(chunk, now, version, guard, sink);
		}

		void begin(LevelChunk target, long now, long version, BooleanSupplier guard, Sink sink) {
			scope = new ChunkCatchUp.Scope(UUID.randomUUID(), level.dimension().identifier(), target.getPos(), 3);
			attempt = driver.begin(target, scope, slot, boundary(now, version), partitions, guard, sink);
		}

		boolean deliver(Attempt token) {
			return driver.onTail(token, List.of());
		}

		void baseline(long now, long version, int index) {
			require(deliver(attempt) && accepted.size() == index + 1, "baseline not exclusively published");
			if (!(accepted.get(index) instanceof Baseline baseline)) throw new AssertionError("missing baseline");
			byte[] direct = nativeSnapshot(now);
			require(baseline.scope().equals(scope) && baseline.boundary().equals(boundary(now, version))
				&& Arrays.equals(baseline.canonicalBytes(), direct), "baseline does not match real native tail");
			byte[] bytes = baseline.canonicalBytes();
			bytes[0] ^= 1;
			require(Arrays.equals(baseline.canonicalBytes(), direct), "sink could mutate baseline bytes");
		}

		void unchanged(long now, long version, int index) {
			require(deliver(attempt) && accepted.size() == index + 1 && accepted.get(index).equals(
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
