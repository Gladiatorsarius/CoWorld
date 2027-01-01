package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Proposal;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.MemberSample;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration.Sample;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A chunk that came home is claimed a second time. The claim compares each member's completed revision with the
 * generation the ledger holds it at, so the revision the capture stamps has to be the generation the ledger granted,
 * not the one the chunk was first tracked at.
 *
 * <p>Nothing here is a hand-built revision: the topology stamps from the ledger, and the capture is the real driver's
 * own pass, so the refusal below is the production one.
 */
class ClaimAfterHandBackCompositionTest {
    private static final String DIMENSION = "test:world";
    private static final Identifier WORLD = Identifier.parse(DIMENSION);
    private static final int MIN_Y = -64;
    private static final int HEIGHT = 384;
    private static final Identity ID = new Identity("test-game", "test-mods", 1);
    private static final Chunk WEST = new Chunk(0, 0);
    private static final Chunk EAST = new Chunk(1, 0);
    private static final Boundary BORDER = new Boundary(WEST, EAST);
    private static final ChunkPos MEMBER = new ChunkPos(WEST.x(), WEST.z());
    private static final long TICK = 100;
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));

    private final OwnershipLedger ledger = new OwnershipLedger(10);
    private final BorderTopology topology = new BorderTopology(TestRuleSets.complete(ID, bands -> List.of()));
    private final BorderBandCaptureDriver driver = new BorderBandCaptureDriver(topology, VanillaRuleRegistry.vanilla(),
            (server, request, tokens) -> Optional.of(new Summary(request.dimension(), request.boundary(),
                    request.chunk(), request.revision(), request.rules(), MIN_Y, MIN_Y + HEIGHT, Map.of())));

    @Test
    void aChunkThatCameHomeIsClaimableAgainAtTheGenerationTheLedgerGranted() {
        wire();
        driver.observe(DIMENSION, MIN_Y, HEIGHT, WEST);
        driver.observe(DIMENSION, MIN_Y, HEIGHT, EAST);
        driver.tick(null);
        offloadWestToAlice();
        ledger.reclaim(ALICE);

        var arbitration = arbitration();
        var previous = topology.revision(DIMENSION, WEST);
        assertEquals(0L, previous.generation(), "the capture stamped the chunk before it ever moved");
        assertTrue(arbitration.rank(MEMBER, sample(previous)).isEmpty(),
            "a revision from the previous owner cannot qualify the chunk it now is");

        // The hand-back installs the state, so the bands are read again and the pass re-stamps the chunk first.
        driver.markDirty(DIMENSION, BORDER);
        driver.tick(null);

        var current = topology.revision(DIMENSION, WEST);
        assertEquals(2L, current.generation(), "offload and hand-back each moved the generation");
        assertEquals(List.of(new Proposal(unit(WEST), ClaimArbiter.Owner.REAL_SERVER, ALICE.sessionId())),
            arbitration.rank(MEMBER, sample(current)));
    }

    private void wire() {
        topology.ownedElsewhere((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).owner() instanceof SubServer);
        topology.generation((dimension, chunk) ->
                ledger.ownership(WORLD, new ChunkPos(chunk.x(), chunk.z())).generation());
    }

    private LedgerBackedArbitration arbitration() {
        return new LedgerBackedArbitration(WORLD, topology.graph(DIMENSION), ledger, new ClaimArbiter(4, 12));
    }

    private static Sample sample(Revision completed) {
        return new Sample(TICK, unit(WEST), Map.of(MEMBER, new MemberSample(completed, false)), Map.of(),
                List.of(new Claimant(ALICE.sessionId(), new UUID(1, 1), new Position(WORLD, 8, 8), 3, true, true)),
                Set.of(ALICE.sessionId()));
    }

    private void offloadWestToAlice() {
        var unit = unit(WEST);
        var offer = ledger.offer(unit, INSTANCE, ALICE, TICK).orElseThrow();
        assertTrue(ledger.ready(offer, ALICE, boundary(unit, 0), TICK + 1));
        assertTrue(ledger.requestStop(offer, true, TICK + 2));
        var stopped = new FinalState(Map.of(MEMBER, 0L), boundary(unit, 1), new UUID(0, offer.id()));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, TICK + 3));
        ledger.destinationInstalled(offer, ALICE, stopped, TICK + 3).orElseThrow();
    }

    private static OwnershipLedger.Boundary boundary(TransferUnit unit, long completed) {
        return new OwnershipLedger.Boundary(unit.chunks().stream()
                .collect(Collectors.toMap(position -> position, position -> new Frontier(completed, completed))));
    }

    private static TransferUnit unit(Chunk... chunks) {
        return new TransferUnit(WORLD, Set.of(chunks).stream().map(ClaimAfterHandBackCompositionTest::pos)
                .collect(Collectors.toSet()));
    }

    private static ChunkPos pos(Chunk chunk) {
        return new ChunkPos(chunk.x(), chunk.z());
    }
}
