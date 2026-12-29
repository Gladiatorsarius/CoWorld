package gladiatorsarius.coworld.server.sync;

import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Before/after harness for the per-tick walk over every tracked chunk: the loop that looked each chunk up in its own
 * tracked set and recorded a fresh boundary record, against the loop that walks the set's entries and moves the
 * boundary in place.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*ServerChunkTickWalkMeasurementTest*'}.
 * The before figure is a copy of the implementation the change replaced, kept here so it is reproducible from the
 * repository; the after figure is the production path. The allocation figures come from
 * {@code ThreadMXBean.getCurrentThreadAllocatedBytes} around the measured loop, so a record the old path built per
 * tracked chunk per tick shows up as bytes per operation.
 *
 * <p>One operation is one tracked chunk's tick, and one round is one server tick over all {@value #CHUNKS} tracked
 * chunks. The changed case marks one chunk outside the timed region, so both sides pay the same marking cost.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class ServerChunkTickWalkMeasurementTest {
	private static final int CHUNKS = 4096;
	private static final int ROUNDS = 2_000;
	private static final int WARMUP = 300;
	private static final Identifier DIMENSION = Identifier.fromNamespaceAndPath("minecraft", "overworld");
	private static final UUID SESSION = new UUID(0L, 4711L);
	private static final com.sun.management.ThreadMXBean BEAN =
		(com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

	@AfterEach
	void clearInstalled() {
		ServerChunkMarks.clear();
	}

	@Test
	void thePerTickWalkOverEveryTrackedChunk() {
		ChunkHashComparer.ChunkKey[] chunks = chunks();
		var legacyMarks = new ServerChunkMarks();
		var legacy = new LegacyTracking(legacyMarks);
		for (ChunkHashComparer.ChunkKey chunk : chunks) legacy.track(chunk);
		var marks = new ServerChunkMarks();
		var versions = new ServerChunkVersions();
		var tracking = new ServerChunkTracking(versions, marks, CHUNKS * 2);
		for (ChunkHashComparer.ChunkKey chunk : chunks) tracking.track(chunk, SESSION, 0L);

		long[] legacyTick = {1L};
		long[] tick = {1L};
		for (int round = 0; round < WARMUP; round++) {
			legacy.tickAll(legacyTick[0]++);
			tracking.tickAll(tick[0]++);
		}

		Measured before = measure(() -> legacy.tickAll(legacyTick[0]++));
		Measured after = measure(() -> tracking.tickAll(tick[0]++));
		report("quiet tracked chunk", before, after);

		long[] legacyMarkedTick = {10_000_000L};
		long[] markedTick = {10_000_000L};
		Measured beforeChanged = markThenMeasure(
			() -> legacyMarks.mark(chunks[0], ServerChunkMarks.Family.BLOCK),
			() -> legacy.tickAll(legacyMarkedTick[0]++));
		Measured afterChanged = markThenMeasure(
			() -> marks.mark(chunks[0], ServerChunkMarks.Family.BLOCK),
			() -> tracking.tickAll(markedTick[0]++));
		report("one changed in the set", beforeChanged, afterChanged);
	}

	/** One round is one tick with a single chunk marked, so the marking is paid outside the timed region by both. */
	private static Measured markThenMeasure(Runnable mark, Runnable body) {
		long bytes = 0;
		long nanos = 0;
		for (int round = 0; round < ROUNDS; round++) {
			mark.run();
			long allocatedBefore = BEAN.getCurrentThreadAllocatedBytes();
			long start = System.nanoTime();
			body.run();
			nanos += System.nanoTime() - start;
			bytes += BEAN.getCurrentThreadAllocatedBytes() - allocatedBefore;
		}
		return new Measured(nanos, bytes);
	}

	private static ChunkHashComparer.ChunkKey[] chunks() {
		ChunkHashComparer.ChunkKey[] chunks = new ChunkHashComparer.ChunkKey[CHUNKS];
		for (int index = 0; index < CHUNKS; index++) {
			chunks[index] = new ChunkHashComparer.ChunkKey(DIMENSION, new ChunkPos(index & 63, index >> 6));
		}
		return chunks;
	}

	private record Measured(long nanos, long bytes) { }

	private static Measured measure(Runnable body) {
		long bytes = BEAN.getCurrentThreadAllocatedBytes();
		long start = System.nanoTime();
		for (int round = 0; round < ROUNDS; round++) body.run();
		long nanos = System.nanoTime() - start;
		return new Measured(nanos, BEAN.getCurrentThreadAllocatedBytes() - bytes);
	}

	/** Per tracked chunk per tick, which is what one operation is. */
	private static void report(String what, Measured before, Measured after) {
		double operations = (double) ROUNDS * CHUNKS;
		System.out.printf("%-22s before %6.1f ns/tick %4.0f B, after %6.1f ns/tick %4.0f B, %.2fx%n", what,
			before.nanos() / operations, before.bytes() / operations,
			after.nanos() / operations, after.bytes() / operations,
			(double) before.nanos() / Math.max(1L, after.nanos()));
	}

	/**
	 * The per-tick walk as it was: every tracked chunk looked up in the tracked set, its marks consumed, and its
	 * boundary recorded as a fresh record on every tick that changed nothing.
	 */
	private static final class LegacyTracking {
		private final Map<ChunkHashComparer.ChunkKey, UUID> sessions = new HashMap<>();
		private final Map<ChunkHashComparer.ChunkKey, ServerChunkVersions.Boundary> boundaries = new HashMap<>();
		private final ServerChunkMarks marks;

		private LegacyTracking(ServerChunkMarks marks) {
			this.marks = marks;
		}

		void track(ChunkHashComparer.ChunkKey chunk) {
			boundaries.put(chunk, new ServerChunkVersions.Boundary(0L, 0L));
			marks.watch(chunk);
			sessions.put(chunk, SESSION);
		}

		void tickAll(long completedTick) {
			for (var chunk : sessions.keySet()) tick(chunk, completedTick);
		}

		private void tick(ChunkHashComparer.ChunkKey chunk, long completedTick) {
			if (!sessions.containsKey(chunk)) return;
			if (!marks.takeChanged(chunk)) {
				unchanged(chunk, completedTick);
				return;
			}
			advance(chunk, completedTick);
		}

		private void advance(ChunkHashComparer.ChunkKey chunk, long completedTick) {
			var current = boundaries.get(chunk);
			if (current == null || completedTick <= current.completedTick()) return;
			boundaries.put(chunk, new ServerChunkVersions.Boundary(completedTick, current.version() + 1));
		}

		private void unchanged(ChunkHashComparer.ChunkKey chunk, long completedTick) {
			var current = boundaries.get(chunk);
			if (current == null || completedTick <= current.completedTick()) return;
			boundaries.put(chunk, new ServerChunkVersions.Boundary(completedTick, current.version()));
		}
	}
}
