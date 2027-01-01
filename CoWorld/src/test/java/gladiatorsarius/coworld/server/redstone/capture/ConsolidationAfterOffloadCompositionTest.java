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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The production chain from a chunk that moved owner to a held consolidation, driven through the real capture driver,
 * the real topology and the real ledger: a band of an offloaded chunk is read at the generation the ledger granted it,
 * so the decision that compares a revision's generation with the ledger's can classify the set a border joined.
 *
 * <p>Nothing here is a hand-built revision. The capture answers at the revision it is asked for, and the topology
 * stamps every revision from the same oracle the server wires to its ledger, so a mismatch can only come from the
 * production code.
 */
class ConsolidationAfterOffloadCompositionTest {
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
            BORDER.equals(bands.boundary()) && LINK.equals(bands.stateAt(WEST_PIN)) ? List.of(CROSSING) : List.of()));
    private final ConsolidationDriver consolidation = new ConsolidationDriver(ledger, 4);
    /** What the two bands hold at the border: a link across it, or nothing. */
    private boolean linked;
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT,
                    request.chunk().equals(WEST) && linked ? Map.of(WEST_PIN, LINK) : Map.of())));

    @Test
    void aBorderThatJoinsAnOffloadedChunkHoldsTheWholeSet() {
        wire();
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, BORDER), "the two bands read apart at first");
        assertTrue(consolidation.holds().isEmpty(), "a border with nothing across it joins nothing");

        offloadEastToAlice();

        // The wire lands in WEST's band, which is a block change in that chunk: the trigger revises the chunk and
        // marks the boundaries it belongs to. The side that moved owner is not the side that changed, which is the
        // case that was refused: its band is still evidence, and only its generation is out of date.
        linked = true;
        driver.revise(DIMENSION, WEST);
        driver.markDirty(DIMENSION, WEST);
        driver.tick(null);

        assertEquals(1, consolidation.holds().size(),
            "the border joined a sub-server chunk to a real-server one, so the set is held");
        assertNotNull(consolidation.live(WORLD, unit(WEST, EAST).chunks()),
            "the hold is on exactly the whole set the border joined");
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).owner() instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).generation());
        topology.setSetChange((dimension, boundary, first, second) ->
                consolidation.boundaryChanged(topology, dimension, boundary, first, second, TICK));
    }

    private void track() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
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
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationAfterOffloadCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
