package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Before/after harness for the two per-event lookups of the marks pipeline: the dimension a scheduled tick belongs to,
 * and the section an entity is leaving.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*ServerChunkMarksPipelineMeasurementTest*'}.
 *
 * <p>Steadier than a single pass on purpose, because both of these are tens of nanoseconds and one pass over a
 * megamorphic call site reads as a win on one run and a loss on the next: every workload is warmed up, then measured in
 * {@link #SAMPLES} interleaved samples of {@link #OPS} operations, before and after alternating inside each sample so a
 * slow stretch of the machine lands on both. The figure reported is the median of the samples, with the minimum and
 * every sample printed so the spread is visible rather than summarized away.
 *
 * <p>The legacy paths are copies of the previous implementation, kept here so the before figure is reproducible from
 * the repository. They are not a second implementation in production.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class ServerChunkMarksPipelineMeasurementTest {
	private static final int WARMUP = 1_000_000;
	private static final int OPS = 1_000_000;
	private static final int SAMPLES = 7;
	private static final com.sun.management.ThreadMXBean BEAN =
		(com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	private final ServerChunkMarks marks = new ServerChunkMarks();
	private final Identifier dimension = Identifier.parse("minecraft:overworld");
	private final ChunkKey watched = new ChunkKey(dimension, new ChunkPos(4, 7));
	private final Object container = new Object();
	private final BlockPos pos = new BlockPos(70, 64, 120);
	private final UUID entity = UUID.fromString("6f1d4b62-9a4c-4c1e-9f0f-2f2a1a0c7d31");

	@AfterEach
	void clear() {
		ServerChunkMarks.clear();
	}

	@Test
	void theSectionAnEntityLeaves() {
		LegacyDepartures legacy = new LegacyDepartures();
		ServerChunkMarks.install(marks);

		Runnable before = () -> {
			legacy.put(entity, 3, 5);
			legacy.take(entity);
		};
		Runnable after = () -> {
			ServerChunkMarks.recordDeparture(entity, 3, 5);
			ServerChunkMarks.clearDeparture(entity);
		};
		compare("entity section move", before, after);
	}

	@Test
	void theDimensionAScheduledTickBelongsTo() {
		LegacyTickSources legacy = new LegacyTickSources();
		legacy.register(container, dimension);
		ServerChunkMarks.registerTickSource(container, dimension);
		ServerChunkMarks.install(marks);
		marks.watch(watched);

		Runnable before = () -> {
			Identifier found = legacy.lookup(container);
			if (found != null) marks.mark(found, pos.getX() >> 4, pos.getZ() >> 4, ServerChunkMarks.Family.SCHEDULED_TICK);
			marks.takeChanged(watched);
		};
		Runnable after = () -> {
			ServerChunkMarks.onScheduledTick(container, pos);
			marks.takeChanged(watched);
		};
		compare("scheduled tick", before, after);
	}

	/** Warm up both bodies, then sample them alternately so machine drift is shared, and report the median. */
	private static void compare(String what, Runnable before, Runnable after) {
		for (int round = 0; round < WARMUP; round++) {
			before.run();
			after.run();
		}
		List<Double> beforeNanos = new ArrayList<>();
		List<Double> afterNanos = new ArrayList<>();
		List<Double> beforeBytes = new ArrayList<>();
		List<Double> afterBytes = new ArrayList<>();
		for (int sample = 0; sample < SAMPLES; sample++) {
			Sample one = sample(before);
			Sample two = sample(after);
			beforeNanos.add(one.nanosPerOp());
			afterNanos.add(two.nanosPerOp());
			beforeBytes.add(one.bytesPerOp());
			afterBytes.add(two.bytesPerOp());
		}
		System.out.printf("%-22s before %6.2f ns/op %5.1f B/op, after %6.2f ns/op %5.1f B/op, %.2fx%n", what,
			median(beforeNanos), median(beforeBytes), median(afterNanos), median(afterBytes),
			median(beforeNanos) / median(afterNanos));
		System.out.printf("%-22s before samples %s%n", "", spread(beforeNanos));
		System.out.printf("%-22s after  samples %s%n", "", spread(afterNanos));
	}

	private static Sample sample(Runnable body) {
		long bytes = BEAN.getCurrentThreadAllocatedBytes();
		long start = System.nanoTime();
		for (int op = 0; op < OPS; op++) body.run();
		return new Sample((System.nanoTime() - start) / (double) OPS,
			(BEAN.getCurrentThreadAllocatedBytes() - bytes) / (double) OPS);
	}

	private record Sample(double nanosPerOp, double bytesPerOp) { }

	private static double median(List<Double> values) {
		double[] sorted = values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
		return sorted[sorted.length / 2];
	}

	private static String spread(List<Double> values) {
		double[] sorted = values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
		return String.format("min %5.2f median %5.2f max %5.2f ns/op", sorted[0], sorted[sorted.length / 2],
			sorted[sorted.length - 1]);
	}

	/** The departure record as it was: a {@code long[]} per entity in a {@code HashMap}. Before figure only. */
	private static final class LegacyDepartures {
		private final Map<UUID, long[]> departures = new HashMap<>();

		void put(UUID entity, int sectionX, int sectionZ) {
			departures.put(entity, new long[]{sectionX, sectionZ});
		}

		long[] take(UUID entity) {
			return departures.remove(entity);
		}
	}

	/** The tick-source map as it was: a {@code WeakHashMap} behind a synchronized wrapper. Before figure only. */
	private static final class LegacyTickSources {
		private final Map<Object, Identifier> sources = Collections.synchronizedMap(new WeakHashMap<>());

		void register(Object levelTicks, Identifier dimension) {
			sources.put(levelTicks, dimension);
		}

		Identifier lookup(Object levelTicks) {
			return sources.get(levelTicks);
		}
	}
}
