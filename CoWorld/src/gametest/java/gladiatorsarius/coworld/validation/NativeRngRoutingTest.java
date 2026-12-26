package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.hash.NativeScheduledRandom;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.validation.mixin.ScheduledBlockInvoker;
import gladiatorsarius.coworld.validation.mixin.ScheduledRngLevelFixture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.ticks.LevelChunkTicks;

public final class NativeRngRoutingTest {
	private static final RngCapture.PartitionState FIRST = seed(597, 12);
	private static final RngCapture.PartitionState SECOND = seed(90312, -56);

	@GameTest(maxTicks = 100, required = true)
	public void routesOnlyOneAuthorizedNativeScheduledTick(GameTestHelper test) {
		ServerLevel level = test.getLevel();
		ChunkPos base = ChunkPos.containing(test.absolutePos(new BlockPos(0, 0, 0)));
		LevelChunk first = level.getChunk(base.x(), base.z());
		LevelChunk second = level.getChunk(base.x() + 1, base.z());
		int y = test.absolutePos(new BlockPos(0, 10, 0)).getY();
		BlockPos one = center(first, 5, y);
		BlockPos two = center(second, 5, y);
		BlockPos vanilla = center(first, 11, y);
		prepare(level, one);
		prepare(level, two);
		prepare(level, vanilla);
		test.runAfterDelay(40, () -> {
			var sky = (ScheduledRngLevelFixture) level;
			int prior = sky.coworld$skyDarken();
			sky.coworld$setSkyDarken(15);
			try {
				require(level.getMaxLocalRawBrightness(one) <= 4 && level.getMaxLocalRawBrightness(two) <= 4
					&& level.getMaxLocalRawBrightness(vanilla) <= 4, "fixture ice is not dark");
				verify(level, first, second, one, two, vanilla);
			} finally {
				sky.coworld$setSkyDarken(prior);
			}
			test.succeed();
		});
	}

	private static void verify(ServerLevel level, LevelChunk first, LevelChunk second,
			BlockPos one, BlockPos two, BlockPos vanilla) {
		var store = new RngCapture.Partitions();
		store.install(first.getPos(), FIRST);
		store.install(second.getPos(), SECOND);
		var worldRandomBefore = state(level.getRandom());
		verifyNoDrawOnUnregisteredContainer(level, first, one, store, worldRandomBefore);
		verifyNoDrawOnExhaustedCounter(level, first, one, store, worldRandomBefore);
		var expectedOne = FIRST.restore();
		int firstDelay = nextDelay(expectedOne.draws());
		NativeScheduledRandom.dispatch(level, first, one, Blocks.FROSTED_ICE, store);
		assertTick(first, one, level.getGameTime() + firstDelay);
		var captured = store.require(first.getPos()).capture();
		require(captured.equals(expectedOne.capture()), "first native RNG continuation did not match");
		require(store.require(second.getPos()).capture().equals(SECOND), "second partition advanced early");
		require(state(level.getRandom()).equals(worldRandomBefore), "first native call advanced level RNG");

		var expectedTwo = SECOND.restore();
		int secondDelay = nextDelay(expectedTwo.draws());
		NativeScheduledRandom.dispatch(level, second, two, Blocks.FROSTED_ICE, store);
		assertTick(second, two, level.getGameTime() + secondDelay);
		require(store.require(second.getPos()).capture().equals(expectedTwo.capture()), "second partition RNG did not match");
		require(store.require(first.getPos()).capture().equals(captured), "second native call advanced first partition");
		require(state(level.getRandom()).equals(worldRandomBefore), "second native call advanced level RNG");

		var tag = new net.minecraft.nbt.CompoundTag();
		captured.writeTo(tag);
		var restored = new RngCapture.Partitions();
		restored.install(first.getPos(), RngCapture.PartitionState.read(tag));
		level.getBlockTicks().clearArea(new BoundingBox(one));
		int restoredDelay = nextDelay(expectedOne.draws());
		NativeScheduledRandom.dispatch(level, first, one, Blocks.FROSTED_ICE, restored);
		assertTick(first, one, level.getGameTime() + restoredDelay);
		require(restored.require(first.getPos()).capture().equals(expectedOne.capture()), "restored next draws differed");
		require(state(level.getRandom()).equals(worldRandomBefore), "restored native call advanced level RNG");

		var restoredState = restored.require(first.getPos()).capture();
		refuses(IllegalArgumentException.class, () -> NativeScheduledRandom.dispatch(level, first, one, Blocks.FIRE, restored));
		refuses(IllegalStateException.class, () -> NativeScheduledRandom.dispatch(level, first, one, Blocks.FROSTED_ICE, new RngCapture.Partitions()));
		refuses(IllegalArgumentException.class, () -> NativeScheduledRandom.dispatch(level, first, two, Blocks.FROSTED_ICE, restored));
		require(restored.require(first.getPos()).capture().equals(restoredState), "refusals advanced partition");
		require(state(level.getRandom()).equals(worldRandomBefore), "refusals fell back to world RNG");

		var expectedVanilla = seed(0, 0).restore().draws();
		RngCapture.restore(expectedVanilla, worldRandomBefore);
		int vanillaDelay = nextDelay(expectedVanilla);
		((ScheduledBlockInvoker) level).coworld$invokeTickBlock(vanilla, Blocks.FROSTED_ICE);
		assertTick(first, vanilla, level.getGameTime() + vanillaDelay);
		require(state(level.getRandom()).equals(state(expectedVanilla)), "vanilla call did not use original world RNG");
		require(restored.require(first.getPos()).capture().equals(restoredState), "vanilla call advanced partition");
		System.out.println("COWORLD_NATIVE_RNG proved isolated vanilla scheduled draws, restored next draws, untouched fallback and fail-closed routes");
	}

