package gladiatorsarius.coworld.validation;

import gladiatorsarius.coworld.common.simulation.NativeSchedulerEligibility;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkTaskDispatcher;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.TaskScheduler;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayDeque;

/** Hosted fixture only: production eligibility observation compared with native dispatch behavior. */
public final class NativeDispatchBoundaryTest implements ModInitializer {
	private static Run active;

	@Override
	public void onInitialize() {
		ServerTickEvents.END_LEVEL_TICK.register(NativeDispatchBoundaryTest::tail);
	}

	@GameTest(maxTicks = 180, required = true)
	public void schedulerEligibilityDoesNotEstablishPause(GameTestHelper test) {
		require(active == null, "fixture already active");
		var pos = ChunkPos.containing(test.absolutePos(new BlockPos(3, 2, 3)));
		var lamp = new BlockPos(pos.getMinBlockX() + 8, 80, pos.getMinBlockZ() + 8);
		active = new Run(test, pos, lamp);
		active.forced = test.getLevel().setChunkForced(pos.x(), pos.z(), true);
	}

	private static void tail(ServerLevel level) {
		var run = active;
		if (run == null || level != run.test.getLevel()) return;
		require(level.getServer().isSameThread() && !level.isHandlingTick(), "not on the native tail thread");
		var chunk = level.getChunkSource().getChunkNow(run.pos.x(), run.pos.z());
		long now = level.getGameTime();
		if (run.chunk == null) {
			if (chunk == null || NativeSchedulerEligibility.inspect(level, chunk)
					!= NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH) return;
			run.chunk = chunk;
			run.due = now + 1;
			var lamp = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
			require(level.setBlock(run.lamp, lamp, Block.UPDATE_CLIENTS), "could not place lamp");
			require(!level.hasNeighborSignal(run.lamp), "fixture lamp is powered");
			require(!queued(level, run.lamp), "lamp tick unexpectedly queued on placement");
			level.scheduleTick(run.lamp, Blocks.REDSTONE_LAMP, 1);
			require(queued(level, run.lamp), "native target intake was not observed");
			require(NativeSchedulerEligibility.inspect(level, chunk)
				== NativeSchedulerEligibility.ELIGIBLE_FOR_SCHEDULED_DISPATCH, "pending work misreported as ineligible");
			run.dispatcher = new ChunkTaskDispatcher(TaskScheduler.wrapExecutor("coworld-fixture-worker", run.worker::add), Runnable::run);
			run.dispatcher.submit(() -> run.workRan = true, run.pos.pack(), () -> 0);
			require(!run.dispatcher.hasWork() && run.worker.size() == 1 && !run.workRan,
				"native dispatcher did not move target work out of its reported queue");
			System.out.println("COWORLD_DISPATCH_WITNESS tail=" + now + " due=" + run.due
				+ " targetQueued=true dispatcherHasWork=false executorPending=true");
			return;
		}
		require(chunk == run.chunk && now == run.due, "target did not reach the next exact native tail");
		require(!queued(level, run.lamp) && !level.getBlockState(run.lamp).getValue(RedstoneLampBlock.LIT),
			"native target tick did not execute on the next native boundary");
		run.worker.remove().run();
		require(run.workRan && !run.dispatcher.hasWork(), "dispatched callback did not complete");
		run.dispatcher.close();
		System.out.println("COWORLD_DISPATCH_WITNESS tail=" + now + " targetExecuted=true executorCompleted=true");
		if (run.forced) level.setChunkForced(run.pos.x(), run.pos.z(), false);
		active = null;
		run.test.succeed();
	}

	private static boolean queued(ServerLevel level, BlockPos pos) {
		return level.getBlockTicks().hasScheduledTick(pos, Blocks.REDSTONE_LAMP);
	}

	private static void require(boolean condition, String message) {
		if (!condition) throw new IllegalStateException(message);
	}

	private static final class Run {
		private final GameTestHelper test;
		private final ChunkPos pos;
		private final BlockPos lamp;
		private final ArrayDeque<Runnable> worker = new ArrayDeque<>();
		private boolean forced;
		private LevelChunk chunk;
		private long due;
		private ChunkTaskDispatcher dispatcher;
		private boolean workRan;

		private Run(GameTestHelper test, ChunkPos pos, BlockPos lamp) {
			this.test = test;
			this.pos = pos;
			this.lamp = lamp;
		}
	}
}
