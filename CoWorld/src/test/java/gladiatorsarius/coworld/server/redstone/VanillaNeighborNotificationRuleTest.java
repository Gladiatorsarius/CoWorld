package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaNeighborNotificationRuleTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Boundary SOUTH = new Boundary(new Chunk(2, 3), new Chunk(2, 4));
    private static final Position WEST_EDGE = new Position(-17, 3, -24);
    private static final Position EAST_EDGE = new Position(-16, 3, -24);
    private static final Position INNER = new Position(-18, 3, -24);
    private static final Position NORTH_EDGE = new Position(37, 3, 63);
    private static final Position SOUTH_EDGE = new Position(37, 3, 64);
    private static final String RECEIVER = "receiver-fixture";
    private static final String STONE = "stone-fixture";
    private static final String GLASS = "glass-fixture";
    private static final String OBSERVER = "observer-fixture";
    private static final String LAMP = "lamp-fixture";

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @ParameterizedTest
    @MethodSource("receivers")
    void everyModelledReceiverDependsOnItsCrossBorderNeighbour(BlockState receiver) {
        var result = check(EAST, Map.of(WEST_EDGE, RECEIVER), Map.of(EAST_EDGE, STONE),
                Map.of(RECEIVER, receiver, STONE, Blocks.STONE.defaultBlockState()));

        assertEquals(new Detection(Status.RESOLVED, List.of(update(EAST_EDGE, WEST_EDGE)), true), result);
    }

    static Stream<BlockState> receivers() {
        return Stream.of(
                Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedstoneWireBlock.POWER, 7),
                Blocks.REDSTONE_TORCH.defaultBlockState(),
                Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.EAST),
                Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.EAST),
                Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST),
                Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.NORTH),
                Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.NORTH),
                Blocks.PISTON_HEAD.defaultBlockState().setValue(PistonHeadBlock.FACING, Direction.NORTH),
                Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.NORTH),
                Blocks.DROPPER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.NORTH),
                Blocks.NOTE_BLOCK.defaultBlockState(),
                Blocks.REDSTONE_LAMP.defaultBlockState(),
                Blocks.OAK_DOOR.defaultBlockState(),
                Blocks.OAK_TRAPDOOR.defaultBlockState(),
                Blocks.OAK_FENCE_GATE.defaultBlockState(),
                Blocks.TNT.defaultBlockState(),
                Blocks.HOPPER.defaultBlockState(),
                Blocks.COMMAND_BLOCK.defaultBlockState(),
                Blocks.CRAFTER.defaultBlockState(),
                Blocks.RAIL.defaultBlockState(),
                Blocks.DETECTOR_RAIL.defaultBlockState(),
                Blocks.SKELETON_SKULL.defaultBlockState(),
                Blocks.BELL.defaultBlockState(),
                Blocks.BIG_DRIPLEAF.defaultBlockState(),
                Blocks.TEST_BLOCK.defaultBlockState(),
                Blocks.STRUCTURE_BLOCK.defaultBlockState(),
                Blocks.OAK_SHELF.defaultBlockState(),
                Blocks.COPPER_BULB.asList().get(0).defaultBlockState());
    }

    @Test
    void anObserverSendsNoNotificationOfItsOwn() {
        var result = check(EAST, Map.of(WEST_EDGE, OBSERVER), Map.of(EAST_EDGE, STONE),
                Map.of(OBSERVER, Blocks.OBSERVER.defaultBlockState()
                                .setValue(ObserverBlock.FACING, Direction.WEST),
                        STONE, Blocks.STONE.defaultBlockState()));

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void knownAirAcrossTheBorderStillNotifiesAReceiver() {
        var result = check(EAST, Map.of(WEST_EDGE, RECEIVER), Map.of(), fixtures());

        assertEquals(new Detection(Status.RESOLVED, List.of(update(EAST_EDGE, WEST_EDGE)), true), result);
    }

    @Test
    void aPistonFromTheOtherSideDependsOnItsCrossBorderNeighbour() {
        var result = check(SOUTH, Map.of(NORTH_EDGE, STONE), Map.of(SOUTH_EDGE, RECEIVER), fixtures());

        assertEquals(new Detection(Status.RESOLVED, List.of(update(NORTH_EDGE, SOUTH_EDGE)), true), result);
    }

    @Test
    void plainBlocksNotifyNothingAcrossTheBoundary() {
        var result = check(EAST, Map.of(WEST_EDGE, STONE), Map.of(EAST_EDGE, STONE), fixtures());

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void aVerticalNeighbourAddsNoEdgeAcrossTheBoundary() {
        var above = new Position(-17, 4, -24);
        var result = check(EAST, Map.of(WEST_EDGE, RECEIVER, above, STONE), Map.of(), fixtures());

        assertEquals(new Detection(Status.RESOLVED, List.of(update(EAST_EDGE, WEST_EDGE)), true), result);
    }

    @Test
    void anInnerColumnReceiverPublishesNothing() {
        var result = check(EAST, Map.of(INNER, RECEIVER), Map.of(), fixtures());

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void anUnmodelledBlockNextToASignalSourcePublishesTheEdge() {
        // The rule cannot prove the unmodelled cell does not react, so the edge is published: that keeps the two
        // chunks in one set, while a refusal left the boundary unresolved and an unresolved component cannot be
        // claimed either. The modelled receiver on the other side publishes its own edge back.
        var result = check(EAST, Map.of(WEST_EDGE, RECEIVER), Map.of(EAST_EDGE, GLASS), fixtures());

        assertEquals(new Detection(Status.RESOLVED,
                List.of(update(EAST_EDGE, WEST_EDGE), update(WEST_EDGE, EAST_EDGE)), true), result);
    }

    @Test
    void anUnmodelledBlockNextToAReactingNonSourcePublishesTheEdge() {
        var result = check(EAST, Map.of(WEST_EDGE, LAMP), Map.of(EAST_EDGE, GLASS), fixtures());

        assertEquals(new Detection(Status.RESOLVED,
                List.of(update(EAST_EDGE, WEST_EDGE), update(WEST_EDGE, EAST_EDGE)), true), result);
    }

    @Test
    void anUnmodelledBlockBesideAnInertCellStaysResolved() {
        var result = check(EAST, Map.of(WEST_EDGE, STONE), Map.of(EAST_EDGE, GLASS), fixtures());

        assertEquals(new Detection(Status.RESOLVED, List.of(), false), result);
    }

    @Test
    void refusesAStateTheExactResolverDoesNotSupport() {
        var result = check(EAST, Map.of(WEST_EDGE, "unknown-fixture"), Map.of(EAST_EDGE, STONE), fixtures());

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    @Test
    void partialRegistryCannotPublishEvenAnEmptyBoundary() {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL,
                (Rule) ignored -> fail("Partial rules cannot run here")));

        var result = index.evaluate(EAST, FIRST, FIRST, band(EAST, A, FIRST), band(EAST, B, FIRST));

        assertEquals(new Detection(Status.UNSUPPORTED, List.of(), false), result);
    }

    private static Detection check(Boundary boundary, Map<Position, String> first, Map<Position, String> second,
                                   Map<String, BlockState> fixtures) {
        var index = new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaNeighborNotificationRule(fixtures::get)));
        return index.evaluateValidated(summary(boundary, boundary.first(), first),
                summary(boundary, boundary.second(), second));
    }

    private static Map<String, BlockState> fixtures() {
        return Map.of(RECEIVER, Blocks.REDSTONE_WIRE.defaultBlockState(),
                STONE, Blocks.STONE.defaultBlockState(),
                GLASS, Blocks.GLASS.defaultBlockState(),
                OBSERVER, Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, Direction.WEST),
                LAMP, Blocks.REDSTONE_LAMP.defaultBlockState());
    }

    private static Summary summary(Boundary boundary, Chunk side, Map<Position, String> states) {
        return new Summary(DIMENSION, boundary, side, FIRST, ID, -64, 320, states);
    }

    private static Dependency update(Position sender, Position receiver) {
        return new Dependency(Kind.UPDATE, List.of(Node.block(sender), Node.block(receiver)));
    }

	@Test
	void namesTheFamilyWhoseUpdatesItDecides() {
		assertEquals(DependencyRuleRegistry.Family.UPDATES_OBSERVERS, new VanillaNeighborNotificationRule(token -> null).family());
	}
}
