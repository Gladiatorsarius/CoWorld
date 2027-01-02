package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.cyclesync.CompletedCycles;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Boundary;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Chunk;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.Frontier;
import gladiatorsarius.coworld.common.cyclesync.CompletedCycles.History;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.ownership.ConsolidationAttempts.Scope;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.HeldMember;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Ownership;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.SubServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static gladiatorsarius.coworld.server.ownership.OwnershipLedger.RealServer.INSTANCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsolidationScopeProjectionTest {
    private static final String WORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final SubServer SOURCE = new SubServer(new UUID(0, 1));
    private static final SubServer OTHER = new SubServer(new UUID(0, 2));
    private static final History FIRST = new History(WORLD, new UUID(0, 1));
    private static final History SECOND = new History(WORLD, new UUID(0, 2));
    private static final History THIRD = new History(WORLD, new UUID(0, 3));
    private static final ChunkPos A = new ChunkPos(0, 0);
    private static final ChunkPos B = new ChunkPos(1, 0);
    private static final ChunkPos C = new ChunkPos(2, 0);
    private static final long NOW = 104;
    private static final HeldMember LOCAL = new HeldMember(new Ownership(INSTANCE, 0),
            new OwnershipLedger.Frontier(18, 4));
    private static final HeldMember OTHER_MEMBER = new HeldMember(new Ownership(OTHER, 8), null);
    private static final Frontier PAIR = new Frontier(7, 31, Map.of(chunk(A), new Boundary(4, 9),
            chunk(B), new Boundary(5, 11)), Set.of());

    @Test
    void keepsWholeHistoriesWithDistinctInstalledTicksVersionsAndInputFrontiers() {
        var third = single(8, 47, chunk(C));
        var cycles = cycles(Map.of(FIRST, PAIR, SECOND, third), Set.of());

        var scope = ConsolidationScopeProjection.project(WORLD, SOURCE,
                Map.of(A, held(7), B, held(7), C, held(8)), cycles).orElseThrow();

        assertEquals(new Scope(Map.of(FIRST, PAIR, SECOND, third), Set.of()), scope);
        assertSame(PAIR, scope.histories().get(FIRST));
        assertSame(third, scope.histories().get(SECOND));
    }

    @Test
    void ignoresUnrelatedPausedHistoriesAndSameCoordinatesInAnotherDimension() {
        var nether = new History(NETHER, new UUID(0, 4));
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A)), SECOND, single(7, 31, chunk(B)),
                nether, single(7, 31, new Chunk(NETHER, A.x(), A.z())),
                THIRD, new Frontier(7, 31, Map.of(), Set.of(new UUID(0, 5)))), Set.of(SECOND, nether));

        var scope = ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(7)), cycles).orElseThrow();

        assertEquals(Set.of(FIRST), scope.histories().keySet());
        assertTrue(scope.paused().isEmpty());
    }

    @Test
    void refusesHistoryThatStraddlesTheHeldPartition() {
        var cycles = cycles(Map.of(FIRST, PAIR), Set.of());

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(7)), cycles).isEmpty());
    }

    @Test
    void refusesPausedMemberHistory() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of(FIRST));

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(7)), cycles).isEmpty());
    }

    @Test
    void refusesMissingMember() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(7), B, held(7)), cycles).isEmpty());
    }

    @Test
    void receiverCannotSupplyADuplicateMemberAcrossHistories() {
        var duplicate = Map.of(FIRST, PAIR, SECOND, single(7, 31, chunk(B)));

        assertThrows(IllegalArgumentException.class, () -> cycles(duplicate, Set.of()));
    }

    @Test
    void refusesMemberFromDifferentDimension() {
        var nether = new History(NETHER, new UUID(0, 4));
        var cycles = cycles(Map.of(nether, single(7, 31, new Chunk(NETHER, A.x(), A.z()))), Set.of());

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(7)), cycles).isEmpty());
    }

    @Test
    void refusesMemberFromDifferentGeneration() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(8)), cycles).isEmpty());
    }

    @Test
    void refusesIntersectingHistoryWithAnEntityGroup() {
        var mixed = new Frontier(7, 31, PAIR.chunks(), Set.of(new UUID(0, 4)));
        var cycles = cycles(Map.of(FIRST, mixed), Set.of());

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, held(7), B, held(7)), cycles).isEmpty());
    }

    @Test
    void refusesHeldMembersFromAnotherSource() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        var otherMember = new HeldMember(new Ownership(OTHER, 7), null);

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, otherMember), cycles).isEmpty());
    }

    @Test
    void refusesRealServerOwnedHeldMember() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        var localMember = new HeldMember(new Ownership(OwnershipLedger.RealServer.INSTANCE, 7), null);

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, localMember), cycles).isEmpty());
    }

    @Test
    void refusesReceiverFromAnotherSession() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        var otherMember = new HeldMember(new Ownership(OTHER, 7), null);

        assertTrue(ConsolidationScopeProjection.project(WORLD, OTHER, Map.of(A, otherMember), cycles).isEmpty());
    }

    @Test
    void refusesInstalledHistoryBelowAHeldFloor() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        var member = new HeldMember(new Ownership(SOURCE, 7), new OwnershipLedger.Frontier(32, 4));

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(A, member), cycles).isEmpty());
    }

    @Test
    void refusesEmptyPartition() {
        var cycles = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.project(WORLD, SOURCE, Map.of(), cycles).isEmpty());
    }

    @Test
    void composesExactOwnerScopesWithoutCombiningHistoryClocks() {
        var source = single(7, 31, chunk(A));
        var other = single(8, 47, chunk(B));
        var local = localScope(18);
        var result = ConsolidationScopeProjection.compose(unit(A, B, C),
                Map.of(A, held(7), B, OTHER_MEMBER, C, LOCAL),
                Map.of(SOURCE, cycles(Map.of(FIRST, source), Set.of()),
                        OTHER, cycles(OTHER, Map.of(SECOND, other), Set.of())), local, NOW).orElseThrow();

        assertEquals(Map.of(SOURCE, new Scope(Map.of(FIRST, source), Set.of()),
                OTHER, new Scope(Map.of(SECOND, other), Set.of()), INSTANCE, local), result);
    }

    @Test
    void remoteOnlyHoldNeedsNoLocalEvidence() {
        var frontier = single(7, 31, chunk(A));
        var result = ConsolidationScopeProjection.compose(unit(A), Map.of(A, held(7)),
                Map.of(SOURCE, cycles(Map.of(FIRST, frontier), Set.of())), null, NOW).orElseThrow();

        assertEquals(Map.of(SOURCE, new Scope(Map.of(FIRST, frontier), Set.of())), result);
    }

    @Test
    void localOnlyHoldNeedsNoReceiver() {
        var scope = localScope(18);
        var result = ConsolidationScopeProjection.compose(unit(C), Map.of(C, LOCAL), Map.of(), scope, NOW);

        assertEquals(Map.of(INSTANCE, scope), result.orElseThrow());
    }

    @Test
    void missingRemoteReceiverDeclinesTheWholeHold() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, B), Map.of(A, held(7), B, OTHER_MEMBER),
                Map.of(SOURCE, receiver), null, NOW).isEmpty());
    }

    @Test
    void receiverBoundToAnotherSessionDeclinesTheWholeHold() {
        var wrongReceiver = cycles(Map.of(SECOND, single(8, 47, chunk(B))), Set.of());
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, B), Map.of(A, held(7), B, OTHER_MEMBER),
                Map.of(SOURCE, receiver, OTHER, wrongReceiver), null, NOW).isEmpty());
    }

    @Test
    void timedOutReceiverCannotSupplyPreviouslyInstalledHistory() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A), Map.of(A, held(7)),
                Map.of(SOURCE, receiver), null, 105).isEmpty());
    }

    @Test
    void fencedReceiverCannotSupplyHistory() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        receiver.beginBaselineFence(12);

        assertTrue(ConsolidationScopeProjection.compose(unit(A), Map.of(A, held(7)),
                Map.of(SOURCE, receiver), null, NOW).isEmpty());
    }

    @Test
    void missingLocalProofDeclinesEvenWithCompleteRemoteCoverage() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, C), Map.of(A, held(7), C, LOCAL),
                Map.of(SOURCE, receiver), null, NOW).isEmpty());
    }

    @Test
    void staleLocalProofDeclinesTheWholeHold() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, C), Map.of(A, held(7), C, LOCAL),
                Map.of(SOURCE, receiver), localScope(17), NOW).isEmpty());
    }

    @Test
    void refusesIncompleteLocalPartition() {
        assertTrue(ConsolidationScopeProjection.compose(unit(B, C), Map.of(B, LOCAL, C, LOCAL),
                Map.of(), localScope(18), NOW).isEmpty());
    }

    @Test
    void refusesLocalHistoryCrossingIntoRemotePartition() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        var mixed = new Frontier(0, 18, Map.of(chunk(A), new Boundary(4, 9),
                chunk(C), new Boundary(4, 9)), Set.of());
        var scope = new Scope(Map.of(THIRD, mixed), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, C), Map.of(A, held(7), C, LOCAL),
                Map.of(SOURCE, receiver), scope, NOW).isEmpty());
    }

    @Test
    void pausedLocalHistoryDeclinesTheWholeHold() {
        var paused = new Scope(localScope(18).histories(), Set.of(THIRD));

        assertTrue(ConsolidationScopeProjection.compose(unit(C), Map.of(C, LOCAL), Map.of(), paused, NOW).isEmpty());
    }

    @Test
    void pausedRemoteHistoryDeclinesTheWholeHold() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of(FIRST));

        assertTrue(ConsolidationScopeProjection.compose(unit(A, C), Map.of(A, held(7), C, LOCAL),
                Map.of(SOURCE, receiver), localScope(18), NOW).isEmpty());
    }

    @Test
    void refusesWholeHistoryCrossingCommittedOwnerPartitions() {
        var other = cycles(OTHER, Map.of(SECOND, single(7, 47, chunk(B))), Set.of());
        var otherMember = new HeldMember(new Ownership(OTHER, 7), null);

        assertTrue(ConsolidationScopeProjection.compose(unit(A, B), Map.of(A, held(7), B, otherMember),
                Map.of(SOURCE, cycles(Map.of(FIRST, PAIR), Set.of()), OTHER, other), null, NOW).isEmpty());
    }

    @Test
    void refusesSameHistoryIdentitySplitBetweenOwners() {
        var source = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());
        var other = cycles(OTHER, Map.of(FIRST, single(8, 47, chunk(B))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, B), Map.of(A, held(7), B, OTHER_MEMBER),
                Map.of(SOURCE, source, OTHER, other), null, NOW).isEmpty());
    }

    @Test
    void refusesMissingRemoteMemberEvenWithAnotherCompletePartition() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, B, C), Map.of(A, held(7), B, held(7), C, LOCAL),
                Map.of(SOURCE, receiver), localScope(18), NOW).isEmpty());
    }

    @Test
    void refusesHeldRosterMissingAUnitMember() {
        var receiver = cycles(Map.of(FIRST, single(7, 31, chunk(A))), Set.of());

        assertTrue(ConsolidationScopeProjection.compose(unit(A, B), Map.of(A, held(7)),
                Map.of(SOURCE, receiver), null, NOW).isEmpty());
    }

    private static TransferUnit unit(ChunkPos... chunks) {
        return new TransferUnit(Identifier.withDefaultNamespace("overworld"), Set.of(chunks));
    }

    private static Scope localScope(long tick) {
        return new Scope(Map.of(THIRD, single(0, tick, chunk(C))), Set.of());
    }

    private static CompletedCycles cycles(Map<History, Frontier> histories, Set<History> paused) {
        return cycles(SOURCE, histories, paused);
    }

    private static CompletedCycles cycles(SubServer source, Map<History, Frontier> histories, Set<History> paused) {
        var floors = new HashMap<Chunk, Long>();
        histories.values().forEach(frontier -> frontier.chunks().keySet().forEach(chunk -> floors.put(chunk, 0L)));
        return new CompletedCycles(source.sessionId(), 12, histories, paused, floors, 100, 5, 8, 1024);
    }

    private static Frontier single(long generation, long tick, Chunk chunk) {
        return new Frontier(generation, tick, Map.of(chunk, new Boundary(4, 9)), Set.of());
    }

    private static Chunk chunk(ChunkPos pos) {
        return new Chunk(WORLD, pos.x(), pos.z());
    }

    private static HeldMember held(long generation) {
        return new HeldMember(new Ownership(SOURCE, generation), null);
    }

    @Test
    void tickZeroIsARealTickAndComposes() {
        var frontier = single(7, 31, chunk(A));

        var result = ConsolidationScopeProjection.compose(unit(A), Map.of(A, held(7)),
                Map.of(SOURCE, cycles(Map.of(FIRST, frontier), Set.of())), null, 0);

        assertTrue(result.isPresent(), "tick zero was refused as if it were a negative tick");
    }
}
