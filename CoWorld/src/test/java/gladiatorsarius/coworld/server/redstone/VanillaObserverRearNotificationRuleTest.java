package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaObserverRearNotificationRuleTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Boundary SOUTH = new Boundary(new Chunk(2, 3), new Chunk(2, 4));
    private static final Position WEST_EDGE = new Position(-17, 3, -24);
    private static final Position EAST_EDGE = new Position(-16, 3, -24);
    private static final String OBSERVER = "observer-fixture";
    private static final String STONE = "stone-fixture";

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void namesTheFamilyWhoseUpdatesItDecides() {
        assertEquals(Family.UPDATES_OBSERVERS, new VanillaObserverRearNotificationRule(token -> null).family());
    }

    @Test
    void unpoweredObserverNotifiesRearAndAllFiveOtherNeighborsAcrossNegativeX() {
        var result = check(EAST, Map.of(WEST_EDGE, OBSERVER), Map.of(), Direction.WEST, false);

        assertEquals(Status.RESOLVED, result.status());
        assertTrue(result.connected());
        assertEquals(6, result.dependencies().size());
        assertEquals(Set.of(
                update(WEST_EDGE, EAST_EDGE),
                update(WEST_EDGE, EAST_EDGE, new Position(-15, 3, -24)),
                update(WEST_EDGE, EAST_EDGE, new Position(-16, 2, -24)),
                update(WEST_EDGE, EAST_EDGE, new Position(-16, 4, -24)),
                update(WEST_EDGE, EAST_EDGE, new Position(-16, 3, -25)),
                update(WEST_EDGE, EAST_EDGE, new Position(-16, 3, -23))
        ), Set.copyOf(result.dependencies()));
    }

    @Test
    void poweredAndUnpoweredObserverGiveTheSamePathsAcrossPositiveZFromTheOtherSide() {
        var observer = new Position(37, 3, 64);
        var rear = new Position(37, 3, 63);
        var first = Map.of(rear, STONE);
        var second = Map.of(observer, OBSERVER);
        var powered = check(SOUTH, first, second, Direction.SOUTH, true);
        var unpowered = check(SOUTH, first, second, Direction.SOUTH, false);

        assertTrue(powered.connected());
        assertTrue(powered.dependencies().contains(update(observer, rear)));
        assertEquals(unpowered, powered);
    }

    @Test
    void followsOneMoreStepFromTheRearOfAnInnerColumnObserver() {
        var observer = new Position(-18, 3, -24);
        var result = check(EAST, Map.of(observer, OBSERVER), Map.of(), Direction.WEST, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(update(observer, WEST_EDGE, EAST_EDGE)), true), result);
    }

    @Test
    void crossesAtTheSideOfARearBlockEvenWhenRearIsInTheSameChunk() {
        var rear = new Position(-17, 3, -23);
        var target = new Position(-16, 3, -23);
        var result = check(EAST, Map.of(WEST_EDGE, OBSERVER), Map.of(), Direction.NORTH, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(update(WEST_EDGE, rear, target)), true), result);
    }

    @Test
    void supportsVerticalRearWithinBuildHeight() {
        var rear = new Position(-17, 2, -24);
        var target = new Position(-16, 2, -24);
        var result = check(EAST, Map.of(WEST_EDGE, OBSERVER), Map.of(), Direction.UP, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(update(WEST_EDGE, rear, target)), true), result);
    }

    @Test
    void declinesWhenTheRearItselfIsOutsideTheBands() {
        var observer = new Position(-18, 3, -24);
        var result = check(EAST, Map.of(observer, OBSERVER), Map.of(), Direction.EAST, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void declinesWhenOneFanoutCellIsOutsideThePairedChunks() {
        var observer = new Position(-17, 3, -32);
        var result = check(EAST, Map.of(observer, OBSERVER), Map.of(), Direction.WEST, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void declinesWhenOneFanoutCellIsAboveBuildHeight() {
        var observer = new Position(-17, 319, -24);
        var result = check(EAST, Map.of(observer, OBSERVER), Map.of(), Direction.WEST, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void declinesWhenAnExplicitStateTokenCannotBeResolved() {
        var result = check(EAST, Map.of(WEST_EDGE, OBSERVER), Map.of(EAST_EDGE, "unknown-fixture"),
                Direction.WEST, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void ordinaryStatesDoNotProduceObserverNotifications() {
        var result = check(EAST, Map.of(WEST_EDGE, STONE), Map.of(EAST_EDGE, STONE), Direction.WEST, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void partialRegistryCannotPublishEvenAnEmptyBoundary() {
        var index = index(new VanillaObserverRearNotificationRule(ignored -> fail("Partial rules cannot run here")));

        var result = index.evaluate(EAST, FIRST, FIRST, band(EAST, A, FIRST), band(EAST, B, FIRST));

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    private static Detection check(Boundary boundary, Map<Position, String> first,
                                   Map<Position, String> second, Direction facing, boolean powered) {
        var states = Map.of(OBSERVER, Blocks.OBSERVER.defaultBlockState()
                        .setValue(ObserverBlock.FACING, facing).setValue(ObserverBlock.POWERED, powered),
                STONE, Blocks.STONE.defaultBlockState());
        // Only test the candidate paths. The public index rejects a partial registry.
        return index(new VanillaObserverRearNotificationRule(states::get)).evaluateValidated(
                summary(boundary, boundary.first(), first), summary(boundary, boundary.second(), second));
    }

    private static BorderBandIndex index(Rule rule) {
        return new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL, rule));
    }

    private static Summary summary(Boundary boundary, Chunk side, Map<Position, String> states) {
        return new Summary(DIMENSION, boundary, side, FIRST, ID, -64, 320, states);
    }

    private static Dependency update(Position... path) {
        return new Dependency(Kind.UPDATE, Arrays.stream(path).map(Node::block).toList());
    }
}
