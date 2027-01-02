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
import org.junit.jupiter.api.BeforeEach;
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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A set that comes to sit under two owners through ownership moving alone is classified and held.
 *
 * <p>The topology reports a boundary's connectivity change exactly once, and a handover changes no connectivity: the
 * border reads connected before the move and connected after it, so nothing reaches the classifier and the set stays
 * across owners, which docs/redstone.md forbids. The capture pass reports the chunk the commit moved once its boundary
 * has been read at the new generation, and the driver holds the whole component.
 *
 * <p>Both cases go through the production wiring: the ledger's commit count drives the sweep, the sweep's re-stamp
 * marks the boundaries, and the read that follows reports the set.
 */
class ConsolidationOwnershipMovedCompositionTest {
    // A dimension of this fixture's own: a hold or a deferral another test leaves installed is keyed by dimension, and a
    // shared name would make these cases depend on which test class ran before them.
    private static final String DIMENSION = "test:ownership-moved";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final Boundary BORDER = new Boundary(WEST, EAST);
    private static final Chunk NEIGHBOUR = new Chunk(2, 0);
    private static final Boundary SEAM = new Boundary(EAST, NEIGHBOUR);
    private static final Position WEST_PIN = new Position(15, 0, 8);
    private static final Position EAST_PIN = new Position(16, 0, 8);
    private static final Dependency CROSSING = new Dependency(Kind.UPDATE,
            List.of(Node.block(WEST_PIN), Node.block(EAST_PIN)));
    private static final String LINK = "test:link";
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    // The pin sits in WEST's band of the WEST-EAST border, so it is only asked about there: a position outside the two
    // bands being evaluated is a refusal, not an absent state.
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands ->
            BORDER.equals(bands.boundary()) && LINK.equals(bands.stateAt(WEST_PIN)) ? List.of(CROSSING) : List.of()));
    private final ConsolidationDriver consolidation = new ConsolidationDriver(ledger, 4);
    /** Whether the capture can read a band: a refused side leaves its boundary without a verdict. */
    private boolean readable = true;
    private int setChanges;
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> !readable ? Optional.<Summary>empty()
                : Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT,
                    request.chunk().equals(WEST) ? Map.of(WEST_PIN, LINK) : Map.of())));

    /**
     * This fixture installs no proposal hold and no deferral book, so any a previous test left behind would make a
     * boundary of this dimension refuse and the cases depend on the order the suite ran in.
     */
    @BeforeEach
    void clearTheHoldsAnotherTestMayHaveInstalled() {
        PistonProposalHold.clear();
        PistonMoveDeferral.clear();
    }

    @Test
    void aSetThatBecomesCrossOwnerByTheHandoverAloneIsHeld() {
        wire();
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));
        assertTrue(consolidation.holds().isEmpty(), "one owner needs no hold");

        // Nothing in the level changes: the border reads connected before the handover and connected after it, so the
        // topology has no change to report. That is the gap this closes.
        offload(EAST);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER),
            "the border's verdict is unchanged by the handover, which is why nothing reports it");

        driver.tick(null);

        assertEquals(0, setChanges, "the handover changed no connectivity, so the topology reported no change");
        assertEquals(1, consolidation.holds().size(), "the set the handover left across owners is held");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()),
            "the hold covers the whole component, not the chunk that moved");
    }

    @Test
    void aSetThatStaysUnderOneOwnerIsNotHeld() {
        wire();
        track();
        driver.tick(null);

        // Both members move to the same source, so the set is one owner's on both sides of the move.
        offload(WEST, EAST);
        driver.tick(null);

        assertTrue(consolidation.holds().isEmpty(), "a set one owner holds needs no reservation");
        assertNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    @Test
    void aMovedSetIsReportedOnceItsSideCanBeReadAgain() {
        wire();
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));

        // One side cannot be read, so the border has no verdict and the set cannot be decided. The pass re-stamps the
        // moved chunk itself, which is what files the move; nothing is held.
        readable = false;
        offload(EAST);
        driver.tick(null);
        assertTrue(consolidation.holds().isEmpty(), "nothing can be decided while a side cannot be read");

        // Readable again, a block change marks the boundary and the pass reports the moved chunk: the entry survived
        // the loss, because a visit only reports a chunk the pass still remembers.
        readable = true;
        driver.markDirty(DIMENSION, EAST);
        for (int tick = 0; tick < 4 && consolidation.holds().isEmpty(); tick++) {
            driver.tick(null);
        }

        assertEquals(1, consolidation.holds().size(), "the set was held once its side could be read");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    @Test
    void aSecondMoveOfTheSameChunkRefreshesItsEntryRatherThanAddingOne() {
        wire();
        track();
        driver.tick(null);

        // The first move is filed while one side cannot be read, so nothing is decided.
        readable = false;
        offload(EAST);
        driver.tick(null);
        assertTrue(consolidation.holds().isEmpty(), "nothing is decided while a side cannot be read");

        // The same chunk moves again before the first report was taken - home, and out to the same source again. One
        // chunk, one entry, one set: the report that follows holds the set once, not twice.
        handBack(EAST);
        driver.tick(null);
        move(INSTANCE, ALICE, 4, EAST);
        driver.tick(null);
        readable = true;
        driver.markDirty(DIMENSION, EAST);
        for (int tick = 0; tick < 4 && consolidation.holds().isEmpty(); tick++) {
            driver.tick(null);
        }

        assertEquals(1, consolidation.holds().size(), "one set, one hold");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    @Test
    void aNeighbourSeamThePassHasNotReadYetDoesNotHoldTheMovedSetBack() {
        wire();
        track();
        driver.observe(DIMENSION, MIN_Y, HEIGHT, NEIGHBOUR);
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, SEAM));

        // The chunk moves, which re-stamps it and drops its side of both of its boundaries, so the neighbour's seam is
        // unread when the moved boundary is visited. The component is the edges the pass holds, so the moved set is
        // decided on that pass and the hold covers it alone: the neighbour is not part of it until its seam reads.
        offload(EAST);
        driver.tick(null);

        assertEquals(Status.RESOLVED, topology.status(DIMENSION, SEAM), "the seam is read in the same pass");
        assertEquals(1, consolidation.holds().size(), "the moved set is decided");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()),
            "the hold covers the moved component, not the neighbour across an unread seam");
        assertNull(consolidation.live(WORLD, unit(WEST, EAST, NEIGHBOUR).chunks()),
            "a set the pass has not read a seam for is not reserved");
    }

    @Test
    void aMoveIsReportedEvenWhenABlockChangedInTheChunkFirst() {
        wire();
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER));

        // The chunk moves, and a block changes in it before the next pass: the block change re-stamps the chunk at the
        // generation the ledger already holds, so a pass that compared its own re-stamp with the revision would find
        // nothing to do and the set the move split would never be reported.
        offload(EAST);
        topology.revise(DIMENSION, EAST);
        driver.markDirty(DIMENSION, EAST);
        driver.tick(null);

        assertEquals(0, setChanges, "the handover changed no connectivity, so the topology reported no change");
        assertEquals(1, consolidation.holds().size(), "the move is reported even though a block change came first");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    @Test
    void aRefusedReservationIsNotADecision() {
        wire();
        track();
        driver.tick(null);

        // The chunk moves, and another unit's ordinary attempt already reserves it: the reservation for the moved set
        // cannot be granted, which is a refusal, not a decision - a hold over a different set leaves this one split.
        offload(EAST);
        ledger.offer(unit(EAST), ALICE, INSTANCE, TICK + 30).orElseThrow();
        driver.tick(null);

        assertEquals(0, setChanges, "the handover changed no connectivity, so the topology reported no change");
        assertTrue(consolidation.holds().isEmpty(), "a refused reservation is not a hold");

        // The competing attempt ends, and the entry the refused report left behind reports again.
        ledger.expire(TICK + 41);
        driver.markDirty(DIMENSION, BORDER);
        for (int tick = 0; tick < 4 && consolidation.holds().isEmpty(); tick++) {
            driver.tick(null);
        }

        assertEquals(1, consolidation.holds().size(), "the set is held once the member is free");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()));
    }

    /** Hands a chunk back to the real server, which is a second committed move of the same chunk. */
    private void handBack(Chunk... chunks) {
        move(ALICE, INSTANCE, 2, chunks);
    }

    /**
     * One committed move of a chunk from one owner to the other, at the frontier the previous move left it at: the
     * ledger refuses a ready state behind the installed frontier, so a fixture that moves a chunk twice has to say
     * which frontier it is moving from.
     */
    private void move(OwnershipLedger.Owner source, OwnershipLedger.Owner destination, long completed,
                      Chunk... chunks) {
        var unit = unit(chunks);
        var offer = ledger.offer(unit, source, destination, TICK + 20).orElseThrow();
        assertTrue(ledger.ready(offer, destination, boundary(unit, completed), TICK + 21));
        assertTrue(ledger.requestStop(offer, true, TICK + 22));
        var stopped = new FinalState(unit.chunks().stream().collect(Collectors.toMap(position -> position,
            position -> completed)), boundary(unit, completed + 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, source, stopped, TICK + 23));
        ledger.destinationInstalled(offer, destination, stopped, TICK + 23).orElseThrow();
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).owner()
                        instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).generation());
        driver.commits(ledger::commits);
        driver.ownershipMoved((dimension, chunk) ->
                consolidation.ownershipMoved(topology, dimension, chunk, TICK));
        // Nothing is wired to the set-change listener: if the handover reached the driver through it, the count says so
        // and the case stops proving that the move was reported by the capture pass.
        topology.setSetChange((dimension, boundary, first, second) -> setChanges++);
    }

    private void track() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
    }

    private void offload(Chunk... chunks) {
        var unit = unit(chunks);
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

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationOwnershipMovedCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
