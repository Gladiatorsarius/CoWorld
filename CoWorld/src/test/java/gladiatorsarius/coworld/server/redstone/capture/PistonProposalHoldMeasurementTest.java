package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.VanillaPistonMoveFootprint;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold.Held;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What one server tick pays for the piston hold when nothing in it can have expired.
 *
 * <p>{@link PistonProposalHold#advance} runs once per tick and used to walk all three of its maps every tick, allocate a
 * set for the boundaries it released and a bitset per proven boundary's list, whether or not a single deadline had
 * passed. Every entry is kept with a deadline it never moves from, so a tick below the smallest deadline has nothing to
 * do: the change is a bound the hold keeps, and this harness measures the tick that used to walk against the tick that
 * compares.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests
 * '*PistonProposalHoldMeasurementTest*'}. The previous ageing is kept here as the before figure, so the comparison is
 * reproducible from the repository; the workloads alternate inside each sample so a slow stretch of the machine lands
 * on both, and the median of the samples is the figure reported. The assertions are the answers the hold has to give -
 * a tick below every deadline releases nothing and drops nothing - so a slow machine cannot fail the test.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class PistonProposalHoldMeasurementTest {
    private static final String DIMENSION = "test:world";
    private static final int BOUNDARIES = 200;
    private static final int WARMUP = 100_000;
    private static final int OPS = 200_000;
    private static final int SAMPLES = 7;

    @AfterEach
    void clearHold() {
        PistonProposalHold.clear();
    }

    @Test
    void aTickBelowEveryDeadline() {
        long now = 1_000L;
        var hold = new PistonProposalHold();
        PistonProposalHold.install(hold);
        var legacy = new LegacyAgeing();
        for (int index = 0; index < BOUNDARIES; index++) {
            Boundary boundary = boundary(index);
            PistonProposalHold.proven(DIMENSION, footprint(boundary), now);
            legacy.proven(new Held(DIMENSION, boundary), now + PistonProposalHold.PROPOSAL_TICKS);
        }

        Runnable before = () -> legacy.advance(now);
        Runnable after = () -> hold.advance(now);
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
        System.out.printf("piston hold ageing below every deadline: %.1f to %.1f ns/tick over %d boundaries "
            + "(median of %d interleaved samples, %d ops each)%n", b / (double) OPS, a / (double) OPS, BOUNDARIES,
            SAMPLES, OPS);

        assertTrue(a <= b, "the tick that compares cannot cost more than the tick that walks");
        assertEquals(0, hold.advance(now).size(), "nothing is due, so nothing is released");
        assertEquals(1, PistonProposalHold.proposalsFor(DIMENSION, boundary(0)).size(),
            "a tick below the deadline keeps every proposal readable");
        hold.advance(now + PistonProposalHold.PROPOSAL_TICKS);
        assertTrue(PistonProposalHold.proposalsFor(DIMENSION, boundary(0)).isEmpty(),
            "the tick the deadline names still drops the proposal it kept");
    }

    private static Boundary boundary(int index) {
        return new Boundary(new Chunk(index, 0), new Chunk(index, 1));
    }

    private static VanillaPistonMoveFootprint.Footprint footprint(Boundary boundary) {
        return new VanillaPistonMoveFootprint.Footprint(new Position(0, 64, 0), new Position(1, 64, 0), List.of(),
            List.of(), Map.of(boundary, Set.of(new Position(0, 64, 0))));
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

    /** The ageing this change replaces, kept as the before figure. */
    private static final class LegacyAgeing {
        private record Proven(long until) {
        }

        private final Map<Held, Long> held = new HashMap<>();
        private final Map<Held, List<Proven>> proven = new HashMap<>();
        private final Map<Held, Long> overflowed = new HashMap<>();

        void proven(Held key, long until) {
            proven.computeIfAbsent(key, ignored -> new ArrayList<>()).add(new Proven(until));
        }

        void advance(long now) {
            proven.entrySet().removeIf(entry -> {
                entry.getValue().removeIf(proposal -> proposal.until() <= now);
                return entry.getValue().isEmpty();
            });
            var released = new LinkedHashSet<Held>();
            for (var entry : held.entrySet()) {
                if (entry.getValue() <= now) released.add(entry.getKey());
            }
            held.entrySet().removeIf(entry -> entry.getValue() <= now);
            for (var entry : overflowed.entrySet()) {
                if (entry.getValue() <= now) released.add(entry.getKey());
            }
            overflowed.entrySet().removeIf(entry -> entry.getValue() <= now);
            if (!released.isEmpty()) List.copyOf(released);
        }
    }
}
