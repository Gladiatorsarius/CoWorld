package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the ownership sweep costs the tick that pays for it, measured on the pass that pays it.
 *
 * <p>Two numbers, both of them work this change touched. The listing is what a pass pays to walk a dimension: it used
 * to take the topology's copy of the tracked set and then copy it again, and it now keeps the one list it is handed, so
 * the numbers are that second copy against no second copy. The tick is what the pass spends of a tick, which is the
 * bound this change is about.
 *
 * <p>Timings are printed, not asserted, like {@code BandChangeTriggerMeasurementTest}: the assertions are the answers
 * the pass has to give - one tick re-stamps {@link BorderBandCaptureDriver#SWEEP_CHUNKS_PER_TICK} chunks and no more,
 * and the pass finishes the set it started - so a slow machine cannot fail the test. The numbers reach the run log
 * because the {@code test} task shows what a test writes.
 */
class SweepBudgetMeasurementTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final int TRACKED = 2000;
    private static final int ROUNDS = 200;
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    /** Keeps a measurement's result used, so the compiler cannot drop the work it timed. */
    private static long measured;

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.<Summary>empty());

    @Test
    void measuresTheListingAPassPaysForAndTheTickThatPaysIt() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).owner()
                        instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).generation());
        driver.commits(ledger::commits);
        // Spaced so no two chunks share a boundary: the pass's own re-stamp then marks nothing, and what is timed is
        // the sweep and not the capture pass it feeds.
        var chunks = new ArrayList<Chunk>(TRACKED);
        for (int index = 0; index < TRACKED; index++) {
            var chunk = new Chunk(index * 4, 0);
            chunks.add(chunk);
            driver.observe(DIMENSION, MIN_Y, HEIGHT, chunk);
        }
        offload(chunks);

        // The copy this change deletes, against the listing that replaces it: the same dimension, the same chunks, one
        // copy of the tracked set either way.
        long listedTwice = 0;
        long listedOnce = 0;
        for (int round = 0; round < ROUNDS; round++) {
            long started = System.nanoTime();
            var first = topology.trackedChunks(DIMENSION);
            var second = List.copyOf(first);
            listedTwice += System.nanoTime() - started;
            started = System.nanoTime();
            var single = topology.trackedChunks(DIMENSION);
            listedOnce += System.nanoTime() - started;
            measured += second.size() + single.size();
        }

        assertTrue(measured > 0, "the listing answered every chunk both times");

        long started = System.nanoTime();
        driver.tick(null);
        long slice = System.nanoTime() - started;
        assertEquals(BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK, restamped(chunks),
            "one tick re-stamps the sweep's slice and no more");

        started = System.nanoTime();
        int ticks = 1;
        while (restamped(chunks) < TRACKED && ticks < 1000) {
            driver.tick(null);
            ticks++;
        }
        long rest = System.nanoTime() - started;
        assertEquals(TRACKED, restamped(chunks), "the pass finishes the set it started, a slice a tick");

        System.out.printf(
            "ownership sweep over %d tracked chunks: listing them twice %d ns, once %d ns (the copy this change "
                + "deletes %d ns), one tick of the slice (%d chunks) %d ns, the rest of the pass over %d ticks %d ns%n",
            TRACKED, listedTwice / ROUNDS, listedOnce / ROUNDS, (listedTwice - listedOnce) / ROUNDS,
            BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK, slice, ticks - 1, rest);
    }

    private long restamped(List<Chunk> chunks) {
        return chunks.stream().filter(chunk -> topology.revision(DIMENSION, chunk).generation() == 1L).count();
    }

    private void offload(List<Chunk> chunks) {
        var unit = new TransferUnit(WORLD, chunks.stream().map(chunk -> new ChunkPos(chunk.x(), chunk.z()))
                .collect(Collectors.toSet()));
        var offer = ledger.offer(unit, INSTANCE, ALICE, TICK).orElseThrow();
        assertTrue(ledger.ready(offer, ALICE, boundary(unit, 0), TICK + 1));
        assertTrue(ledger.requestStop(offer, true, TICK + 2));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(position -> position,
            position -> 0L)), boundary(unit, 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, TICK + 3));
        ledger.destinationInstalled(offer, ALICE, stopped, TICK + 3).orElseThrow();
    }

    private static OwnershipLedger.Boundary boundary(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(position -> position, position -> new Frontier(completed, completed))));
    }
}
