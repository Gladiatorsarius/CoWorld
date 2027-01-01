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
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final Boundary BORDER = new Boundary(WEST, EAST);
    private static final Position WEST_PIN = new Position(15, 0, 8);
    private static final Position EAST_PIN = new Position(16, 0, 8);
    private static final Dependency CROSSING = new Dependency(Kind.UPDATE,
            List.of(Node.block(WEST_PIN), Node.block(EAST_PIN)));
    private static final String LINK = "test:link";
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands ->
            LINK.equals(bands.stateAt(WEST_PIN)) ? List.of(CROSSING) : List.of()));
    private final ConsolidationDriver consolidation = new ConsolidationDriver(ledger, 4);
    private int setChanges;
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT,
                    request.chunk().equals(WEST) ? Map.of(WEST_PIN, LINK) : Map.of())));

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
