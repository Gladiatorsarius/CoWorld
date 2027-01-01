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
 * <p>Neither number is about the copy of the tracked set: the base copied that set into a {@code Set} and the pass
 * copies it into a {@code List}, one copy either way, which measures as noise. The number this change is about is the
 * slice. The tick that noticed a commit used to re-stamp every tracked chunk of every dimension; it now re-stamps
 * {@link BorderBandCaptureDriver#SWEEP_CHUNKS_PER_TICK} of them and resumes on the next tick.
 *
 * <p>Timings are printed, not asserted, like {@code BandChangeTriggerMeasurementTest}: the assertions are the answers
 * the pass has to give, so a slow machine cannot fail the test. The numbers reach the run log because the {@code test}
 * task shows what a test writes.
 */
class SweepBudgetMeasurementTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final int TRACKED = 2000;
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.<Summary>empty());

    @Test
    void measuresOneTickOfTheSliceAndTheRestOfThePass() {
        var chunks = trackedAndOffloaded();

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

        System.out.printf("ownership sweep over %d tracked chunks: one tick of the slice (%d chunks) %d ns, "
                + "the rest of the pass over %d ticks %d ns (%d ns a tick)%n", TRACKED,
            BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK, slice, ticks - 1, rest, rest / Math.max(1, ticks - 1));
    }

    @Test
    void measuresTheWholeTrackedSetInOneTick() {
        var chunks = trackedAndOffloaded();

        // What the tick that noticed the commit cost before this change: the same re-stamp, over the whole tracked set,
        // in that one tick. The capture work that tick also does is unchanged by this change, so it appears on both
        // sides of the comparison and is not measured here.
        long started = System.nanoTime();
        for (var chunk : chunks) {
            topology.ownershipMoved(DIMENSION, chunk);
        }
        long wholeSet = System.nanoTime() - started;

        assertEquals(TRACKED, restamped(chunks), "the whole tracked set re-stamped in one tick");
        System.out.printf("ownership sweep over %d tracked chunks: the whole set in one tick %d ns%n", TRACKED,
            wholeSet);
    }

    /** Two thousand tracked chunks, spaced so no two share a boundary, handed to a source session in one commit. */
    private List<Chunk> trackedAndOffloaded() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).owner()
                        instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).generation());
        driver.commits(ledger::commits);
        var chunks = new ArrayList<Chunk>(TRACKED);
        for (int index = 0; index < TRACKED; index++) {
            var chunk = new Chunk(index * 4, 0);
            chunks.add(chunk);
            driver.observe(DIMENSION, MIN_Y, HEIGHT, chunk);
        }
        offload(chunks);
        return chunks;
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
