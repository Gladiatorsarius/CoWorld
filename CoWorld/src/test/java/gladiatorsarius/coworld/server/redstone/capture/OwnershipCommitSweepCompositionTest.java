package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A chunk whose committed generation moved is re-stamped by the capture pass itself, without anything in the level
 * marking its boundaries.
 *
 * <p>Ownership moves without a block changing: a handover commits, or a session's chunks come home when it disconnects,
 * and nothing marks a boundary for it. Before the sweep the topology kept the band the previous owner left, every
 * decision about that chunk was refused as a stale sample, and a chunk whose boundaries nothing else marked kept that
 * stale revision for the life of the server.
 */
class OwnershipCommitSweepCompositionTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final Boundary BORDER = new Boundary(WEST, EAST);
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT, Map.of())));

    @Test
    void aCommittedHandoverReStampsAndQueuesAChunkNothingMarked() {
        wire();
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));
        var tracked = topology.revision(DIMENSION, EAST);
        assertNotNull(tracked);
        assertEquals(0L, tracked.generation(), "the chunk was tracked before it ever moved");

        offloadEastToAlice();
        driver.tick(null);

        assertEquals(1L, topology.revision(DIMENSION, EAST).generation(),
            "the pass re-stamped the chunk the ledger moved, with nothing in the level marking it");
        var reread = topology.summary(DIMENSION, BORDER, EAST);
        assertNotNull(reread, "the boundary the re-stamp dropped was queued and read again");
        assertEquals(1L, reread.revision().generation(), "the band was read at the generation the ledger granted");
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));
    }

    @Test
    void aPassWithNothingCommittedReStampsNothing() {
        wire();
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
        driver.tick(null);
        var before = topology.revision(DIMENSION, EAST);

        driver.tick(null);
        driver.tick(null);

        assertEquals(before, topology.revision(DIMENSION, EAST), "an unchanged commit count costs no revision");
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).owner()
                        instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).generation());
        driver.commits(ledger::commits);
    }

    @Test
    void oneTickReStampsAtMostTheSweepBudget() {
        wire();
        // The chunks are spaced so that no two share a boundary: a boundary with both sides tracked would be marked by
        // the sweep's own re-stamp and read again in the same tick, and a visit re-stamps both of its sides without
        // asking the sweep's budget, because a boundary being read must not wait for the next pass. Spaced this way the
        // sweep is the only thing that re-stamps, so the budget is what this measures.
        var chunks = new java.util.ArrayList<Chunk>();
        for (int x = 0; x < 20; x++) {
            var chunk = new Chunk(x * 4, 0);
            chunks.add(chunk);
            driver.observe(DIMENSION, MIN_Y, HEIGHT, chunk);
        }
        driver.tick(null);
        assertTrue(topology.tracked(DIMENSION).isEmpty(), "no two tracked chunks share a boundary");
        offload(chunks);

        driver.tick(null);
        long restamped = restamped(chunks);
        assertTrue(restamped > 0, "the commit the sweep noticed re-stamps chunks in the tick that noticed it");
        assertTrue(restamped <= BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK,
            "one tick spends the sweep budget, not the whole tracked world");

        driver.tick(null);
        assertEquals(chunks.size(), restamped(chunks), "the pass resumes on the next tick and finishes the set");
    }

    private long restamped(java.util.List<Chunk> chunks) {
        return chunks.stream().filter(chunk -> topology.revision(DIMENSION, chunk).generation() == 1L).count();
    }
    @Test
    void aChunkTrackedDuringAPassIsSweptByTheNextPass() {
        wire();
        var chunks = spaced(20, DIMENSION);
        offloadIn(WORLD, chunks, TICK);
        var late = new Chunk(400, 0);

        // A chunk tracked after the pass took its listing, and handed away in the same breath: the pass walking cannot
        // see it, so it sweeps the set it listed, and the commit that moved the new chunk is one that pass did not
        // read. The pass's listing is a copy, which is what makes this the same answer whatever order a map hands
        // chunks back in.
        var armed = new boolean[]{true};
        topology.generation((dimension, chunk) -> {
            if (armed[0]) {
                armed[0] = false;
                driver.observe(DIMENSION, MIN_Y, HEIGHT, late);
                offloadIn(WORLD, java.util.List.of(late), TICK + 10);
            }
            return ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).generation();
        });

        driver.tick(null);
        assertEquals(2L, ledger.commits(), "the second commit landed while the pass was walking");
        assertEquals(BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK, restamped(chunks),
            "the pass already walking spends its slice on the set it listed");
        assertEquals(0L, topology.revision(DIMENSION, late).generation(),
            "the chunk tracked after that listing is not swept by the pass already walking");

        driver.tick(null);
        assertEquals(chunks.size(), restamped(chunks), "the pass finishes the set it listed");
        assertEquals(0L, topology.revision(DIMENSION, late).generation(), "and still does not reach the new chunk");

        for (int tick = 0; tick < 4 && topology.revision(DIMENSION, late).generation() == 0L; tick++) {
            driver.tick(null);
        }
        assertEquals(1L, topology.revision(DIMENSION, late).generation(),
            "the commit that landed during the pass starts the next pass, so nothing it moved is left stale");
    }

    @Test
    void theBudgetIsSpentAcrossDimensionsRatherThanPerDimension() {
        wire();
        var first = spaced(12, "test:one");
        var second = spaced(12, "test:two");
        offloadIn(Identifier.parse("test:one"), first, TICK);
        offloadIn(Identifier.parse("test:two"), second, TICK + 10);

        driver.tick(null);
        assertEquals(BorderBandCaptureDriver.SWEEP_CHUNKS_PER_TICK,
            restamped("test:one", first) + restamped("test:two", second),
            "one tick spends the budget across both dimensions");

        driver.tick(null);
        assertEquals(first.size() + second.size(), restamped("test:one", first) + restamped("test:two", second),
            "the next tick finishes both dimensions");
    }

    /** Chunks four apart in one dimension, so no two share a boundary and only the sweep re-stamps them. */
    private List<Chunk> spaced(int count, String dimension) {
        var chunks = new java.util.ArrayList<Chunk>(count);
        for (int index = 0; index < count; index++) {
            var chunk = new Chunk(index * 4, 0);
            chunks.add(chunk);
            driver.observe(dimension, MIN_Y, HEIGHT, chunk);
        }
        return chunks;
    }

    private long restamped(String dimension, java.util.List<Chunk> chunks) {
        return chunks.stream().filter(chunk -> topology.revision(dimension, chunk).generation() == 1L).count();
    }

    private void offloadIn(Identifier dimension, java.util.List<Chunk> chunks, long at) {
        var unit = new TransferUnit(dimension, chunks.stream()
                .map(chunk -> new ChunkPos(chunk.x(), chunk.z())).collect(Collectors.toSet()));
        var offer = ledger.offer(unit, INSTANCE, ALICE, at).orElseThrow();
        assertTrue(ledger.ready(offer, ALICE, boundary(unit, 0), at + 1));
        assertTrue(ledger.requestStop(offer, true, at + 2));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(position -> position,
            position -> 0L)), boundary(unit, 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, at + 3));
        ledger.destinationInstalled(offer, ALICE, stopped, at + 3).orElseThrow();
    }

    private void offload(java.util.List<Chunk> chunks) {
        offloadIn(WORLD, chunks, TICK);
    }

    private void offloadEastToAlice() {
        var unit = unit(EAST);
        var offer = ledger.offer(unit, INSTANCE, ALICE, TICK).orElseThrow();
        assertTrue(ledger.ready(offer, ALICE, boundary(unit, 0), TICK + 1));
        assertTrue(ledger.requestStop(offer, true, TICK + 2));
        var stopped = new FinalState(Map.of(pos(EAST), 0L), boundary(unit, 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, TICK + 3));
        ledger.destinationInstalled(offer, ALICE, stopped, TICK + 3).orElseThrow();
    }

    private static OwnershipLedger.Boundary boundary(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(position -> position, position -> new Frontier(completed, completed))));
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(OwnershipCommitSweepCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
