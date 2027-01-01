package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CancelEvidence;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Endpoint;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Group;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Scope;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.HistoryBoundary;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.Observation;
import gladiatorsarius.coworld.server.ownership.ConsolidationReadiness.Receipt;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Boundary;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.ConsolidationHold;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.FinalState;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Frontier;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Owner;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationCancellationWorkTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos LOCAL = new ChunkPos(0, 0);
    private static final ChunkPos REMOTE = new ChunkPos(1, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(LOCAL, REMOTE));
    private static final SubServer SOURCE = new SubServer(new UUID(0, 1));
    private static final History LOCAL_HISTORY = new History(WORLD.toString(), new UUID(0, 2));
    private static final History REMOTE_HISTORY = new History(WORLD.toString(), new UUID(0, 3));
    private static final Map<ChunkPos, Ownership> OWNERS = Map.of(LOCAL, new Ownership(INSTANCE, 0),
            REMOTE, new Ownership(SOURCE, 1));
    private static final long GRANTED = 20;
    private static final long DEADLINE = 30;
    private static final long EPOCH = 42;

    @Test
    void expiryBeforeAnyExposureReleasesWithoutCancellationWork() {
        var fixture = new Fixture();
        fixture.begin();

        assertFalse(fixture.work.expire(DEADLINE - 1));
        assertEquals(2, fixture.reservedMembers(DEADLINE - 1));
        assertTrue(fixture.work.expire(DEADLINE));

        assertTrue(fixture.work.pending().isEmpty());
        assertEquals(0, fixture.reservedMembers(DEADLINE));
    }

    @Test
    void expiryRetainsWorkForAnExposedRegistrationWithNoReply() {
        var fixture = new Fixture();
        var endpoint = fixture.expose(fixture.begin(), SOURCE);
        // The ledger recorded possible exposure before dispatch, but never received a registration reply.
        assertTrue(fixture.work.expire(DEADLINE));

        assertEquals(1, fixture.work.pending().size());
        var cancellation = fixture.work.pending().getFirst();
        assertSame(endpoint, cancellation.endpoint());
        assertSame(endpoint.source().offer(), cancellation.abort().offer());
        assertTrue(cancellation.abort().cancelStop());
        assertEquals(2, fixture.reservedMembers(DEADLINE));
    }

    @Test
    void retryKeepsExactCancellationAndBindingAfterReadingForDispatch() {
        var fixture = new Fixture();
        var endpoint = fixture.expose(fixture.begin(), SOURCE);
        assertTrue(fixture.work.abort());
        var firstDispatch = fixture.work.pending().getFirst();

        // Dispatch itself has no completion hook, and another expiry or abort cannot replace the batch.
        assertFalse(fixture.work.expire(DEADLINE + 20));
        assertFalse(fixture.work.abort());
        var retry = fixture.work.pending().getFirst();

        assertSame(firstDispatch, retry);
        assertSame(endpoint, retry.endpoint());
        assertSame(endpoint.binding(), retry.endpoint().binding());
        assertEquals(2, fixture.reservedMembers(DEADLINE + 20));
    }

    @Test
    void removesOnlyTheEndpointWhoseTerminalEvidenceTheLedgerAccepts() {
        var fixture = new Fixture();
        var group = fixture.begin();
        var remote = fixture.expose(group, SOURCE);
        var local = fixture.expose(group, INSTANCE);
        var copied = new Endpoint(group, remote.source(), remote.binding());
        var suppressed = new CancelEvidence.Suppressed();
        assertTrue(fixture.work.expire(DEADLINE));
        var localWork = fixture.work.pending().stream().filter(work -> work.endpoint() == local)
                .findFirst().orElseThrow();

        assertFalse(fixture.work.recordCanceled(remote, SOURCE, null));
        assertFalse(fixture.work.recordCanceled(remote, INSTANCE, suppressed));
        assertFalse(fixture.work.recordCanceled(copied, SOURCE, suppressed));
        assertFalse(fixture.work.recordCanceled(remote, SOURCE, new CancelEvidence.Disarmed()));
        assertEquals(2, fixture.work.pending().size());
        assertEquals(2, fixture.reservedMembers(DEADLINE));

        assertTrue(fixture.work.recordCanceled(remote, SOURCE, suppressed));
        assertEquals(List.of(localWork), fixture.work.pending());
        assertSame(localWork, fixture.work.pending().getFirst());
        assertEquals(2, fixture.reservedMembers(DEADLINE));
        assertFalse(fixture.work.recordCanceled(remote, SOURCE, suppressed));

        assertTrue(fixture.work.recordCanceled(local, INSTANCE, suppressed));
        assertTrue(fixture.work.pending().isEmpty());
        assertEquals(0, fixture.reservedMembers(DEADLINE));
        assertEquals(OWNERS.get(REMOTE), fixture.ledger.ownership(WORLD, REMOTE));
    }

    @Test
    void lateStopChangesTheRequiredEvidenceWithoutRewritingTheRetainedWork() {
        var fixture = new Fixture();
        var group = fixture.begin();
        var remote = fixture.expose(group, SOURCE);
        var local = fixture.expose(group, INSTANCE);
        var ledger = fixture.ledger;
        assertTrue(ledger.recordConsolidationRegistration(remote, SOURCE, GRANTED + 3));
        assertTrue(ledger.recordConsolidationRegistration(local, INSTANCE, GRANTED + 3));
        ledger.requestConsolidationStops(group, true, GRANTED + 4).orElseThrow();
        assertTrue(fixture.work.expire(DEADLINE));
        var remoteWork = fixture.work.pending().stream().filter(work -> work.endpoint() == remote)
                .findFirst().orElseThrow();
        assertTrue(fixture.work.recordCanceled(local, INSTANCE, new CancelEvidence.Disarmed()));
        var stopped = new FinalState(Map.of(REMOTE, 5L), new Boundary(Map.of(REMOTE, new Frontier(6, 6))),
                new UUID(0, 5));
        assertTrue(ledger.recordConsolidationStopped(remote, SOURCE, stopped, DEADLINE + 1));

        assertFalse(fixture.work.recordCanceled(remote, SOURCE, new CancelEvidence.Disarmed()));
        assertSame(remoteWork, fixture.work.pending().getFirst());
        assertTrue(remoteWork.abort().stopped().isEmpty());
        assertEquals(2, fixture.reservedMembers(DEADLINE + 1));
        assertTrue(fixture.work.recordCanceled(remote, SOURCE, new CancelEvidence.Resumed(stopped)));
        assertTrue(fixture.work.pending().isEmpty());
        assertEquals(0, fixture.reservedMembers(DEADLINE + 1));
    }

    private static final class Fixture {
        private final OwnershipLedger ledger = new OwnershipLedger(DEADLINE - GRANTED);
        private final ConsolidationHold hold;
        private final ConsolidationCancellationWork work;

        private Fixture() {
            var unit = new TransferUnit(WORLD, Set.of(REMOTE));
            var offer = ledger.offer(unit, INSTANCE, SOURCE, 0).orElseThrow();
            var ready = new Boundary(Map.of(REMOTE, new Frontier(4, 5)));
            var stopped = new FinalState(Map.of(REMOTE, 4L), new Boundary(Map.of(REMOTE, new Frontier(5, 5))),
                    new UUID(0, 4));
            assertTrue(ledger.ready(offer, SOURCE, ready, 0));
            assertTrue(ledger.requestStop(offer, true, 0));
            assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 0));
            assertTrue(ledger.destinationInstalled(offer, SOURCE, stopped, 0).isPresent());
            hold = ledger.reserveConsolidation(UNIT, OWNERS, GRANTED).orElseThrow();
            work = new ConsolidationCancellationWork(ledger, hold);
        }

        private Group begin() {
            var histories = Map.of(REMOTE_HISTORY, new HistoryBoundary(1, 5, Map.of(REMOTE, 5L)));
            var readiness = ledger.bindConsolidationReadiness(hold).orElseThrow();
            assertTrue(readiness.recordPrepared(new Receipt(new Observation(hold, SOURCE, histories),
                    new Observation(hold, SOURCE, histories))));
            return ledger.beginConsolidation(hold, Map.of(INSTANCE, scope(LOCAL_HISTORY, LOCAL, 0),
                    SOURCE, scope(REMOTE_HISTORY, REMOTE, 1)), GRANTED + 1).orElseThrow();
        }

        private Endpoint expose(Group group, Owner source) {
            return ledger.exposeConsolidationAttempt(group, source, EPOCH, GRANTED + 2).orElseThrow();
        }

        private long reservedMembers(long now) {
            return ledger.view(UNIT, now).members().values().stream()
                    .filter(member -> member.reservation().isPresent()).count();
        }
    }

    private static Scope scope(History history, ChunkPos pos, long generation) {
        var chunk = new CompletedCycles.Chunk(WORLD.toString(), pos.x(), pos.z());
        return new Scope(Map.of(history, new CompletedCycles.Frontier(generation, 5,
                Map.of(chunk, new CompletedCycles.Boundary(5, 0)), Set.of())), Set.of());
    }

    @Test
    void anEndpointOfAnotherWorksHoldIsNotCancelledThroughThisOne() {
        var fixture = new Fixture();
        var group = fixture.begin();
        fixture.expose(group, SOURCE);
        var suppressed = new CancelEvidence.Suppressed();
        assertTrue(fixture.work.expire(DEADLINE));
        var pendingBefore = List.copyOf(fixture.work.pending());

        // A second, disjoint hold on the same ledger: the offer is a one-chunk unit, as in the fixture above, and the
        // hold covers a two-chunk unit of its own.
        var ledger = fixture.ledger;
        var otherLocal = new ChunkPos(9, 9);
        var otherRemote = new ChunkPos(10, 10);
        var otherOfferUnit = new TransferUnit(WORLD, Set.of(otherRemote));
        var otherHoldUnit = new TransferUnit(WORLD, Set.of(otherLocal, otherRemote));
        var otherOwner = new SubServer(new UUID(0, 9));
        var otherHistory = new History(WORLD.toString(), new UUID(0, 10));
        var otherOffer = ledger.offer(otherOfferUnit, INSTANCE, otherOwner, 0)
                .orElseThrow(() -> new IllegalStateException("offer"));
        var otherReady = new Boundary(Map.of(otherRemote, new Frontier(4, 5)));
        var otherFinal = new FinalState(Map.of(otherRemote, 4L), new Boundary(Map.of(otherRemote, new Frontier(5, 5))),
                new UUID(0, 11));
        assertTrue(ledger.ready(otherOffer, otherOwner, otherReady, 0), "ready");
        assertTrue(ledger.requestStop(otherOffer, true, 0), "requestStop");
        assertTrue(ledger.sourceStopped(otherOffer, INSTANCE, otherFinal, 0), "sourceStopped");
        assertTrue(ledger.destinationInstalled(otherOffer, otherOwner, otherFinal, 0).isPresent(), "installed");
        var otherHold = ledger.reserveConsolidation(otherHoldUnit,
                Map.of(otherLocal, new Ownership(INSTANCE, 0), otherRemote, new Ownership(otherOwner, 1)), GRANTED)
                .orElseThrow(() -> new IllegalStateException("reserve"));
        var otherReadiness = ledger.bindConsolidationReadiness(otherHold)
                .orElseThrow(() -> new IllegalStateException("bind"));
        var otherHistories = Map.of(otherHistory, new HistoryBoundary(1, 5, Map.of(otherRemote, 5L)));
        assertTrue(otherReadiness.recordPrepared(new Receipt(
                new Observation(otherHold, otherOwner, otherHistories),
                new Observation(otherHold, otherOwner, otherHistories))), "prepared");
        var otherGroup = ledger.beginConsolidation(otherHold,
                Map.of(INSTANCE, scope(otherHistory, otherLocal, 0), otherOwner, scope(otherHistory, otherRemote, 1)),
                GRANTED + 1).orElseThrow(() -> new IllegalStateException("begin"));
        var otherEndpoint = ledger.exposeConsolidationAttempt(otherGroup, INSTANCE, EPOCH, GRANTED + 2)
                .orElseThrow(() -> new IllegalStateException("expose"));
        var otherWork = new ConsolidationCancellationWork(ledger, otherHold);
        assertTrue(otherWork.expire(DEADLINE), "the second work did not reach its deadline");

        assertFalse(fixture.work.recordCanceled(otherEndpoint, INSTANCE, suppressed),
                "a cancellation for another work's hold was accepted through this one");
        assertEquals(pendingBefore, fixture.work.pending(),
                "the refused cancellation changed this work's pending list");
    }
}
