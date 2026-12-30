package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Assignment;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.OwnerLookup;
import gladiatorsarius.coworld.server.playerborder.CrossingPredictor.Position;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * What one server tick pays to walk the standing players and read each one's committed authority.
 *
 * <p>{@link PlayerBorderCoordinator#tick} runs once per tick over every standing player, and each player reads the
 * ledger at their own chunk twice: once for the grant and once for the completed tick. The change makes a tracked
 * player keep the ledger's name for their dimension instead of building it every tick, resolves a dimension once
 * instead of once per read, and keeps the assignment it read while the ledger's commit count stands still, so a player
 * who stands still reads the ledger once instead of twice. This harness measures the walk that rebuilt and re-read
 * everything against the walk that does not, for players who stand still and for players who walk.
 *
 * <p>Not part of CI. Run it with {@code COWORLD_PERF=true ./gradlew test --tests '*PlayerBorderTickMeasurementTest*'}.
 * The replaced walk is kept here as the before figure, so the comparison is reproducible from the repository; the
 * workloads alternate inside each sample so a slow stretch of the machine lands on both, and the median of the samples
 * is the figure reported. The assertions are the answers the walk has to give - both walks track every player, agree
 * on each player's authority, and decide no crossing - so a slow machine cannot fail the test.
 */
@EnabledIfEnvironmentVariable(named = "COWORLD_PERF", matches = "true")
class PlayerBorderTickMeasurementTest {
    private static final Identifier WORLD = Identifier.parse("minecraft:overworld");
    private static final int PLAYERS = 64;
    private static final int PREDICTION_TICKS = 20;
    private static final int WARMUP = 2_000;
    private static final int TICKS = 2_000;
    private static final int SAMPLES = 7;

    /** The levels the server's resolver answers from: one dimension, exactly as a running server has. */
    private static final Map<ResourceKey<?>, Object> LEVELS = new HashMap<>();

    static {
        LEVELS.put(ResourceKey.create(Registries.DIMENSION, WORLD), "overworld");
    }

    @Test
    void aTickOverStandingPlayersAndOverWalkingPlayers() {
        var ledger = new OwnershipLedger(100);
        var still = new Scenario(ledger, false);
        var moving = new Scenario(ledger, true);
        still.measure();
        moving.measure();
        still.assertBothWalksAgree();
        moving.assertBothWalksAgree();
    }

    /** The resolver the server passes the coordinator: parse the name, build the level key, look the level up. */
    private static Identifier knownDimension(String key) {
        var dimension = Identifier.tryParse(key);
        if (dimension == null) return null;
        return LEVELS.get(ResourceKey.create(Registries.DIMENSION, dimension)) == null ? null : dimension;
    }

    private static void run(Runnable work, int ticks) {
        for (int index = 0; index < ticks; index++) work.run();
    }

    private static long median(List<Long> values) {
        var sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        return sorted.get(sorted.size() / 2);
    }

    /** One workload: the players, the two walks over them, and the figures the walk pays per tick. */
    private static final class Scenario {
        private final PlayerBorderCoordinator coordinator;
        private final LegacyWalk legacy;
        private final List<UUID> players = new ArrayList<>();
        private final double[] x = new double[PLAYERS];
        private final double[] z = new double[PLAYERS];
        private final boolean walking;
        private final long[] beforeTick = {0};
        private final long[] afterTick = {0};

        Scenario(OwnershipLedger ledger, boolean walking) {
            this.walking = walking;
            this.coordinator = new PlayerBorderCoordinator(ledger, PlayerBorderTickMeasurementTest::knownDimension,
                PREDICTION_TICKS);
            this.legacy = new LegacyWalk(ledger, PlayerBorderTickMeasurementTest::knownDimension, PREDICTION_TICKS);
            for (int index = 0; index < PLAYERS; index++) {
                players.add(new UUID(0x5EED0000L + index, 0xB0A2D0000L + index));
                // Spread out so no two players share a chunk.
                x[index] = (index % 8) * 40.0 + 8.5;
                z[index] = (index / 8) * 40.0 + 8.5;
            }
        }

        void measure() {
            var threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
            long thread = Thread.currentThread().threadId();
            Runnable before = () -> legacy.tick(++beforeTick[0], samples());
            Runnable after = () -> coordinator.tick(++afterTick[0], samples());
            run(before, WARMUP);
            run(after, WARMUP);
            List<Long> beforeNanos = new ArrayList<>();
            List<Long> afterNanos = new ArrayList<>();
            List<Long> beforeBytes = new ArrayList<>();
            List<Long> afterBytes = new ArrayList<>();
            for (int sample = 0; sample < SAMPLES; sample++) {
                measure(before, beforeNanos, threads, thread, beforeBytes);
                measure(after, afterNanos, threads, thread, afterBytes);
            }
            System.out.printf("per-tick walk over %d %s players: %.1f to %.1f ns/tick, %.0f to %.0f B/tick "
                + "(median of %d interleaved samples, %d ticks each)%n", PLAYERS, walking ? "walking" : "standing",
                median(beforeNanos) / (double) TICKS, median(afterNanos) / (double) TICKS,
                median(beforeBytes) / (double) TICKS, median(afterBytes) / (double) TICKS, SAMPLES, TICKS);
        }

        private static void measure(Runnable work, List<Long> nanos, com.sun.management.ThreadMXBean threads,
                                    long thread, List<Long> bytes) {
            long bytesBefore = threads.getThreadAllocatedBytes(thread);
            long started = System.nanoTime();
            run(work, TICKS);
            nanos.add(System.nanoTime() - started);
            bytes.add(threads.getThreadAllocatedBytes(thread) - bytesBefore);
        }

        void assertBothWalksAgree() {
            assertEquals(PLAYERS, coordinator.trackedPlayers(), "the walk tracks every standing player");
            assertEquals(legacy.tracked(), coordinator.trackedPlayers(), "both walks track the same players");
            for (var player : players) {
                assertEquals(legacy.owner(player), coordinator.view(player).authority(),
                    "both walks agree on the committed authority");
                assertNull(coordinator.crossing(player), "a player the ledger never moved decides no crossing");
                assertNull(coordinator.owedTransfer(player), "a player the ledger never moved owes no transfer");
            }
        }

        /** The sample list the server builds for one tick. */
        private List<PlayerBorderCoordinator.Standing> samples() {
            var standing = new ArrayList<PlayerBorderCoordinator.Standing>(players.size());
            for (int index = 0; index < players.size(); index++) {
                if (walking) x[index] += 0.2;
                standing.add(new PlayerBorderCoordinator.Standing(players.get(index), WORLD, x[index], z[index]));
            }
            return standing;
        }
    }

    /** The per-tick walk this change replaces: the name rebuilt per tick, every read resolved and read again. */
    private static final class LegacyWalk {
        private final OwnershipLedger ledger;
        private final Function<String, Identifier> dimensions;
        private final int predictionTicks;
        private final Map<UUID, PlayerAuthorityTracker<OwnershipLedger.Owner>> trackers = new HashMap<>();
        private final Map<UUID, Position> last = new HashMap<>();

        LegacyWalk(OwnershipLedger ledger, Function<String, Identifier> dimensions, int predictionTicks) {
            this.ledger = ledger;
            this.dimensions = dimensions;
            this.predictionTicks = predictionTicks;
        }

        void tick(long tick, List<PlayerBorderCoordinator.Standing> standing) {
            for (var sample : standing) {
                var position = new Position(sample.dimension().toString(), sample.x(), sample.z());
                var previous = last.put(sample.playerId(), position);
                double velocityX = previous == null ? 0 : position.x() - previous.x();
                double velocityZ = previous == null ? 0 : position.z() - previous.z();
                var tracker = trackers.get(sample.playerId());
                if (tracker == null) {
                    var lookup = new LegacyLookup();
                    var committed = lookup.assignmentAt(position.dimension(), position.chunkX(), position.chunkZ());
                    tracker = new PlayerAuthorityTracker<>(committed.owner(), position, tick, predictionTicks, lookup);
                    trackers.put(sample.playerId(), tracker);
                }
                tracker.updateStandby(position, velocityX, velocityZ);
                var start = tracker.tryBeginTick(tick);
                if (start.simulator() == null) continue;
                tracker.completeTick(start.simulator(), tick, position, false);
            }
        }

        int tracked() {
            return trackers.size();
        }

        OwnershipLedger.Owner owner(UUID player) {
            return trackers.get(player).owner();
        }

        /** The lookup this change replaces: every read resolves the name again and reads the ledger again. */
        private final class LegacyLookup implements OwnerLookup<OwnershipLedger.Owner> {
            @Override
            public Assignment<OwnershipLedger.Owner> assignmentAt(String dimension, int chunkX, int chunkZ) {
                var resolved = dimension == null ? null : dimensions.apply(dimension);
                if (resolved == null) {
                    throw new IllegalArgumentException("Unknown or invalid player dimension");
                }
                var committed = ledger.ownership(resolved, new ChunkPos(chunkX, chunkZ));
                return new Assignment<>(committed.owner(), committed.generation());
            }
        }
    }
}
