package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.TpsGuard;
import gladiatorsarius.coworld.server.ownership.CommittedOwnership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.ownership.OwnershipSpine;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What one changed block costs the ownership answer the border path asks for.
 *
 * <p>Every band block change revises its chunk, and revising it stamps the generation the ledger holds it at, so this
 * answer runs once per changed block beside a border. The old shape rendered the dimension identifier and read the
 * ledger on every call; the new one keeps the parsed key and answers owner and generation from one read. Both shapes
 * are measured here on the same path, against the same ledger, so one run carries the before and the after.
 *
 * <p>Timings are printed, not asserted, exactly like {@code BandChangeTriggerMeasurementTest}: the assertions are the
 * answers the path has to give - both shapes stamp the generation the ledger holds - so a slow machine cannot fail the
 * test.
 */
class CommittedOwnershipMeasurementTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final int WARMUP = 100_000;
    private static final int ITERATIONS = 2_000_000;
    private static final int ROUNDS = 10;
    private static final Chunk TRACKED = new Chunk(0, 0);
    private static final ChunkPos TRACKED_POS = new ChunkPos(TRACKED.x(), TRACKED.z());
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);

    @Test
    void measuresTheGenerationAnswerOnTheBandEdgePath() {
        offloadToAlice();
        var parsed = parsingTopology();
        var cached = cachedTopology();

        // Both shapes warm in this JVM, twice each, before any round is timed. Timing them one after the other
        // measured whichever shape ran second against a machine that had already settled, which is not a comparison.
        warm(parsed);
        warm(cached);
        warm(parsed);
        warm(cached);

        int perRound = ITERATIONS / ROUNDS;
        long parsedNanos = 0;
        long cachedNanos = 0;
        var rounds = new StringBuilder();
        for (int round = 0; round < ROUNDS; round++) {
            // The order alternates per round, so a drift in machine state lands on both shapes instead of on whichever
            // one is timed second every time.
            long parsedBlock;
            long cachedBlock;
            if (round % 2 == 0) {
                parsedBlock = block(parsed, perRound);
                cachedBlock = block(cached, perRound);
            } else {
                cachedBlock = block(cached, perRound);
                parsedBlock = block(parsed, perRound);
            }
            parsedNanos += parsedBlock;
            cachedNanos += cachedBlock;
            rounds.append(String.format("  round %d: parse %d ns/op, cached %d ns/op%n", round + 1,
                parsedBlock / perRound, cachedBlock / perRound));
        }
        System.out.print(rounds);
        System.out.printf(
            "band edge ownership answer: per-call parse %d ns/op, cached key and one read %d ns/op, over %d rounds of "
                + "%d iterations each, order alternating%n", parsedNanos / ITERATIONS, cachedNanos / ITERATIONS, ROUNDS,
            perRound);

        assertEquals(1L, parsed.revision(DIMENSION, TRACKED).generation(),
            "the shape that renders the key on every call stamps the generation the ledger holds");
        assertEquals(1L, cached.revision(DIMENSION, TRACKED).generation(),
            "the shape that keeps the key stamps the same generation");
    }

    /** The shape this replaced: the dimension rendered and the ledger read on every call. */
    private BorderTopology parsingTopology() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
        topology.generation((dimension, chunk) -> {
            var key = Identifier.tryParse(dimension);
            return key == null ? 0L : ledger.ownership(key, new ChunkPos(chunk.x(), chunk.z())).generation();
        });
        topology.observe(DIMENSION, MIN_Y, HEIGHT, TRACKED);
        return topology;
    }

    /** The shape this adds: one answer, and the parsed key kept across calls. */
    private BorderTopology cachedTopology() {
        var topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
        var committed = new CommittedOwnership(() -> new OwnershipSpine(ledger, new ClaimArbiter(4, 12),
            new TpsGuard(10, 100)));
        topology.generation(committed::generation);
        topology.observe(DIMENSION, MIN_Y, HEIGHT, TRACKED);
        return topology;
    }

    /** One revised band block per iteration, which is where the answer is asked for in production. */
    private static void warm(BorderTopology topology) {
        var driver = driver(topology);
        for (int iteration = 0; iteration < WARMUP; iteration++) {
            driver.revise(DIMENSION, TRACKED);
        }
    }

    private static long block(BorderTopology topology, int iterations) {
        var driver = driver(topology);
        long started = System.nanoTime();
        for (int iteration = 0; iteration < iterations; iteration++) {
            driver.revise(DIMENSION, TRACKED);
        }
        return System.nanoTime() - started;
    }

    private static BorderBandCaptureDriver driver(BorderTopology topology) {
        return new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.<Summary>empty());
    }

    private void offloadToAlice() {
        var unit = new TransferUnit(WORLD, Set.of(TRACKED_POS));
        var offer = ledger.offer(unit, INSTANCE, ALICE, TICK).orElseThrow();
        assertTrue(ledger.ready(offer, ALICE, boundary(unit, 0), TICK + 1));
        assertTrue(ledger.requestStop(offer, true, TICK + 2));
        var stopped = new FinalState(Map.of(TRACKED_POS, 0L), boundary(unit, 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, TICK + 3));
        ledger.destinationInstalled(offer, ALICE, stopped, TICK + 3).orElseThrow();
    }

    private static OwnershipLedger.Boundary boundary(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(position -> position, position -> new Frontier(completed, completed))));
    }
}
