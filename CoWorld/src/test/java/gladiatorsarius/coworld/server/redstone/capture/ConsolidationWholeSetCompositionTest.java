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
 * A border that joins one chunk to a set of two holds the whole resulting set.
 *
 * <p>The classifier samples every member of the resulting components and refuses a sample that does not cover them, so
 * the caller has to supply a revision for each member. The boundary's own two chunks are not the affected set once the
 * set on either side is bigger than one chunk, and supplying only those refused the join as an incomplete sample and
 * placed no hold at all, which left a joined set across owners.
 *
 * <p>Nothing here is a hand-built revision: the capture answers at the revision it is asked for, and the topology
 * stamps every revision from the ledger it is wired to.
 */
class ConsolidationWholeSetCompositionTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk MID = new Chunk(1, 0);
    private static final Chunk EAST = new Chunk(2, 0);
    private static final Boundary JOIN = new Boundary(WEST, MID);
    private static final Boundary SET = new Boundary(MID, EAST);
    /** The one cell each border reads: the first chunk's own band cell at its seam. */
    private static final Position WEST_PIN = new Position(15, 0, 8);
    private static final Position MID_PIN = new Position(31, 0, 8);
    private static final Map<Boundary, Position> PINS = Map.of(JOIN, WEST_PIN, SET, MID_PIN);
    private static final String LINK = "test:link";
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> {
        var pin = PINS.get(bands.boundary());
        if (pin == null || !LINK.equals(bands.stateAt(pin))) {
            return List.of();
        }
        return List.of(new Dependency(Kind.UPDATE,
            List.of(Node.block(pin), Node.block(new Position(pin.x() + 1, pin.y(), pin.z())))));
    }));
    private final ConsolidationDriver consolidation = new ConsolidationDriver(ledger, 4);
    /** Whether the west border's own cell holds a link across its seam. */
    private boolean joined;
    /** Whether the east border's own cell holds a link across its seam. */
    private boolean settled = true;
    /** The chunk whose side of a border this server cannot read, if any. */
    private Chunk unreadable;
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> request.chunk().equals(unreadable) ? Optional.empty()
                : Optional.of(new Summary(request.dimension(), request.boundary(), request.chunk(),
                    request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT,
                    states(request.boundary(), request.chunk()))));

    @Test
    void aBorderThatJoinsAChunkToASetOfTwoHoldsTheWholeSet() {
        wire();
        // EAST is handed over before this server ever loads it, so its first revision is stamped with the generation
        // the ledger granted and the sample needs no re-stamp of a member this border does not touch.
        offload(EAST);
        track();
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, JOIN), "the west border reads apart at first");
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, SET), "the east border reads connected, so MID and EAST are one set");
        assertTrue(consolidation.holds().isEmpty(), "a set of two that one session owns spans no owner");

        // The wire lands in WEST's band, which is a block change in that chunk: the trigger revises the chunk and
        // marks the boundaries it belongs to.
        joined = true;
        driver.revise(DIMENSION, WEST);
        driver.markDirty(DIMENSION, WEST);
        driver.tick(null);

        assertEquals(1, consolidation.holds().size(),
            "the joined set spans the real server and a session, so the whole set is held");
        assertNotNull(consolidation.live(WORLD, unit(WEST, MID, EAST).chunks()),
            "the hold is on the whole resulting set, not on the border's own two chunks");
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).owner() instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).generation());
        topology.setSetChange((dimension, boundary, first, second) ->
                consolidation.boundaryChanged(topology, dimension, boundary, first, second, TICK));
    }

    @Test
    void aBorderThatSplitsASetOfThreeHoldsThePartThatSpansOwners() {
        wire();
        // MID and EAST are one session's before this server loads them, so both are stamped at the generation the
        // ledger granted; WEST stays the real server's.
        offload(MID, EAST);
        track();
        joined = true;
        driver.tick(null);
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, JOIN), "the west border reads connected");
        assertEquals(Status.RESOLVED, topology.status(DIMENSION, SET), "the east border reads connected");
        assertTrue(consolidation.holds().isEmpty(), "one set of three, and nothing has split it");

        // The link across the east border goes, which is a block change in MID's band: the set becomes WEST and MID
        // together, EAST alone, and only the pair spans owners.
        settled = false;
        driver.revise(DIMENSION, MID);
        driver.markDirty(DIMENSION, MID);
        driver.tick(null);

        assertEquals(1, consolidation.holds().size(), "the split leaves a pair spanning the real server and a session");
        assertNotNull(consolidation.live(WORLD, unit(WEST, MID).chunks()),
            "the hold is on the part of the split that spans owners, not on the whole set it came from");
    }

    @Test
    void aJoinBesideASetWhoseSeamIsNotProvenHoldsNothing() {
        wire();
        offload(MID, EAST);
        track();
        // EAST's side of the east border cannot be read, so that seam keeps no verdict and the set MID is in cannot be
        // proven: a join beside it must not be classified on evidence this server does not hold.
        unreadable = EAST;
        driver.tick(null);
        assertEquals(Status.MISSING, topology.status(DIMENSION, SET), "the unread side leaves the east border unproven");

        joined = true;
        driver.revise(DIMENSION, WEST);
        driver.markDirty(DIMENSION, WEST);
        driver.tick(null);

        assertTrue(consolidation.holds().isEmpty(), "an unproven set beside the join is not classified as a set");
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

    private void track() {
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, MID);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
    }

    /** What one side of one boundary holds: the pin cell where the seam link sits, and nothing else. */
    private Map<Position, String> states(Boundary boundary, Chunk chunk) {
        if (boundary.equals(JOIN) && chunk.equals(WEST) && joined) {
            return Map.of(WEST_PIN, LINK);
        }
        if (boundary.equals(SET) && chunk.equals(MID) && settled) {
            return Map.of(MID_PIN, LINK);
        }
        return Map.of();
    }

    private static OwnershipLedger.Boundary boundary(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(position -> position, position -> new Frontier(completed, completed))));
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ConsolidationWholeSetCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
