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

import java.util.HashSet;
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
 * A set that grows past a live hold is re-held as the set it became.
 *
 * <p>A hold is reserved for the unit it was granted on, so a chunk that joins that set afterwards is outside it. The
 * classifier refuses a sample that touches a reserved member and names nothing, which used to be the end of the grown
 * set: the hold kept pinning the smaller unit and the set the change produced stayed across owners. The driver now
 * ends that hold through the ledger's own abort path and reserves the resulting set whole, which is what
 * docs/redstone.md asks for - one reservation for the complete resulting set.
 *
 * <p>The change arrives the way the server delivers it: the topology's set-change listener calls
 * {@code boundaryChanged} with the two accepted bands.
 */
class ConsolidationGrownHoldCompositionTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk MID = new Chunk(1, 0);
    private static final Chunk EAST = new Chunk(2, 0);
    private static final Boundary WEST_BORDER = new Boundary(WEST, MID);
    private static final Boundary EAST_BORDER = new Boundary(MID, EAST);
    private static final Position WEST_PIN = new Position(15, 0, 8);
    private static final Position MID_PIN = new Position(31, 0, 8);    private static final String LINK = "test:link";
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    /** Each border conducts while it is named here, so a case can join or split one by changing this. */
    private final Set<Boundary> conducting = new HashSet<>(Set.of(WEST_BORDER));
    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> {
        if (!conducting.contains(bands.boundary())) {
            return List.of();
        }
        if (WEST_BORDER.equals(bands.boundary()) && LINK.equals(bands.stateAt(WEST_PIN))) {
            return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(WEST_PIN), Node.block(MID_PIN))));
        }
        if (EAST_BORDER.equals(bands.boundary()) && LINK.equals(bands.stateAt(MID_PIN))) {
            return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(MID_PIN), Node.block(EAST_PIN))));
        }
        return List.of();
    }));
    private final ConsolidationDriver consolidation = new ConsolidationDriver(ledger, 8);
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT,
                    request.chunk().equals(WEST) ? Map.of(WEST_PIN, LINK)
                            : request.chunk().equals(MID) ? Map.of(MID_PIN, LINK) : Map.of())));

    @Test
    void aSetThatGrowsPastALiveHoldIsReservedWhole() {
        wire();
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, WEST_BORDER));

        // MID changes hands, so the set the west border joins spans owners and is held as it is.
        offload(MID);
        driver.tick(null);
        consolidation.boundaryChanged(topology, DIMENSION, WEST_BORDER, band(WEST_BORDER, WEST),
                band(WEST_BORDER, MID), TICK);
        assertEquals(1, consolidation.holds().size());
        assertNotNull(consolidation.live(WORLD, unit(WEST, MID).chunks()));

        // The east border starts conducting: the resulting set is all three chunks, and the hold covers two of them.
        conducting.add(EAST_BORDER);
        topology.revise(DIMENSION, EAST);
        driver.markDirty(DIMENSION, EAST);
        driver.tick(null);

        assertEquals(1, consolidation.holds().size(), "one reservation, for the set the change produced");
        assertNull(consolidation.live(WORLD, unit(WEST, MID).chunks()), "the hold granted for the smaller set is gone");
        assertNotNull(consolidation.live(WORLD, unit(WEST, MID, EAST).chunks()), "the grown set is held whole");
    }

    @Test
    void aSetThatSplitsPastALiveHoldKeepsTheHoldItHas() {
        wire();
        track();
        driver.tick(null);
        offload(MID);
        driver.tick(null);
        consolidation.boundaryChanged(topology, DIMENSION, WEST_BORDER, band(WEST_BORDER, WEST),
                band(WEST_BORDER, MID), TICK);
        assertEquals(1, consolidation.holds().size());

        // The held set loses a border instead of gaining one: every resulting unit is smaller than the hold, so
        // nothing about the hold is wrong and nothing is aborted.
        conducting.remove(WEST_BORDER);
        topology.revise(DIMENSION, MID);
        driver.markDirty(DIMENSION, MID);
        driver.tick(null);

        assertEquals(1, consolidation.holds().size(), "a split neither ends the hold nor places a second one");
        assertNotNull(consolidation.live(WORLD, unit(WEST, MID).chunks()), "the hold is the one it was");
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).owner()
                        instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(Identifier.parse(dimension), new ChunkPos(chunk.x(), chunk.z())).generation());
        driver.commits(ledger::commits);
        topology.setSetChange((dimension, boundary, first, second) ->
                consolidation.boundaryChanged(topology, dimension, boundary, first, second, TICK));
    }

    private void track() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, MID);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
    }

    /** The band the topology accepted for one side, which is what the listener hands to the decision. */
    private Summary band(Boundary boundary, Chunk chunk) {
        var held = topology.summary(DIMENSION, boundary, chunk);
        assertNotNull(held, "the side was captured before the change");
        return held;
    }

    private void offload(Chunk chunk) {
        var unit = unit(chunk);
        var offer = ledger.offer(unit, INSTANCE, ALICE, TICK).orElseThrow();
        assertTrue(ledger.ready(offer, ALICE, boundary(unit, 0), TICK + 1));
        assertTrue(ledger.requestStop(offer, true, TICK + 2));
        var stopped = new FinalState(Map.of(pos(chunk), 0L), boundary(unit, 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, TICK + 3));
        ledger.destinationInstalled(offer, ALICE, stopped, TICK + 3).orElseThrow();
    }

    private static OwnershipLedger.Boundary boundary(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(position -> position, position -> new Frontier(completed, completed))));
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationGrownHoldCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
