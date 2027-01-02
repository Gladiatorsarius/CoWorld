package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaObserverRuleTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Boundary SOUTH = new Boundary(new Chunk(2, 3), new Chunk(2, 4));
    private static final Position WEST_FACE = new Position(-17, 3, -24);
    private static final Position EAST_FACE = new Position(-16, 3, -24);
    private static final Position NORTH_FACE = new Position(37, 3, 63);
    private static final Position SOUTH_FACE = new Position(37, 3, 64);
    private static final String OBSERVER = "observer-fixture";
    private static final String STONE = "stone-fixture";

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void namesTheFamilyWhoseUpdatesItDecides() {
        assertEquals(Family.UPDATES_OBSERVERS, new VanillaObserverRule(token -> null).family());
    }

    @Test
    void watchesOrdinaryStoneAcrossNegativeXInTheUpdateDirection() {
        var result = check(EAST, Map.of(WEST_FACE, OBSERVER), Map.of(EAST_FACE, STONE),
                Direction.EAST, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(update(EAST_FACE, WEST_FACE)), true), result);
    }

    @Test
    void poweredObserverStillWatchesOrdinaryStoneAcrossPositiveZFromTheOtherSide() {
        var result = check(SOUTH, Map.of(NORTH_FACE, STONE), Map.of(SOUTH_FACE, OBSERVER),
                Direction.NORTH, true);

        assertEquals(new Detection(Status.RESOLVED, List.of(update(NORTH_FACE, SOUTH_FACE)), true), result);
    }

    @Test
    void doesNotTreatTheOutputFaceAsTheWatchedFace() {
        var result = check(EAST, Map.of(WEST_FACE, OBSERVER), Map.of(EAST_FACE, STONE),
                Direction.WEST, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void merelyTouchingObserverSideDoesNotMakeABoundaryEdge() {
        var result = check(EAST, Map.of(WEST_FACE, OBSERVER), Map.of(EAST_FACE, STONE),
                Direction.NORTH, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void watchedKnownAirCanChangeAcrossTheBoundary() {
        var result = check(EAST, Map.of(WEST_FACE, OBSERVER), Map.of(), Direction.EAST, false);

        assertEquals(new Detection(Status.RESOLVED, List.of(update(EAST_FACE, WEST_FACE)), true), result);
    }

    @Test
    void refusesAStateTheExactResolverDoesNotSupport() {
        var result = check(EAST, Map.of(WEST_FACE, OBSERVER), Map.of(EAST_FACE, "unknown-fixture"),
                Direction.EAST, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void refusesAWatchOutsideThePermittedBand() {
        var innerColumn = new Position(-18, 3, -24);
        var result = check(EAST, Map.of(innerColumn, OBSERVER), Map.of(), Direction.WEST, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void refusesAWatchBeyondBuildHeight() {
        var top = new Position(-17, 319, -24);
        var result = check(EAST, Map.of(top, OBSERVER), Map.of(), Direction.UP, false);

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void partialRegistryCannotPublishADisconnectionOrAnOwnershipEdge() {
        var index = index(VanillaObserverRuleTest::unexpectedRead);

        var result = index.evaluate(EAST, FIRST, FIRST, band(EAST, A, FIRST), band(EAST, B, FIRST));

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    private static Detection check(Boundary boundary, Map<Position, String> first,
                                   Map<Position, String> second, Direction facing, boolean powered) {
        var states = Map.of(OBSERVER, Blocks.OBSERVER.defaultBlockState()
                        .setValue(ObserverBlock.FACING, facing).setValue(ObserverBlock.POWERED, powered),
                STONE, Blocks.STONE.defaultBlockState());
        // Exercise the rule in isolation; the public index always rejects this partial registry.
        return index(states::get).evaluateValidated(summary(boundary, boundary.first(), first),
                summary(boundary, boundary.second(), second));
    }

    private static BorderBandIndex index(VanillaObserverRule.StateResolver resolver) {
        return new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL, new VanillaObserverRule(resolver)));
    }

    private static Summary summary(Boundary boundary, Chunk side, Map<Position, String> states) {
        return new Summary(DIMENSION, boundary, side, FIRST, ID, -64, 320, states);
    }

    private static BlockState unexpectedRead(String ignored) {
        return fail("Partial rules must not be evaluated by the public index");
    }

    private static Dependency update(Position watched, Position observer) {
        return new Dependency(Kind.UPDATE, List.of(Node.block(watched), Node.block(observer)));
    }
}
