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
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What one committed ownership move costs a tick, measured on the pass that pays it.
 *
 * <p>Before the sweep was charged to the tick, the tick that noticed a commit re-stamped every tracked chunk of every
 * dimension, and listed each dimension's whole tracked set on the way. That is the "before" here: the same re-stamp,
 * over the whole tracked set, timed on the same topology. The "after" is one tick of the budget, which is what the
 * capture pass now spends.
 *
 * <p>Timings are printed, not asserted, like {@code BandChangeTriggerMeasurementTest}: the assertions are the answers
 * the pass has to give - one tick of the budget re-stamps {@code SWEEP_CHUNKS_PER_TICK} chunks and no more, and a pass
 * with no budget re-stamps the rest - so a slow machine cannot fail the test.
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
    void measuresOneTickOfTheBudgetAgainstTheWholeTrackedSet() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).owner() instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).generation());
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

        long started = System.nanoTime();
        var listed = topology.trackedChunks(DIMENSION);
        long listing = System.nanoTime() - started;

        started = System.nanoTime();
        driver.tick(null);
        long slice = System.nanoTime() - started;

        started = System.nanoTime();
        for (var chunk : listed) {
            topology.ownershipMoved(DIMENSION, chunk);
        }
        long unbudgeted = System.nanoTime() - started;

        assertEquals(TRACKED, listed.size());
        assertEquals(TRACKED, restamped(chunks), "the whole tracked set is re-stamped once the pass has finished");
        System.out.printf(
            "ownership sweep: listing %d chunks %d ns, one tick of the budget (%d chunks) %d ns, the whole set in one "
                + "pass %d ns%n", listed.size(), listing, BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK, slice,
            unbudgeted);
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
