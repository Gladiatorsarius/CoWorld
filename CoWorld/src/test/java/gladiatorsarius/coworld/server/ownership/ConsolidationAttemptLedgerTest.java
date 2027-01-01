package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.handover.control.SourceHandoverFence;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CancelEvidence;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.CommitPlan;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Endpoint;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Group;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.NativeCommit;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Reclaim;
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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationAttemptLedgerTest {
    private static final Identifier WORLD = Identifier.withDefaultNamespace("overworld");
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final ChunkPos C = new ChunkPos(2, 0);
    private static final ChunkPos LOCAL = new ChunkPos(3, 0);
    private static final TransferUnit UNIT = new TransferUnit(WORLD, Set.of(A, B, C, LOCAL));
    private static final SubServer ALICE = new SubServer(new UUID(0, 1));
    private static final SubServer BOB = new SubServer(new UUID(0, 2));
    private static final History FIRST = new History(WORLD.toString(), new UUID(0, 1));
    private static final History SECOND = new History(WORLD.toString(), new UUID(0, 2));
    private static final History THIRD = new History(WORLD.toString(), new UUID(0, 3));
    private static final History FOURTH = new History(WORLD.toString(), new UUID(0, 4));
    private static final long GRANTED = 20;
    private static final long DEADLINE = 120;
    private static final Map<ChunkPos, Ownership> OLD = Map.of(A, new Ownership(ALICE, 1),
            B, new Ownership(ALICE, 2), C, new Ownership(BOB, 1), LOCAL, new Ownership(INSTANCE, 0));
    private static final Map<History, CompletedCycles.Frontier> ALICE_HISTORIES = Map.of(
            FIRST, history(A, 1, 12), SECOND, history(B, 2, 32));
    private static final Map<Owner, Scope> SCOPE = Map.of(ALICE, new Scope(ALICE_HISTORIES, Set.of()),
            BOB, new Scope(Map.of(THIRD, history(C, 1, 7)), Set.of()),
            INSTANCE, new Scope(Map.of(FOURTH, history(LOCAL, 0, 103)), Set.of()));
    private static final FinalState ALICE_FINAL = new FinalState(Map.of(A, 14L, B, 36L),
            new Boundary(Map.of(A, new Frontier(15, 5), B, new Frontier(37, 6))), new UUID(0, 11));
    private static final FinalState BOB_FINAL = stopped(C, 9, 7, 12);
    private static final FinalState LOCAL_FINAL = stopped(LOCAL, 109, 8, 13);

    @Test
    void grantBindsOneAttemptPerRoleWithExactHistoriesAndSharedIdSpace() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = group.sources().get(ALICE);
        var unrelated = ledger.offer(new TransferUnit(WORLD, Set.of(new ChunkPos(8, 0))), INSTANCE, ALICE, 21)
                .orElseThrow();

        assertEquals(GRANTED, group.grantedAt());
        assertEquals(Set.of(ALICE, BOB, INSTANCE), group.sources().keySet());
        assertEquals(Set.of(LOCAL), group.sources().get(INSTANCE).offer().unit().chunks());
        assertEquals(Map.of(A, 1L, B, 2L), alice.offer().sourceGenerations());
        assertEquals(ALICE_HISTORIES, alice.histories());
        assertEquals(group.id().incarnation(), alice.id().incarnation());
        assertEquals(Set.of(6L, 7L, 8L), Set.of(alice.id().sequence(), group.sources().get(BOB).id().sequence(),
                group.sources().get(INSTANCE).id().sequence()));
        assertEquals(5L, group.id().sequence());
        assertEquals(9L, unrelated.id());
    }

    @Test
    void aHoldCanBeGrantedAtTickZeroAndIsTimedFromThere() {
        var ledger = new OwnershipLedger(100);
        var unit = new TransferUnit(WORLD, Set.of(A));
        var hold = ledger.reserveConsolidation(unit, Map.of(A, new Ownership(INSTANCE, 0)), 0).orElseThrow();

        assertTrue(ledger.expireConsolidation(hold, 0).isEmpty(), "the deadline counts from the grant tick");
        assertFalse(ledger.retireConsolidation(hold), "a timed hold ends by deadline or abort, not by retirement");
        assertTrue(ledger.expireConsolidation(hold, 100).isPresent(), "a hold granted at zero still expires");
    }

    @Test
    void detachedHoldCannotAcquireADeadlineLater() {
        var ledger = ledger();
        var hold = ledger.reserveConsolidation(UNIT, OLD).orElseThrow();
        prepare(ledger, hold);

        assertTrue(ledger.beginConsolidation(hold, SCOPE, 21).isEmpty());
        assertTrue(ledger.retireConsolidation(hold));
    }

    @Test
    void deadlineBeginsAtGrantEvenWithoutAnAttemptGroup() {
        var ledger = ledger();
        var hold = hold(ledger);

        assertTrue(ledger.expireConsolidation(hold, DEADLINE - 1).isEmpty());
        assertTrue(ledger.beginConsolidation(hold, SCOPE, DEADLINE).isEmpty());
        assertEquals(List.of(), ledger.expireConsolidation(hold, DEADLINE).orElseThrow());
        assertTrue(released(ledger));
    }

    @Test
    void rejectsPausedHistoryWithoutConsumingTheGroup() {
        var ledger = ledger();
        var hold = hold(ledger);
        Map<Owner, Scope> paused = Map.of(ALICE, new Scope(ALICE_HISTORIES, Set.of(FIRST)),
                BOB, SCOPE.get(BOB), INSTANCE, SCOPE.get(INSTANCE));

        assertTrue(ledger.beginConsolidation(hold, paused, 21).isEmpty());
        assertEquals(5, ledger.beginConsolidation(hold, SCOPE, 22).orElseThrow().id().sequence());
    }

    @Test
    void refusesTransferOfPartOfAnAuthoritativeHistory() {
        var ledger = ledger();
        var history = new CompletedCycles.Frontier(1, 12, Map.of(chunk(A), new CompletedCycles.Boundary(5, 0),
                chunk(new ChunkPos(8, 0)), new CompletedCycles.Boundary(5, 0)), Set.of());
        Map<Owner, Scope> split = Map.of(ALICE, new Scope(Map.of(FIRST, history, SECOND, history(B, 2, 32)), Set.of()),
                BOB, SCOPE.get(BOB), INSTANCE, SCOPE.get(INSTANCE));

        assertTrue(ledger.beginConsolidation(hold(ledger), split, 21).isEmpty());
    }

    @Test
    void refusesHistoryWithSeparatelyOwnedEntityGroup() {
        var ledger = ledger();
        var history = new CompletedCycles.Frontier(1, 12, history(A, 1, 12).chunks(), Set.of(new UUID(0, 99)));
        Map<Owner, Scope> grouped = Map.of(ALICE, new Scope(Map.of(FIRST, history, SECOND, history(B, 2, 32)), Set.of()),
                BOB, SCOPE.get(BOB), INSTANCE, SCOPE.get(INSTANCE));

        assertTrue(ledger.beginConsolidation(hold(ledger), grouped, 21).isEmpty());
    }

    @Test
    void refusesStopsUntilEveryRoleReportsExactRegistration() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = expose(ledger, group, ALICE, 22);
        var bob = expose(ledger, group, BOB, 22);
        var local = expose(ledger, group, INSTANCE, 22);
        assertTrue(ledger.recordConsolidationRegistration(alice, ALICE, 23));
        assertFalse(ledger.recordConsolidationRegistration(bob, ALICE, 23));
        assertTrue(ledger.recordConsolidationRegistration(local, INSTANCE, 23));

        assertTrue(ledger.requestConsolidationStops(group, true, 24).isEmpty());
        assertTrue(ledger.recordConsolidationRegistration(bob, BOB, 24));
        assertTrue(ledger.requestConsolidationStops(group, false, 24).isEmpty());
        assertEquals(Set.of(alice, bob, local), new HashSet<>(ledger.requestConsolidationStops(group, true, 24)
                .orElseThrow()));
        assertTrue(ledger.requestConsolidationStops(group, true, 25).isEmpty());
    }

    @Test
    void refusesDifferentStopTicksWithinOneHistory() {
        var ledger = new OwnershipLedger(100);
        var unit = new TransferUnit(WORLD, Set.of(A, B));
        var hold = ledger.reserveConsolidation(unit, Map.of(A, new Ownership(INSTANCE, 0),
                B, new Ownership(INSTANCE, 0)), GRANTED).orElseThrow();
        var oneHistory = new CompletedCycles.Frontier(0, 12, Map.of(chunk(A), new CompletedCycles.Boundary(5, 0),
                chunk(B), new CompletedCycles.Boundary(5, 0)), Set.of());
        var group = ledger.beginConsolidation(hold, Map.of(INSTANCE, new Scope(Map.of(FIRST, oneHistory), Set.of())),
                21).orElseThrow();
        var local = registered(ledger, group, INSTANCE);
        ledger.requestConsolidationStops(group, true, 24).orElseThrow();

        assertFalse(ledger.recordConsolidationStopped(local, INSTANCE, ALICE_FINAL, 25));
        assertTrue(ledger.prepareConsolidationCommit(group, 25).isEmpty());
    }

    @Test
    void publishesAllFrontiersOnlyAfterEachExactStopInstallAndNativeCommit() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = registered(ledger, group, ALICE);
        var bob = registered(ledger, group, BOB);
        var local = registered(ledger, group, INSTANCE);
        ledger.requestConsolidationStops(group, true, 24).orElseThrow();
        assertFalse(ledger.recordConsolidationInstalled(alice, ALICE_FINAL, 25));
        assertTrue(ledger.recordConsolidationStopped(alice, ALICE, ALICE_FINAL, 25));
        assertFalse(ledger.recordConsolidationInstalled(alice, stopped(A, 14, 5, 11), 25));
        assertTrue(ledger.recordConsolidationInstalled(alice, ALICE_FINAL, 25));
        stopAndInstall(ledger, bob, BOB, BOB_FINAL, 26);
        assertTrue(ledger.recordConsolidationStopped(local, INSTANCE, LOCAL_FINAL, 27));
        assertTrue(ledger.prepareConsolidationCommit(group, 27).isEmpty());
        assertTrue(ledger.recordConsolidationInstalled(local, LOCAL_FINAL, 27));
        var plan = ledger.prepareConsolidationCommit(group, 27).orElseThrow();
        assertEquals(OLD.get(A), ledger.ownership(WORLD, A));
        assertEquals(OLD.get(LOCAL), ledger.ownership(WORLD, LOCAL));
        assertTrue(held(ledger));
        assertFalse(ledger.commitConsolidation(group, null, 27));
        assertFalse(ledger.commitConsolidation(group,
                new NativeCommit(new CommitPlan(group, 27, plan.installed())), 27));

        assertTrue(ledger.commitConsolidation(group, new NativeCommit(plan), 27));
        // The consolidation names the merged unit for every member it covers, not only the chunks it installed.
        var merged = ledger.unitAt(WORLD, A).orElseThrow();
        assertEquals(merged, ledger.unitAt(WORLD, B).orElseThrow());
        assertEquals(merged, ledger.unitAt(WORLD, C).orElseThrow());
        assertEquals(merged, ledger.unitAt(WORLD, LOCAL).orElseThrow());
        assertEquals(java.util.Set.of(A, B, C, LOCAL), merged.chunks());
        assertEquals(new Ownership(INSTANCE, 3), ledger.ownership(WORLD, A));
        assertEquals(new Ownership(INSTANCE, 3), ledger.ownership(WORLD, B));
        assertEquals(new Ownership(INSTANCE, 3), ledger.ownership(WORLD, C));
        assertEquals(new Ownership(INSTANCE, 3), ledger.ownership(WORLD, LOCAL));
        assertEquals(Map.of(FIRST, 15L, SECOND, 37L), plan.installed().get(ALICE).historyTicks());
        assertEquals(Map.of(FOURTH, 110L), plan.installed().get(INSTANCE).historyTicks());
        assertTrue(released(ledger));
        var offer = ledger.offer(new TransferUnit(WORLD, Set.of(B)), INSTANCE, BOB, 28).orElseThrow();
        assertFalse(ledger.ready(offer, BOB, new Boundary(Map.of(B, new Frontier(36, 6))), 28));
        assertTrue(ledger.ready(offer, BOB, new Boundary(Map.of(B, new Frontier(37, 6))), 28));
    }

    @Test
    void expiryWinsOverCommitAndKeepsStoppedMembersHeld() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = registered(ledger, group, ALICE);
        var bob = registered(ledger, group, BOB);
        var local = registered(ledger, group, INSTANCE);
        ledger.requestConsolidationStops(group, true, 24).orElseThrow();
        stopAndInstall(ledger, alice, ALICE, ALICE_FINAL, DEADLINE - 1);
        stopAndInstall(ledger, bob, BOB, BOB_FINAL, DEADLINE - 1);
        stopAndInstall(ledger, local, INSTANCE, LOCAL_FINAL, DEADLINE - 1);
        var plan = ledger.prepareConsolidationCommit(group, DEADLINE - 1).orElseThrow();

        assertTrue(ledger.expireConsolidation(group.hold(), DEADLINE - 1).isEmpty());
        assertTrue(ledger.prepareConsolidationCommit(group, DEADLINE).isEmpty());
        assertFalse(ledger.commitConsolidation(group, new NativeCommit(plan), DEADLINE));
        var aborts = ledger.expireConsolidation(group.hold(), DEADLINE).orElseThrow();
        assertEquals(3, aborts.size());
        assertTrue(aborts.stream().allMatch(action -> action.abort().cancelStop()));
        assertTrue(held(ledger));
        assertEquals(OLD.get(A), ledger.ownership(WORLD, A));
        assertFalse(ledger.retireConsolidation(group.hold()));
    }

    @Test
    void exposedUnregisteredEndpointNeedsExplicitSuppressionButUnexposedEndpointsDoNot() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = expose(ledger, group, ALICE, 22);

        var actions = ledger.abortConsolidation(group.hold()).orElseThrow();
        assertEquals(1, actions.size());
        assertSame(alice, actions.getFirst().endpoint());
        assertSame(alice.source().offer(), actions.getFirst().abort().offer());
        assertTrue(held(ledger));
        assertFalse(ledger.recordConsolidationCanceled(alice, ALICE, null));
        assertFalse(ledger.recordConsolidationCanceled(alice, BOB, new CancelEvidence.Suppressed()));
        assertFalse(ledger.recordConsolidationRegistration(alice, ALICE, 23));
        assertTrue(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Suppressed()));
        assertTrue(released(ledger));
        assertFalse(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Suppressed()));
    }

    @Test
    void needsExactResumeOrNativeDisarmEvenAfterExpiry() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = registered(ledger, group, ALICE);
        var bob = registered(ledger, group, BOB);
        var local = registered(ledger, group, INSTANCE);
        ledger.requestConsolidationStops(group, true, 24).orElseThrow();
        assertTrue(ledger.recordConsolidationStopped(alice, ALICE, ALICE_FINAL, 25));
        ledger.expireConsolidation(group.hold(), DEADLINE).orElseThrow();

        assertFalse(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Suppressed()));
        assertFalse(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Disarmed()));
        assertFalse(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Resumed(BOB_FINAL)));
        assertFalse(ledger.recordConsolidationCanceled(bob, BOB, new CancelEvidence.Resumed(BOB_FINAL)));
        assertTrue(ledger.recordConsolidationCanceled(local, INSTANCE, new CancelEvidence.Disarmed()));
        assertTrue(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Resumed(ALICE_FINAL)));
        assertTrue(held(ledger));
        assertTrue(ledger.recordConsolidationStopped(bob, BOB, BOB_FINAL, DEADLINE + 1));
        assertFalse(ledger.recordConsolidationInstalled(bob, BOB_FINAL, DEADLINE + 1));
        assertTrue(ledger.recordConsolidationCanceled(bob, BOB, new CancelEvidence.Resumed(BOB_FINAL)));
        assertTrue(released(ledger));
        assertEquals(OLD.get(A), ledger.ownership(WORLD, A));
    }

    @Test
    void completedDisconnectReclaimDoesNotReleaseAnotherExposedRoleOrCountAsWholeCommit() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = registered(ledger, group, ALICE);
        var bob = registered(ledger, group, BOB);
        var local = registered(ledger, group, INSTANCE);
        var reclaimed = new Ownership(INSTANCE, 4);
        var installed = new Boundary(Map.of(A, new Frontier(12, 5), B, new Frontier(32, 5)));
        ledger.requestConsolidationStops(group, true, 24).orElseThrow();
        assertTrue(ledger.recordConsolidationStopped(alice, ALICE, ALICE_FINAL, 25));
        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed, installed)));
        ledger.abortConsolidation(group.hold()).orElseThrow();
        assertTrue(ledger.recordConsolidationCanceled(local, INSTANCE, new CancelEvidence.Suppressed()));

        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(bob, reclaimed, installed)));
        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, OLD.get(A), installed)));
        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, new Ownership(INSTANCE, 2), installed)));
        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed,
                new Boundary(Map.of(A, new Frontier(11, 5), B, new Frontier(32, 5))))));
        assertTrue(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed, installed)));
        assertEquals(reclaimed, ledger.ownership(WORLD, A));
        assertEquals(reclaimed, ledger.ownership(WORLD, B));
        assertEquals(OLD.get(C), ledger.ownership(WORLD, C));
        assertTrue(held(ledger));
        assertTrue(ledger.prepareConsolidationCommit(group, 24).isEmpty());
        assertFalse(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Suppressed()));
        assertTrue(ledger.recordConsolidationCanceled(bob, BOB, new CancelEvidence.Suppressed()));
        assertTrue(released(ledger));
    }

    @Test
    void reclaimCannotRollBackAnInstalledFinalState() {
        var ledger = ledger();
        var group = start(ledger);
        var alice = registered(ledger, group, ALICE);
        registered(ledger, group, BOB);
        registered(ledger, group, INSTANCE);
        ledger.requestConsolidationStops(group, true, 24).orElseThrow();
        stopAndInstall(ledger, alice, ALICE, ALICE_FINAL, 25);
        ledger.abortConsolidation(group.hold()).orElseThrow();
        var reclaimed = new Ownership(INSTANCE, 4);
        var older = new Boundary(Map.of(A, new Frontier(15, 5), B, new Frontier(36, 6)));

        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed, older)));
        assertEquals(OLD.get(B), ledger.ownership(WORLD, B));
        assertTrue(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed, ALICE_FINAL.boundary())));
        assertEquals(reclaimed, ledger.ownership(WORLD, B));
    }

    @Test
    void reclaimRequiresOneCompletedTickForAllMembersOfOneHistory() {
        var ledger = new OwnershipLedger(100);
        var unit = new TransferUnit(WORLD, Set.of(A, B));
        var offer = ledger.offer(unit, INSTANCE, ALICE, 0).orElseThrow();
        var start = new Boundary(Map.of(A, new Frontier(4, 5), B, new Frontier(4, 5)));
        var installed = new Boundary(Map.of(A, new Frontier(5, 5), B, new Frontier(5, 5)));
        var stopped = new FinalState(Map.of(A, 4L, B, 4L), installed, new UUID(0, 27));
        assertTrue(ledger.ready(offer, ALICE, start, 0));
        assertTrue(ledger.requestStop(offer, true, 0));
        assertTrue(ledger.sourceStopped(offer, INSTANCE, stopped, 0));
        assertTrue(ledger.destinationInstalled(offer, ALICE, stopped, 0).isPresent());
        var old = new Ownership(ALICE, 1);
        var hold = ledger.reserveConsolidation(unit, Map.of(A, old, B, old), GRANTED).orElseThrow();
        assertTrue(ledger.bindConsolidationReadiness(hold).orElseThrow().recordPrepared(prepared(hold, ALICE,
                Map.of(FIRST, new HistoryBoundary(1, 5, Map.of(A, 5L, B, 5L))))));
        var history = new CompletedCycles.Frontier(1, 5, Map.of(chunk(A), new CompletedCycles.Boundary(5, 0),
                chunk(B), new CompletedCycles.Boundary(5, 0)), Set.of());
        var group = ledger.beginConsolidation(hold, Map.of(ALICE, new Scope(Map.of(FIRST, history), Set.of())), 21)
                .orElseThrow();
        var alice = expose(ledger, group, ALICE, 22);
        ledger.abortConsolidation(hold).orElseThrow();
        var reclaimed = new Ownership(INSTANCE, 2);
        var splitTick = new Boundary(Map.of(A, new Frontier(5, 5), B, new Frontier(6, 5)));

        assertFalse(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed, splitTick)));
        assertTrue(ledger.recordCompletedConsolidationReclaim(new Reclaim(alice, reclaimed, installed)));
    }

    @Test
    void neverUsesForeignLedgerEndpointOrReplacementSessionAsEvidence() {
        var ledger = ledger();
        var other = ledger();
        var group = start(ledger);
        var foreign = start(other);
        var alice = expose(ledger, group, ALICE, 22);
        var foreignAlice = expose(other, foreign, ALICE, 22);
        assertNotEquals(group.id().incarnation(), foreign.id().incarnation());
        assertEquals(group.id().sequence(), foreign.id().sequence());
        assertFalse(ledger.recordConsolidationRegistration(foreignAlice, ALICE, 23));
        var copiedEndpoint = new Endpoint(group, alice.source());
        assertEquals(alice, copiedEndpoint);
        assertFalse(ledger.recordConsolidationRegistration(copiedEndpoint, ALICE, 23));
        assertFalse(ledger.recordConsolidationRegistration(alice, new SubServer(new UUID(0, 98)), 23));
        ledger.abortConsolidation(group.hold()).orElseThrow();

        assertFalse(ledger.recordConsolidationCanceled(foreignAlice, ALICE, new CancelEvidence.Suppressed()));
        assertTrue(held(ledger));
        assertTrue(ledger.recordConsolidationCanceled(alice, ALICE, new CancelEvidence.Suppressed()));
        var replacement = ledger.reserveConsolidation(UNIT, OLD, 24).orElseThrow();
        prepare(ledger, replacement);
        var retry = ledger.beginConsolidation(replacement, SCOPE, 24).orElseThrow();
        assertTrue(retry.id().sequence() > group.id().sequence());
        assertFalse(ledger.recordConsolidationRegistration(alice, ALICE, 24));
        assertSame(replacement, retry.hold());
    }

    private static boolean held(OwnershipLedger ledger) {
        return ledger.view(UNIT, DEADLINE).members().values().stream()
                .allMatch(member -> member.reservation().isPresent());
    }

    private static boolean released(OwnershipLedger ledger) {
        return ledger.view(UNIT, DEADLINE).members().values().stream()
                .noneMatch(member -> member.reservation().isPresent());
    }

    private static Group start(OwnershipLedger ledger) {
        return ledger.beginConsolidation(hold(ledger), SCOPE, 21).orElseThrow();
    }

    private static ConsolidationHold hold(OwnershipLedger ledger) {
        var hold = ledger.reserveConsolidation(UNIT, OLD, GRANTED).orElseThrow();
        prepare(ledger, hold);
        return hold;
    }

    private static void prepare(OwnershipLedger ledger, ConsolidationHold hold) {
        var readiness = ledger.bindConsolidationReadiness(hold).orElseThrow();
        assertTrue(readiness.recordPrepared(prepared(hold, ALICE, Map.of(FIRST, ready(A, 1, 12),
                SECOND, ready(B, 2, 32)))));
        assertTrue(readiness.recordPrepared(prepared(hold, BOB, Map.of(THIRD, ready(C, 1, 7)))));
    }

    private static Endpoint expose(OwnershipLedger ledger, Group group, Owner owner, long now) {
        return ledger.exposeConsolidationAttempt(group, owner, now).orElseThrow();
    }

    private static Endpoint registered(OwnershipLedger ledger, Group group, Owner owner) {
        var endpoint = expose(ledger, group, owner, 22);
        var fence = new SourceHandoverFence(1);
        assertTrue(fence.openEpoch(9));
        var offer = endpoint.source().offer();
        assertTrue(fence.register(new SourceHandoverFence.Attempt(9, offer.id(), offer.unit(),
            offer.sourceGenerations())));
        assertTrue(ledger.recordConsolidationRegistration(endpoint, owner, 23));
        return endpoint;
    }

    private static void stopAndInstall(OwnershipLedger ledger, Endpoint endpoint, Owner owner,
                                       FinalState state, long now) {
        assertTrue(ledger.recordConsolidationStopped(endpoint, owner, state, now));
        assertTrue(ledger.recordConsolidationInstalled(endpoint, state, now));
    }

    private static HistoryBoundary ready(ChunkPos pos, long generation, long tick) {
        return new HistoryBoundary(generation, tick, Map.of(pos, 5L));
    }

    private static Receipt prepared(ConsolidationHold hold, SubServer owner, Map<History, HistoryBoundary> histories) {
        return new Receipt(new Observation(hold, owner, histories), new Observation(hold, owner, histories));
    }

    private static CompletedCycles.Chunk chunk(ChunkPos pos) {
        return new CompletedCycles.Chunk(WORLD.toString(), pos.x(), pos.z());
    }

    private static CompletedCycles.Frontier history(ChunkPos pos, long generation, long tick) {
        return new CompletedCycles.Frontier(generation, tick, Map.of(chunk(pos), new CompletedCycles.Boundary(5, 0)),
                Set.of());
    }

    private static FinalState stopped(ChunkPos pos, long base, long version, long id) {
        return new FinalState(Map.of(pos, base), new Boundary(Map.of(pos, new Frontier(base + 1, version))),
                new UUID(0, id));
    }

    private static OwnershipLedger ledger() {
        var ledger = new OwnershipLedger(100);
        transfer(ledger, A, INSTANCE, ALICE, 0, 0);
        transfer(ledger, B, INSTANCE, BOB, 4, 4);
        transfer(ledger, B, BOB, ALICE, 8, 8);
        transfer(ledger, C, INSTANCE, BOB, 12, 3);
        return ledger;
    }

    private static void transfer(OwnershipLedger ledger, ChunkPos pos, Owner source, Owner target, long now,
                                 long completedTick) {
        var offer = ledger.offer(new TransferUnit(WORLD, Set.of(pos)), source, target, now).orElseThrow();
        assertTrue(ledger.ready(offer, target, new Boundary(Map.of(pos, new Frontier(completedTick, 5))), now));
        assertTrue(ledger.requestStop(offer, true, now));
        var state = stopped(pos, completedTick, 5, now);
        assertTrue(ledger.sourceStopped(offer, source, state, now));
        assertTrue(ledger.destinationInstalled(offer, target, state, now).isPresent());
    }
}
