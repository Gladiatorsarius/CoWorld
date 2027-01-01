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
 * <p>What the numbers have to be worth: the path is warmed before anything is timed, the slice is read from a tick in
 * the middle of the pass rather than the first one, nothing inside a timed region walks the tracked set (the count is
 * checked between ticks, outside the clock), and the whole-set side does everything main's pass did for a chunk - the
 * revision read, the re-stamp, and the mark a moved chunk takes. Timings are printed, not asserted, like
 * {@code BandChangeTriggerMeasurementTest}: the assertions are the answers the pass has to give, so a slow machine
 * cannot fail the test. The numbers reach the run log because the {@code test} task shows what a test writes.
 */
class SweepBudgetMeasurementTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final String WARM = "test:warm";
    private static final Identifier WARM_WORLD = Identifier.parse(WARM);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final int TRACKED = 2000;
    private static final int MAX_TICKS = 400;
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.<Summary>empty());

    @Test
    void measuresATickInTheMiddleOfThePassAndThePassItBelongsTo() {
        var chunks = trackedAndOffloaded(DIMENSION, WORLD);

        var perTick = new long[MAX_TICKS];
        int ticks = 0;
        while (ticks < MAX_TICKS) {
            long started = System.nanoTime();
            driver.tick(null);
            perTick[ticks++] = System.nanoTime() - started;
            // Between ticks, outside every timed region: a scan of the tracked set per iteration is what the first
            // version of this measurement timed, and it was the scan that dominated the total, not the pass.
            if (restamped(DIMENSION, chunks) == TRACKED) {
                break;
            }
        }
        assertEquals(TRACKED, restamped(DIMENSION, chunks), "the pass finishes the set it started, a slice a tick");
        assertTrue(ticks > 2, "the pass took more than two ticks, so a tick in the middle exists");

        // The first tick is the cold one: class loading and first-time JIT, 33 us a chunk against 0.47 warm. It is
        // reported apart and left out of the mean, and the slice is a tick from the middle of the pass.
        long cold = perTick[0];
        long mid = perTick[ticks / 2];
        long warmTotal = 0;
        for (int tick = 1; tick < ticks; tick++) {
            warmTotal += perTick[tick];
        }
        long warmMean = warmTotal / (ticks - 1);

        System.out.printf("ownership sweep over %d tracked chunks: a tick in the middle of the pass %d ns, "
                + "the warm mean of %d ticks %d ns, the whole pass over %d ticks %d ns, the first (cold) tick %d ns%n",
            TRACKED, mid, ticks - 1, warmMean, ticks, warmTotal + cold, cold);
    }

    @Test
    void measuresTheWholeTrackedSetInOneTick() {
        // The path is warmed on one dimension's worth of chunks and timed on another, because a second pass over the
        // same chunks would re-stamp nothing and time nothing.
        var warm = trackedAndOffloaded(WARM, WARM_WORLD);
        for (var chunk : warm) {
            sweepOnce(WARM, chunk);
        }
        var chunks = trackedAndOffloaded(DIMENSION, WORLD);

        long started = System.nanoTime();
        for (var chunk : chunks) {
            sweepOnce(DIMENSION, chunk);
        }
        long wholeSet = System.nanoTime() - started;

        assertEquals(TRACKED, restamped(DIMENSION, chunks), "the whole tracked set re-stamped in one tick");
        System.out.printf("ownership sweep over %d tracked chunks: the whole set in one tick %d ns%n", TRACKED,
            wholeSet);
    }

    /** Everything main's pass did for one chunk: read its revision, re-stamp it, and mark what the re-stamp dropped. */
    private void sweepOnce(String dimension, Chunk chunk) {
        var before = topology.revision(dimension, chunk);
        var revision = topology.ownershipMoved(dimension, chunk);
        if (before != null && !before.equals(revision)) {
            driver.markDirty(dimension, chunk);
        }
    }

    /** Two thousand tracked chunks, spaced so no two share a boundary, handed to a source session in one commit. */
    private List<Chunk> trackedAndOffloaded(String dimension, Identifier key) {
        topology.ownedElsewhere((asked, chunk) ->
                ledger.ownership(Identifier.parse(asked), new ChunkPos(chunk.x(), chunk.z())).owner()
                        instanceof SubServer);
        topology.generation((asked, chunk) ->
                ledger.ownership(Identifier.parse(asked), new ChunkPos(chunk.x(), chunk.z())).generation());
        driver.commits(ledger::commits);
        var chunks = new ArrayList<Chunk>(TRACKED);
        for (int index = 0; index < TRACKED; index++) {
            var chunk = new Chunk(index * 4, 0);
            chunks.add(chunk);
            driver.observe(dimension, MIN_Y, HEIGHT, chunk);
        }
        offload(key, chunks);
        return chunks;
    }

    private long restamped(String dimension, List<Chunk> chunks) {
        return chunks.stream().filter(chunk -> topology.revision(dimension, chunk).generation() == 1L).count();
    }

    private void offload(Identifier key, List<Chunk> chunks) {
        var unit = new TransferUnit(key, chunks.stream().map(chunk -> new ChunkPos(chunk.x(), chunk.z()))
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
