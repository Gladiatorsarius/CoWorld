package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationDriver;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Dependency;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Kind;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Node;
import gladiatorsarius.coworld.server.redstone.TestRuleSets;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A change the classifier refuses once is classified again once its bands are read at the generation the ledger now
 * holds.
 *
 * <p>The listener reports a boundary's connectivity exactly once, so a refused sample used to be the end of that set:
 * the change was spent, the bands were never read again, and the joined set stayed across owners. The driver now asks
 * for the boundary's bands to be read again and classifies it once more, a bounded number of times.
 *
 * <p>The refusal here is the production one: the handover of a member commits after its band was accepted and before
 * the decision is taken, so the topology still carries the generation the member was tracked at. The decision is taken
 * through the same entry point the topology's listener calls, with the two accepted bands it would hand over.
 */
class ConsolidationRetryCompositionTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "consolidation-retry", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final Boundary BORDER = new Boundary(WEST, EAST);
    private static final Chunk FAR = new Chunk(2, 0);
    private static final Boundary FAR_BORDER = new Boundary(EAST, FAR);
    private static final Position WEST_PIN = new Position(15, 0, 8);
    private static final Position EAST_PIN = new Position(16, 0, 8);
    private static final Position FAR_PIN = new Position(32, 0, 8);
    /** The last block of the middle chunk, so the far crossing's two nodes are face adjacent like the near one's. */
    private static final Position EAST_FAR_PIN = new Position(31, 0, 8);
    private static final Dependency CROSSING = new Dependency(Kind.UPDATE,
            List.of(Node.block(WEST_PIN), Node.block(EAST_PIN)));
    private static final Dependency CROSSING_FAR = new Dependency(Kind.UPDATE,
            List.of(Node.block(EAST_FAR_PIN), Node.block(FAR_PIN)));
    private static final String LINK = "test:link";
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> {
        if (BORDER.equals(bands.boundary()) && LINK.equals(bands.stateAt(WEST_PIN))) {
            return List.of(CROSSING);
        }
        if (FAR_BORDER.equals(bands.boundary()) && LINK.equals(bands.stateAt(EAST_FAR_PIN))) {
            return List.of(CROSSING_FAR);
        }
        return List.of();
    }));
    private final ConsolidationDriver consolidation = new ConsolidationDriver(ledger, 4);
    private final AtomicInteger recaptures = new AtomicInteger();
    private boolean linked;
    private boolean farLinked;
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT,
                    bandStates(request.chunk(), request.boundary()))));

    /**
     * Both of these are process-wide in production, and a neighbouring class that installed one leaves it pointing at
     * its own graph: a fixture that reads it then classifies a union carrying chunks it never tracked, which is exactly
     * what a batch run showed. The fixture clears them, and gives itself an identity no other redstone class shares, so
     * no registry entry can be handed over either.
     */
    @BeforeEach
    @AfterEach
    void isolate() {
        BandChangeTrigger.clear();
        PistonProposalHold.install(null);
        CoWorldLog.configure("normal");
    }

    @Test
    void aRefusedChangeIsClassifiedAgainOnceItsBandsAreReadAtTheNewGeneration() {
        wire();
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));

        // The wire lands in WEST's band, and EAST's handover commits before the decision is taken: the topology still
        // holds EAST at the generation it was tracked at, which the ledger no longer holds it at.
        linked = true;
        offloadEastToAlice();
        var first = band(BORDER, WEST);
        var second = band(BORDER, EAST);

        consolidation.boundaryChanged(topology, DIMENSION, BORDER, first, second, TICK);

        assertTrue(consolidation.holds().isEmpty(), "the sample is refused while the ledger and the topology disagree");
        assertEquals(1, recaptures.get(), "the refused change asks for its bands to be read again");

        // The read the driver asked for, and then the retry the driver schedules.
        driver.tick(null);
        consolidation.tick(TICK + ConsolidationDriver.RETRY_TICKS);

        assertEquals(1, consolidation.holds().size(), "the retry classifies the change the refusal spent");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    @Test
    void aReservedChangeIsClassifiedAgainOnceTheReservationClears() {
        wire();
        track();
        // The border has to read connected before the handover, or the two chunks are separate components and there is
        // no set to hold: the link is what the passing case sets too, and without it the first change places nothing.
        linked = true;
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));
        offloadEastToAlice();
        // The handover drops EAST's side of the border, so the capture has to read it again at the generation the ledger
        // now holds before anything can be classified. A border that reads resolved is not enough: it can be resolved
        // from a pair the handover has since made stale, and a sample built from that pair is refused STALE.
        awaitCurrentBands(BORDER);

        // The first change holds the set the border joins, so a second change touching those members is refused with
        // RESERVED and names nothing: the reservation is what refused it, and nothing about the evidence is stale.
        consolidation.boundaryChanged(topology, DIMENSION, BORDER, band(BORDER, WEST), band(BORDER, EAST), TICK);
        assertEquals(1, consolidation.holds().size(), "the first change holds the set it named");
        consolidation.boundaryChanged(topology, DIMENSION, BORDER, band(BORDER, WEST), band(BORDER, EAST), TICK);
        assertEquals(0, recaptures.get(), "a reserved sample asks for no re-read: its evidence is current");

        // The reservation runs to the ledger's own deadline, one tick at a time, the way the server ticks.
        step(TICK + 1, TICK + 9);
        assertEquals(1, consolidation.holds().size(), "the reservation is still the answer at its last tick");
        assertEquals(0, recaptures.get(), "waiting on a reservation reads no band");

        step(TICK + 10, TICK + 12);
        assertEquals(1, consolidation.holds().size(), "the set the change named is held again");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
        assertEquals(0, recaptures.get(), "no band was read to get there");
    }

    /** What one captured side carries: the link a border's rule reads, when that border is meant to conduct. */
    private Map<Position, String> bandStates(Chunk chunk, Boundary boundary) {
        if (chunk.equals(WEST) && linked) {
            return Map.of(WEST_PIN, LINK);
        }
        // EAST carries the far crossing's link at the cell that crossing names, which is the last column of EAST and so
        // the only column the far border's band holds. The near border's band is EAST's first column and carries
        // nothing for EAST: its rule reads WEST's side.
        if (chunk.equals(EAST) && farLinked && FAR_BORDER.equals(boundary)) {
            return Map.of(EAST_FAR_PIN, LINK);
        }
        return Map.of();
    }

    @Test
    void aChangeWhoseSideIsUntrackedIsClassifiedOnceItIsTracked() {
        wire();
        track();
        linked = true;
        driver.tick(null);
        offloadEastToAlice();
        awaitCurrentBands(BORDER);
        var west = band(BORDER, WEST);
        var east = band(BORDER, EAST);

        // A side stops being tracked, so the sample cannot be built at all: the change is remembered rather than
        // classified, and nothing is held.
        driver.retire(DIMENSION, EAST);
        consolidation.boundaryChanged(topology, DIMENSION, BORDER, west, east, TICK);
        assertTrue(consolidation.holds().isEmpty(), "no set can be held while a side has no revision");

        // Tracked and read again, the retry classifies it.
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
        awaitCurrentBands(BORDER);
        step(TICK + 1, TICK + 8);

        assertEquals(1, consolidation.holds().size(), "the retry classified the change once the side was back");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    @Test
    void aSetThatGrewPastItsHoldIsReservedWhenTheReservationClears() {
        wire();
        track();
        linked = true;
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));

        // EAST changes hands, so the set the first border joins spans owners and is held as it is.
        offloadEastToAlice();
        driver.tick(null);
        // The same state the reserved case waits for before its first change: the handover leaves EAST's revision at
        // generation 0 while the ledger holds it at 1, and a sample built from that pair is refused STALE_SAMPLE.
        awaitCurrentBands(BORDER);
        consolidation.boundaryChanged(topology, DIMENSION, BORDER, band(BORDER, WEST), band(BORDER, EAST), TICK);
        assertEquals(1, consolidation.holds().size());
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));

        // The third chunk is tracked now, not before: a seam with no verdict in the affected component refuses the
        // replacement, so tracking it earlier would refuse the first change for a reason this case is not about.
        driver.observe(DIMENSION, MIN_Y, HEIGHT, FAR);
        driver.tick(null);

        // The second border starts conducting: the resulting set is all three chunks, and EAST is reserved, so the
        // classifier names nothing and the change is remembered instead.
        farLinked = true;
        topology.revise(DIMENSION, FAR);
        driver.markDirty(DIMENSION, FAR);
        // The same state the reserved case waits for: both sides of this border at the revisions the topology carries,
        // and those revisions at the generations the ledger holds, so the change this case reports is one the
        // classifier can decide.
        awaitCurrentBands(FAR_BORDER);
        assertEquals(3, topology.graph(DIMENSION).component(WEST).chunks().size(), "the far border joined the set");
        // The driver is told about the far change directly, the way this case tells it about the near one. The graph
        // already holds the join, but a re-stamp drops the side statuses and setSetChange only fires for a verdict that
        // differs from a previous one, so nothing notifies the driver of this border.
        consolidation.boundaryChanged(topology, DIMENSION, FAR_BORDER, band(FAR_BORDER, EAST), band(FAR_BORDER, FAR),
            TICK);
        assertEquals(1, consolidation.holds().size(), "the hold is still the one it was");

        // The reservation ends at the ledger's own deadline, tick by tick, and the retry that follows names the grown
        // set. Nothing here jumps past the deadline: that would be a state the server never reaches.
        step(TICK + 1, TICK + 12);

        assertEquals(1, consolidation.holds().size(), "one reservation, for the set the change produced");
        assertNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()), "the unit the old hold covered is not it");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST, FAR).chunks()),
            "the set the change produced is reserved whole");
    }

    /**
     * Ticks until both sides of this border are held at the revisions the topology now carries, which is the state a
     * sample has to be built from: a resolved border can still stand on a pair one of whose sides moved.
     */
    private void awaitCurrentBands(Boundary boundary) {
        for (int tick = 0; tick < 8 && !current(boundary); tick++) {
            // Re-stamp the sides the ledger has moved, the way the sweep does for a commit, and read them again. This
            // fixture is about what the classifier does with a change, not about when the sweep notices one - that has
            // its own composition case - so it puts the topology in the state it needs instead of waiting for the
            // commit plumbing to produce it.
            for (var chunk : List.of(boundary.first(), boundary.second())) {
                // A revision per side, so the pass reads both bands again: a side whose revision did not move is
                // skipped as already held, and a rule that has changed its answer since - the fixture flips one -
                // never gets asked again. The generation the ledger holds comes with the read.
                topology.ownershipMoved(DIMENSION, chunk);
                topology.revise(DIMENSION, chunk);
                driver.markDirty(DIMENSION, chunk);
            }
            driver.tick(null);
        }
        assertTrue(current(boundary), "the capture re-read both sides of the border at the current revisions");
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, boundary), "and the border resolves");
    }

    /**
     * Both sides held at the revisions the topology carries, and those revisions at the generations the ledger holds
     * the chunks at. The second half is what the classifier samples by: a chunk whose revision the sweep has not
     * re-stamped yet is current against the topology and stale against the ledger, and a sample built from it is
     * refused STALE_SAMPLE however resolved the border reads.
     */
    private boolean current(Boundary boundary) {
        // A re-stamp drops the summaries and the statuses of the chunk's four sides, so the border has no verdict again
        // until something decides it: the wait keeps ticking until it does, not only until the stamps agree.
        if (topology.status(DIMENSION, boundary) != Status.RESOLVED) {
            return false;
        }
        for (var chunk : List.of(boundary.first(), boundary.second())) {
            var held = topology.summary(DIMENSION, boundary, chunk);
            var revision = topology.revision(DIMENSION, chunk);
            if (held == null || !held.revision().equals(revision)) {
                return false;
            }
            var ownership = ledger.ownership(WORLD, pos(chunk));
            if (revision.generation() != ownership.generation()) {
                return false;
            }
        }
        return true;
    }

    /** Ticks one at a time across a hold's real deadline, which is what the server does between decisions. */
    private void step(long from, long to) {
        for (long now = from; now <= to; now++) {
            consolidation.tick(now);
        }
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).owner() instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).generation());
        consolidation.recapture((dimension, boundary) -> {
            recaptures.incrementAndGet();
            driver.recapture(dimension, boundary);
        });
    }

    private void track() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
    }

    /** The band the topology accepted for one side, which is exactly what the listener hands to the decision. */
    private Summary band(Boundary boundary, Chunk chunk) {
        var held = topology.summary(DIMENSION, boundary, chunk);
        assertNotNull(held, "the side was captured before the handover");
        return held;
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
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationRetryCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