	private static void verifyNoDrawOnUnregisteredContainer(ServerLevel level, LevelChunk chunk, BlockPos pos,
			RngCapture.Partitions store, RngCapture.State worldRandomBefore) {
		var counter = (ScheduledRngLevelFixture) level;
		long order = counter.coworld$currentSubTickCount();
		require(level.getChunkSource().getChunkNow(chunk.getPos().x(), chunk.getPos().z()) == chunk,
			"fixture chunk is not loaded");
		level.getBlockTicks().removeContainer(chunk.getPos());
		try {
			refuses(IllegalStateException.class, () -> NativeScheduledRandom.dispatch(level, chunk, pos, Blocks.FROSTED_ICE, store));
			require(store.require(chunk.getPos()).capture().equals(FIRST), "unregistered scheduler advanced partition");
			require(state(level.getRandom()).equals(worldRandomBefore), "unregistered scheduler advanced world RNG");
			require(counter.coworld$currentSubTickCount() == order, "unregistered scheduler consumed native order");
		} finally {
			@SuppressWarnings("unchecked") var container = (LevelChunkTicks<Block>) chunk.getBlockTicks();
			level.getBlockTicks().addContainer(chunk.getPos(), container);
		}
	}

	private static void verifyNoDrawOnExhaustedCounter(ServerLevel level, LevelChunk chunk, BlockPos pos,
			RngCapture.Partitions store, RngCapture.State worldRandomBefore) {
		var counter = (ScheduledRngLevelFixture) level;
		long order = counter.coworld$currentSubTickCount();
		counter.coworld$setSubTickCount(Long.MAX_VALUE - 1);
		try {
			refuses(IllegalStateException.class, () -> NativeScheduledRandom.dispatch(level, chunk, pos, Blocks.FROSTED_ICE, store));
			require(store.require(chunk.getPos()).capture().equals(FIRST), "counter refusal advanced partition");
			require(state(level.getRandom()).equals(worldRandomBefore), "counter refusal advanced world RNG");
			require(counter.coworld$currentSubTickCount() == Long.MAX_VALUE - 1, "counter refusal consumed native order");
			require(!level.getBlockTicks().hasScheduledTick(pos, Blocks.FROSTED_ICE), "counter refusal scheduled a tick");
		} finally {
			counter.coworld$setSubTickCount(order);
		}
	}

	private static void prepare(ServerLevel level, BlockPos pos) {
		require(level.setBlock(pos, Blocks.FROSTED_ICE.defaultBlockState(), Block.UPDATE_CLIENTS), "could not place frosted ice");
		level.getBlockTicks().clearArea(new BoundingBox(pos));
	}

	private static BlockPos center(LevelChunk chunk, int x, int y) {
		return new BlockPos(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + 8);
	}

	private static void assertTick(LevelChunk chunk, BlockPos pos, long expected) {
		var ticks = ((LevelChunkTicks<?>) chunk.getBlockTicks()).getAll()
			.filter(tick -> tick.pos().equals(pos) && tick.type() == Blocks.FROSTED_ICE).toList();
		require(ticks.size() == 1 && ticks.getFirst().triggerTick() == expected, "unexpected native ice reschedule");
	}

	private static int nextDelay(RandomSource random) {
		random.nextInt(3);
		return 20 + random.nextInt(21);
	}

	private static RngCapture.State state(RandomSource random) {
		return RngCapture.capture(random).orElseThrow();
	}

	private static RngCapture.PartitionState seed(long seed, int position) {
		return new RngCapture.PartitionState(new RngCapture.State("legacy", seed, false, 0), position);
	}

	private static void refuses(Class<? extends RuntimeException> type, Runnable operation) {
		try {
			operation.run();
		} catch (RuntimeException e) {
			if (type.isInstance(e)) return;
			throw e;
		}
		throw new IllegalStateException("unexpected successful dispatch");
	}

	private static void require(boolean condition, String message) {
		if (!condition) throw new IllegalStateException(message);
	}
}
