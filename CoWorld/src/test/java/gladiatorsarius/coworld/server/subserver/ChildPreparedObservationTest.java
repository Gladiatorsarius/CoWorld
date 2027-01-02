package gladiatorsarius.coworld.server.subserver;

import gladiatorsarius.coworld.common.cyclesync.UnitHistory;
import gladiatorsarius.coworld.common.types.TransferUnit;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** What a child can truthfully report as prepared for a hold, and what it must refuse instead. */
class ChildPreparedObservationTest {
    private static final Identifier WORLD = Identifier.fromNamespaceAndPath("test", "world");
    private static final UUID SESSION = new UUID(0, 5);
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final ChunkPos ELSEWHERE = new ChunkPos(9, 9);

    @Test
    void oneOwnedUnitBecomesOneHistoryAtItsOwnTick() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();
        var unit = own(ownership, 1, Set.of(A, B));
        versions.produced(WORLD, A, 7, 3);
        versions.produced(WORLD, B, 7, 4);

        var prepared = ChildPreparedObservation.of(WORLD, Set.of(A, B), ownership, versions).orElseThrow();

        assertEquals(1, prepared.histories().size());
        var history = prepared.histories().getFirst();
        assertEquals(WORLD, history.dimension());
        assertEquals(UnitHistory.of(unit).id(), history.id());
        assertEquals(7, history.completedTick());
        assertEquals(3, history.versions().get(A));
        assertEquals(4, history.versions().get(B));
    }

    @Test
    void twoOwnedUnitsBecomeTwoHistories() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();
        own(ownership, 1, Set.of(A));
        own(ownership, 2, Set.of(B));
        versions.produced(WORLD, A, 3, 1);
        versions.produced(WORLD, B, 4, 2);

        var prepared = ChildPreparedObservation.of(WORLD, Set.of(A, B), ownership, versions).orElseThrow();

        assertEquals(2, prepared.histories().size());
    }

    @Test
    void aChunkThisChildDoesNotOwnIsRefused() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();
        own(ownership, 1, Set.of(A));
        versions.produced(WORLD, A, 3, 1);

        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(A, ELSEWHERE), ownership, versions).isEmpty());
    }

    @Test
    void aMemberWithoutACompletedBoundaryIsRefused() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();
        own(ownership, 1, Set.of(A, B));
        versions.produced(WORLD, A, 3, 1);

        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(A, B), ownership, versions).isEmpty());
    }

    @Test
    void membersOfOneHistoryThatDisagreeAboutTheirTickAreRefused() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();
        own(ownership, 1, Set.of(A, B));
        versions.produced(WORLD, A, 3, 1);
        versions.produced(WORLD, B, 4, 1);

        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(A, B), ownership, versions).isEmpty());
    }

    @Test
    void aMemberThatDisagreesWithATickOfZeroIsStillRefused() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();
        var unit = own(ownership, 1, Set.of(A, B));
        // The member read first carries tick zero, which is the value the running tick starts at, so a history that
        // read that start as a real tick would compare the second member against nothing and accept the pair. Which
        // member comes first is the unit's own order and not something a set literal promises, so it is read here.
        var first = unit.chunks().iterator().next();
        var second = first.equals(A) ? B : A;
        versions.produced(WORLD, first, 0, 1);
        versions.produced(WORLD, second, 5, 1);

        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(A, B), ownership, versions).isEmpty());
    }

    @Test
    void nothingRequestedOrNothingKnownIsRefused() {
        var ownership = new SubServerOwnership(new NoTickets());
        var versions = new SubServerChunkVersions();

        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(), ownership, versions).isEmpty());
        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(A), ownership, versions).isEmpty());
        assertTrue(ChildPreparedObservation.of(null, Set.of(A), ownership, versions).isEmpty());
        assertTrue(ChildPreparedObservation.of(WORLD, Set.of(A), ownership, null).isEmpty());
    }

    private static TransferUnit own(SubServerOwnership ownership, long attemptId, Set<ChunkPos> chunks) {
        var unit = new TransferUnit(WORLD, chunks);
        ownership.session(SESSION);
        assertTrue(ownership.stopped(attemptId, unit));
        assertTrue(ownership.committed(attemptId, new gladiatorsarius.coworld.common.protocol.HandoverPackets.OwnerRef(SESSION), 1));
        return unit;
    }

    private static final class NoTickets implements SubServerOwnership.Tickets {
        @Override
        public void retain(TransferUnit unit) {
        }

        @Override
        public void release(TransferUnit unit) {
        }
    }
}
