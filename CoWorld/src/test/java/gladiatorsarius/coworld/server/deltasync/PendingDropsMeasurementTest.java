package gladiatorsarius.coworld.server.deltasync;

import gladiatorsarius.coworld.common.hash.PlainSlotState;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer.ChunkKey;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What one server tick pays to age the forwarded breaks nobody has confirmed yet.
 *
 * <p>{@link PendingDrops#expire} runs once per tick. It used to walk every queued break of every chunk, and a chunk's
 * queue is appended in the order the breaks were recorded, so the oldest break of a chunk is its head: a break still
 * inside its life means every break behind it is too, and the sweep can stop at that chunk. The change makes the tick
 * pay one comparison per chunk holding a break instead of one per break, and this harness measures the sweep that used
 * to walk against the sweep that stops at the head.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*PendingDropsMeasurementTest*'}. The
 * previous sweep is kept here as the before figure, so the comparison is reproducible from the repository; the
 * workloads alternate inside each sample so a slow stretch of the machine lands on both, and the median of the samples
 * is the figure reported. The assertions are the answers the queue has to give - a sweep inside every life drops
 * nothing, and the sweep the timeouts name drops everything - so a slow machine cannot fail the test.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class PendingDropsMeasurementTest {
    private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
    private static final UUID PLAYER = UUID.fromString("0b9d4c1e-4a3f-4a63-9c2b-1d2e3f405060");
    private static final PlainSlotState STONE = new PlainSlotState("minecraft:stone");
    private static final int CHUNKS = 512;
    private static final int PER_CHUNK = PendingDrops.MAX_PER_CHUNK;
    private static final long NOW = 1_000_000L;
    private static final int WARMUP = 2_000;
    private static final int OPS = 2_000;
    private static final int SAMPLES = 7;

    @Test
    void aTickInsideEveryLifeAndTheTickTheTimeoutsName() {
        var drops = new PendingDrops();
        var legacy = new LegacyQueue();
        for (int chunk = 0; chunk < CHUNKS; chunk++) {
            var key = new ChunkKey(WORLD, new ChunkPos(chunk, chunk * 7));
            var position = new BlockPos(chunk * 16 + 1, 64, chunk * 7 * 16 + 1);
            for (int entry = 0; entry < PER_CHUNK; entry++) {
                long recorded = NOW - 1 - entry;
                drops.broke(PLAYER, WORLD, position, STONE, recorded);
                legacy.add(key, PLAYER, STONE, recorded);
            }
        }
        assertEquals(CHUNKS * PER_CHUNK, drops.size(), "every break is queued before the sweep");

        Runnable before = () -> legacy.expire(NOW);
        Runnable after = () -> drops.expire(NOW);
        List<Long> beforeNanos = new ArrayList<>();
        List<Long> afterNanos = new ArrayList<>();
        run(before, WARMUP);
        run(after, WARMUP);
        for (int sample = 0; sample < SAMPLES; sample++) {
            measure(before, beforeNanos);
            measure(after, afterNanos);
        }
        long b = median(beforeNanos);
        long a = median(afterNanos);
        System.out.printf("drop sweep over %d breaks in %d chunks: %.1f to %.1f ns/tick "
            + "(median of %d interleaved samples, %d ops each)%n", CHUNKS * PER_CHUNK, CHUNKS, b / (double) OPS,
            a / (double) OPS, SAMPLES, OPS);

        assertEquals(CHUNKS * PER_CHUNK, drops.size(), "a sweep inside every life drops nothing");
        assertEquals(legacy.size(), drops.size(), "both sweeps keep the same breaks");
        drops.expire(NOW + PendingDrops.TTL_TICKS + 1);
        legacy.expire(NOW + PendingDrops.TTL_TICKS + 1);
        assertEquals(0, drops.size(), "the sweep the timeouts name drops every break");
        assertEquals(legacy.size(), drops.size(), "both sweeps drop the same breaks");
    }

    private static void measure(Runnable work, List<Long> nanos) {
        long started = System.nanoTime();
        run(work, OPS);
        nanos.add(System.nanoTime() - started);
    }

    private static void run(Runnable work, int ops) {
        for (int index = 0; index < ops; index++) work.run();
    }

    private static long median(List<Long> values) {
        var sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }

    /** The sweep this change replaces, kept as the before figure. */
    private static final class LegacyQueue {
        private record Broken(UUID player, PlainSlotState state, long recordedAt) {
        }

        private final Map<ChunkKey, Deque<Broken>> waiting = new HashMap<>();

        void add(ChunkKey chunk, UUID player, PlainSlotState state, long now) {
            waiting.computeIfAbsent(chunk, ignored -> new ArrayDeque<>()).addLast(new Broken(player, state, now));
        }

        void expire(long now) {
            waiting.values().forEach(queue -> queue.removeIf(broken -> now - broken.recordedAt() > PendingDrops.TTL_TICKS));
            waiting.values().removeIf(Deque::isEmpty);
        }

        int size() {
            int total = 0;
            for (var queue : waiting.values()) total += queue.size();
            return total;
        }
    }
}
