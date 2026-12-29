package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

/**
 * Before/after harness for the native marking path: the {@code ChunkKey} map the marks used to be kept in, against the
 * packed-position map they are kept in now, on one pinned workload.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*ServerChunkMarksMeasurementTest*'}.
 * It measures one changed block, one changed block entity and one scheduled tick against one watched chunk, each
 * followed by the consumer's {@code takeChanged}, which is what a tick does. The allocation figures come from
 * {@code ThreadMXBean.getCurrentThreadAllocatedBytes} around the measured loop, so a key object the old path built per
 * event shows up as bytes per operation.
 *
 * <p>The legacy map is a copy of the previous implementation, kept here so the before figure is reproducible from the
 * repository. It is not a second implementation in production.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class ServerChunkMarksMeasurementTest {
	private static final int WARMUP = 500_000;
	private static final int ROUNDS = 2_000_000;
	private static final com.sun.management.ThreadMXBean BEAN =
		(com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	private final ServerChunkMarks marks = new ServerChunkMarks();
	private final LegacyMarks legacy = new LegacyMarks();
	private final Identifier dimension = Identifier.parse("minecraft:overworld");
	private final ChunkKey watched = new ChunkKey(dimension, new ChunkPos(4, 7));
	private final Object container = new Object();

	@AfterEach
	void clear() {
		ServerChunkMarks.clear();
	}

	@Test
	void theNativeMarkingPathAgainstTheKeyMapItUsedToUse() {
		marks.watch(watched);
		legacy.watch(watched);
		ServerChunkMarks.registerTickSource(container, dimension);
		ServerChunkMarks.install(marks);
		BlockPos pos = new BlockPos(70, 64, 120);

		run(WARMUP);
		Measured before = measure(() -> {
			legacy.onBlockStateChanged(dimension, pos);
			legacy.takeChanged(watched);
		});
		Measured after = measure(() -> {
			ServerChunkMarks.onBlockStateChanged(dimension, pos);
			marks.takeChanged(watched);
		});
		report("changed block", before, after);

		before = measure(() -> {
			legacy.onBlockEntityChanged(dimension, pos);
			legacy.takeChanged(watched);
		});
		after = measure(() -> {
			ServerChunkMarks.onBlockEntityChanged(dimension, pos);
			marks.takeChanged(watched);
		});
		report("changed block entity", before, after);

		before = measure(() -> {
			legacy.onScheduledTick(dimension, pos);
			legacy.takeChanged(watched);
		});
		after = measure(() -> {
			ServerChunkMarks.onScheduledTick(container, pos);
			marks.takeChanged(watched);
		});
		report("scheduled tick", before, after);
	}

	private void run(int rounds) {
		BlockPos pos = new BlockPos(70, 64, 120);
		for (int round = 0; round < rounds; round++) {
			legacy.onBlockStateChanged(dimension, pos);
			legacy.takeChanged(watched);
			ServerChunkMarks.onBlockStateChanged(dimension, pos);
			marks.takeChanged(watched);
			legacy.onScheduledTick(dimension, pos);
			legacy.takeChanged(watched);
			ServerChunkMarks.onScheduledTick(container, pos);
			marks.takeChanged(watched);
		}
	}

	private record Measured(long nanos, long bytes) { }

	private static Measured measure(Runnable body) {
		long bytes = BEAN.getCurrentThreadAllocatedBytes();
		long start = System.nanoTime();
		for (int round = 0; round < ROUNDS; round++) body.run();
		long nanos = System.nanoTime() - start;
		return new Measured(nanos, BEAN.getCurrentThreadAllocatedBytes() - bytes);
	}

	private static void report(String what, Measured before, Measured after) {
		System.out.printf("%-20s before %5.1f ns/op %4.0f B/op, after %5.1f ns/op %4.0f B/op%n", what,
			before.nanos() / (double) ROUNDS, before.bytes() / (double) ROUNDS,
			after.nanos() / (double) ROUNDS, after.bytes() / (double) ROUNDS);
	}

	/**
	 * The marking path as it was before this change: a {@code ChunkKey} built per native event over a {@code ChunkPos},
	 * looked up in one map. Kept for the before figure only.
	 */
	private static final class LegacyMarks {
		private final Map<ChunkKey, EnumSet<ServerChunkMarks.Family>> marks = new HashMap<>();

		void watch(ChunkKey chunk) {
			marks.putIfAbsent(chunk, EnumSet.noneOf(ServerChunkMarks.Family.class));
		}

		boolean takeChanged(ChunkKey chunk) {
			EnumSet<ServerChunkMarks.Family> families = marks.get(chunk);
			if (families == null || families.isEmpty()) return false;
			families.clear();
			return true;
		}

		void onBlockStateChanged(Identifier dimension, BlockPos pos) {
			mark(dimension, pos, ServerChunkMarks.Family.BLOCK);
		}

		void onBlockEntityChanged(Identifier dimension, BlockPos pos) {
			mark(dimension, pos, ServerChunkMarks.Family.BLOCK_ENTITY);
		}

		void onScheduledTick(Identifier dimension, BlockPos pos) {
			mark(dimension, pos, ServerChunkMarks.Family.SCHEDULED_TICK);
		}

		private void mark(Identifier dimension, BlockPos pos, ServerChunkMarks.Family family) {
			if (marks.isEmpty()) return;
			EnumSet<ServerChunkMarks.Family> families =
				marks.get(new ChunkKey(dimension, new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4)));
			if (families != null) families.add(family);
		}
	}
}
