package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import gladiatorsarius.coworld.common.redstone.BandTokens;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaDirectedSignalRuleTest {
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, D);
    private static final Position WEST = new Position(-17, 3, -24);
    private static final Position EAST = new Position(-16, 3, -24);
    private static final Position NORTH = new Position(-24, 3, -17);
    private static final Position SOUTH = new Position(-24, 3, -16);
    private static final String FIRST_STATE = "first-fixture";
    private static final String SECOND_STATE = "second-fixture";
    private static final Detection NO_MATCH = new Detection(Status.RESOLVED, List.of(), false);
    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aWireFacingAWireAcrossTheSeamIsLeftToTheDustFamily() {
        var result = indexWithDustLinks().evaluateValidated(
                summary(X, X.first(), Map.of(WEST, FIRST_STATE)),
                summary(X, X.second(), Map.of(EAST, SECOND_STATE)));

        assertEquals(Status.RESOLVED, result.status(),
                "a wire facing a wire must not refuse the boundary, or no border a wire crosses could resolve");
        assertTrue(result.dependencies().isEmpty(), "the directed-signal rule publishes no wire-to-wire edge");
    }

    private static BorderBandIndex indexWithDustLinks() {
        return new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL,
                new VanillaDirectedSignalRule(Map.of(FIRST_STATE, Blocks.REDSTONE_WIRE.defaultBlockState(),
                        SECOND_STATE, Blocks.REDSTONE_WIRE.defaultBlockState())::get, true)));
    }

    @Test
    void unpoweredRepeaterFeedsComparatorRearAcrossNegativeX() {
        var result = across(X, WEST, EAST, repeater(Direction.WEST), comparator(Direction.WEST));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void unpoweredComparatorFeedsRepeaterRearFromSecondChunkAcrossNegativeZ() {
        var result = across(Z, NORTH, SOUTH, repeater(Direction.SOUTH), comparator(Direction.SOUTH));

        assertEquals(signal(SOUTH, NORTH), result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"NORTH", "SOUTH"})
    void comparatorCanFeedEitherSideOfAnAlreadyLockedRepeater(Direction rear) {
        var locked = repeater(rear).setValue(RepeaterBlock.LOCKED, true);

        var result = across(X, WEST, EAST, comparator(Direction.WEST), locked);

        assertEquals(signal(WEST, EAST), result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"EAST", "WEST"})
    void repeaterCanFeedEitherComparatorSide(Direction rear) {
        var result = across(Z, NORTH, SOUTH, repeater(Direction.NORTH), comparator(rear));

        assertEquals(signal(NORTH, SOUTH), result);
    }

    @Test
    void sourceDoesNotEmitAcrossItsSideEvenWhenPowered() {
        var powered = repeater(Direction.NORTH).setValue(DiodeBlock.POWERED, true);

        var result = across(X, WEST, EAST, powered, comparator(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void sourceDoesNotEmitAcrossItsRearEvenWhenPowered() {
        var powered = comparator(Direction.EAST).setValue(DiodeBlock.POWERED, true);

        var result = across(X, WEST, EAST, powered, repeater(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void opposingOutputFacesDoNotReadEachOther() {
        var result = across(X, WEST, EAST, repeater(Direction.WEST), comparator(Direction.EAST));

        assertEquals(NO_MATCH, result);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void observerFeedsRepeaterRearAcrossNegativeXRegardlessOfPower(boolean powered) {
        var source = observer(Direction.WEST).setValue(ObserverBlock.POWERED, powered);

        var result = across(X, WEST, EAST, source, repeater(Direction.WEST));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void unpoweredObserverFeedsComparatorRearFromSecondChunkAcrossNegativeZ() {
        var result = across(Z, NORTH, SOUTH, comparator(Direction.SOUTH), observer(Direction.SOUTH));

        assertEquals(signal(SOUTH, NORTH), result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"NORTH", "SOUTH"})
    void unpoweredObserverFeedsEitherComparatorSide(Direction rear) {
        var result = across(X, WEST, EAST, observer(Direction.WEST), comparator(rear));

        assertEquals(signal(WEST, EAST), result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"EAST", "WEST"})
    void poweredObserverDoesNotFeedEitherRepeaterSide(Direction rear) {
        var powered = observer(Direction.NORTH).setValue(ObserverBlock.POWERED, true);

        var result = across(Z, NORTH, SOUTH, powered, repeater(rear));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void observerAndRepeaterOutputFacesDoNotReadEachOther() {
        var result = across(X, WEST, EAST, observer(Direction.WEST), repeater(Direction.EAST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void observerAndComparatorOutputFacesDoNotReadEachOther() {
        var result = across(Z, NORTH, SOUTH, observer(Direction.NORTH), comparator(Direction.SOUTH));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void diodeOutputTowardAnObserversWatchedFaceIsNotSignalInput() {
        var result = across(X, WEST, EAST, observer(Direction.EAST), repeater(Direction.EAST));

        assertEquals(NO_MATCH, result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, mode = EnumSource.Mode.EXCLUDE, names = "WEST")
    void poweredObserverNeverEmitsThroughTheWatchedFaceOrAnySide(Direction watched) {
        var powered = observer(watched).setValue(ObserverBlock.POWERED, true);

        var result = across(X, WEST, EAST, powered, comparator(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void redstoneBlockFeedsRepeaterRearAcrossNegativeX() {
        var result = across(X, WEST, EAST, Blocks.REDSTONE_BLOCK.defaultBlockState(), repeater(Direction.WEST));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void redstoneBlockFeedsComparatorRearFromSecondChunkAcrossNegativeZ() {
        var result = across(Z, NORTH, SOUTH, comparator(Direction.SOUTH), Blocks.REDSTONE_BLOCK.defaultBlockState());

        assertEquals(signal(SOUTH, NORTH), result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"NORTH", "SOUTH"})
    void redstoneBlockFeedsEitherComparatorSide(Direction rear) {
        var result = across(X, WEST, EAST, Blocks.REDSTONE_BLOCK.defaultBlockState(), comparator(rear));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void redstoneBlockCannotLockRepeaterFromTheSide() {
        var result = across(Z, NORTH, SOUTH, Blocks.REDSTONE_BLOCK.defaultBlockState(), repeater(Direction.EAST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void refusesTheSeamWhenAComparatorOutputsIntoARedstoneBlock() {
        // The block cannot feed the output face, but the reverse edge has no receiver predicate.
        var result = across(X, WEST, EAST, Blocks.REDSTONE_BLOCK.defaultBlockState(), comparator(Direction.EAST));

        assertEquals(REFUSED, result);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void standingTorchFeedsRepeaterRearRegardlessOfWhetherLit(boolean lit) {
        var result = across(X, WEST, EAST, standingTorch(lit), repeater(Direction.WEST));

        assertEquals(signal(WEST, EAST), result);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void wallTorchFeedsComparatorRearFromSecondChunkRegardlessOfWhetherLit(boolean lit) {
        var result = across(Z, NORTH, SOUTH, comparator(Direction.SOUTH), wallTorch(Direction.NORTH, lit));

        assertEquals(signal(SOUTH, NORTH), result);
    }

    @Test
    void wallTorchAlsoFeedsRepeaterRearPerpendicularToItsAttachment() {
        var result = across(X, WEST, EAST, wallTorch(Direction.NORTH, false), repeater(Direction.WEST));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void wallTorchDoesNotEmitTowardItsAttachmentEvenWhenLit() {
        var result = across(X, WEST, EAST, wallTorch(Direction.WEST, true), repeater(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void litStandingTorchDoesNotFeedComparatorSide() {
        var result = across(X, WEST, EAST, standingTorch(true), comparator(Direction.NORTH));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void litWallTorchDoesNotFeedComparatorSide() {
        var result = across(Z, NORTH, SOUTH, wallTorch(Direction.SOUTH, true), comparator(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void litStandingTorchCannotLockRepeaterFromTheSide() {
        var result = across(Z, NORTH, SOUTH, standingTorch(true), repeater(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void litWallTorchCannotLockRepeaterFromTheSide() {
        var result = across(X, WEST, EAST, wallTorch(Direction.EAST, true), repeater(Direction.SOUTH));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void dustFeedsRepeaterRearAcrossNegativeX() {
        var result = across(X, WEST, EAST, dust(), repeater(Direction.WEST));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void dustFeedsComparatorRearFromSecondChunkAcrossNegativeZ() {
        var result = across(Z, NORTH, SOUTH, comparator(Direction.SOUTH), dust());

        assertEquals(signal(SOUTH, NORTH), result);
    }

    @ParameterizedTest
    @EnumSource(value = Direction.class, names = {"NORTH", "SOUTH"})
    void dustFeedsEitherComparatorSide(Direction rear) {
        var result = across(X, WEST, EAST, dust(), comparator(rear));

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void dustDoesNotLockRepeaterFromTheSide() {
        var result = across(Z, NORTH, SOUTH, dust(), repeater(Direction.EAST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void refusesTheSeamWhenADiodeOutputsIntoDust() {
        // The dust cannot feed the output face, but the reverse edge has no dust receiver predicate.
        var result = across(X, WEST, EAST, dust(), comparator(Direction.EAST));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesDustOutputAtAnOccupiedTargetWithoutAReceiverPredicate() {
        var result = across(X, WEST, EAST, dust(), Blocks.REDSTONE_LAMP.defaultBlockState());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesTheSeamWhenDustFacesDustWithoutADustLinkRule() {
        var result = across(X, WEST, EAST, dust(), dust());

        assertEquals(REFUSED, result);
    }

    @Test
    void aStandingTorchPublishesItsEdgeIntoAnOccupiedTargetAcrossTheSeam() {
        // A torch gives its signal to every face of the cell beside it, so a mechanism across the seam reads it
        // whatever the contraption is doing. The potential edge widens the dependency set; refusing would leave the
        // border unresolved for as long as the torch stands.
        var result = across(X, WEST, EAST, standingTorch(false), Blocks.REDSTONE_LAMP.defaultBlockState());

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void aRedstoneBlockPublishesItsEdgeIntoAnOccupiedTargetAcrossTheSeam() {
        var result = across(X, WEST, EAST, Blocks.REDSTONE_BLOCK.defaultBlockState(),
                Blocks.REDSTONE_LAMP.defaultBlockState());

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void aWallTorchPublishesItsEdgeIntoAnOccupiedTargetAcrossTheSeam() {
        // A wall torch outputs on every face except the one it is attached to. Facing east means it is attached on
        // its west side, away from the seam, so the mechanism across the seam reads it.
        var result = across(X, WEST, EAST, Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                .setValue(RedstoneWallTorchBlock.FACING, Direction.EAST), Blocks.REDSTONE_LAMP.defaultBlockState());

        assertEquals(signal(WEST, EAST), result);
    }

    @Test
    void theFullRuleSetStillRefusesAWireIntoALampAcrossTheSeam() {
        // The narrowing covers the three constant sources only. A wire's power into a mechanism across the seam is the
        // read no rule proves, so the full rule set must keep refusing it rather than resolve on a guess.
        var tokens = new BandTokens();
        var index = new BorderBandIndex(DIMENSION, -64, 320,
                VanillaRuleRegistry.vanilla(tokens).registry("26.3", "gametest"));

        var result = index.evaluateValidated(
                summary(X, A, Map.of(WEST, tokens.apply(dust()))),
                summary(X, B, Map.of(EAST, tokens.apply(Blocks.REDSTONE_LAMP.defaultBlockState()))));

        assertEquals(Status.UNSUPPORTED, result.status(), "a wire into a lamp must still refuse");
    }

    @Test
    void theFullRuleSetPublishesALeverIntoALampAcrossTheSeam() {
        // A lever's signal is face-independent too. This rule does not model it, so the edge is published instead of
        // refused: that widens the set the unit keeps together, while a refusal left the boundary unresolved and an
        // unresolved component cannot be claimed either.
        var tokens = new BandTokens();
        var index = new BorderBandIndex(DIMENSION, -64, 320,
                VanillaRuleRegistry.vanilla(tokens).registry("26.3", "gametest"));

        var result = index.evaluateValidated(
                summary(X, A, Map.of(WEST, tokens.apply(Blocks.LEVER.defaultBlockState()))),
                summary(X, B, Map.of(EAST, tokens.apply(Blocks.REDSTONE_LAMP.defaultBlockState()))));

        assertEquals(Status.RESOLVED, result.status(), "a lever into a lamp must resolve on a published edge");
    }

    @Test
    void theFullRuleSetKeepsItsEdgesWhenATorchFacesALampAcrossTheSeam() {
        // The same boundary through the whole vanilla rule set: this rule's potential edge and the neighbour
        // notification the lamp receives are both published, so the boundary resolves on real edges rather than on a
        // rule's silence.
        var tokens = new BandTokens();
        var registry = VanillaRuleRegistry.vanilla(tokens).registry("26.3", "gametest");
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry);

        var result = index.evaluateValidated(
                summary(X, A, Map.of(WEST, tokens.apply(standingTorch(false)))),
                summary(X, B, Map.of(EAST, tokens.apply(Blocks.REDSTONE_LAMP.defaultBlockState()))));

        assertEquals(Status.RESOLVED, result.status(), "the full rule set must resolve a torch facing a lamp");
        assertTrue(result.dependencies().stream().anyMatch(edge -> edge.kind() == Kind.SIGNAL
                        && edge.path().contains(Node.block(WEST)) && edge.path().contains(Node.block(EAST))),
                "this rule must publish the torch's SIGNAL edge, got " + result.dependencies());
        assertTrue(result.dependencies().stream().anyMatch(edge -> edge.kind() == Kind.UPDATE
                        && edge.path().contains(Node.block(WEST)) && edge.path().contains(Node.block(EAST))),
                "the neighbour-notification rule must publish the lamp's UPDATE edge, got " + result.dependencies());
    }

    @Test
    void refusesObserverOutputWithAnUnresolvedReceiver() {
        var index = index(Map.of(FIRST_STATE, observer(Direction.WEST))::get);

        var result = index.evaluateValidated(summary(X, A, Map.of(WEST, FIRST_STATE)),
                summary(X, B, Map.of(EAST, SECOND_STATE)));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesObserverOutputAtAnOccupiedTargetWithoutAReceiverPredicate() {
        var result = across(X, WEST, EAST, observer(Direction.WEST), Blocks.REDSTONE_LAMP.defaultBlockState());

        assertEquals(REFUSED, result);
    }

    @Test
    void knownAirNeedsNoResolverOrReceiverPredicate() {
        var index = index(token -> {
            assertEquals(FIRST_STATE, token);
            return repeater(Direction.WEST);
        });

        var result = index.evaluateValidated(summary(X, A, Map.of(WEST, FIRST_STATE)), band(X, B, FIRST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void refusesAnUnresolvedSeamStateEvenWithKnownAirOpposite() {
        var result = index(token -> null).evaluateValidated(
                summary(X, A, Map.of(WEST, FIRST_STATE)), band(X, B, FIRST));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAnOutputWithAnUnresolvedReceiver() {
        var index = index(Map.of(FIRST_STATE, repeater(Direction.WEST))::get);

        var result = index.evaluateValidated(summary(X, A, Map.of(WEST, FIRST_STATE)),
                summary(X, B, Map.of(EAST, SECOND_STATE)));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAnOutputWhenTheOccupiedTargetHasNoDeclaredReceiverPredicate() {
        var result = across(X, WEST, EAST, repeater(Direction.WEST), Blocks.REDSTONE_LAMP.defaultBlockState());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAPressurePlateAtARepeaterRear() {
        // BasePressurePlateBlock is a signal source with ownSignal 15, so Level.getSignal powers the rear.
        var result = across(X, WEST, EAST, Blocks.STONE_PRESSURE_PLATE.defaultBlockState(), repeater(Direction.WEST));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesALeverAtARepeaterRear() {
        var result = across(X, WEST, EAST, Blocks.LEVER.defaultBlockState(), repeater(Direction.WEST));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAButtonAtARepeaterRear() {
        var result = across(X, WEST, EAST, Blocks.STONE_BUTTON.defaultBlockState(), repeater(Direction.WEST));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesADetectorRailAtARepeaterRear() {
        var result = across(Z, NORTH, SOUTH, Blocks.DETECTOR_RAIL.defaultBlockState(), repeater(Direction.NORTH));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAChestAtAComparatorRear() {
        // A comparator rear read also takes an analog output, which the rule does not model.
        var result = across(X, WEST, EAST, Blocks.CHEST.defaultBlockState(), comparator(Direction.WEST));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAnUnlistedSignalSourceAtAComparatorSide() {
        // The named sources read 0 from a comparator side, but the rule does not model which
        // directions an unmodelled source's direct signal reaches, so the side read is refused.
        var result = across(X, WEST, EAST, Blocks.LEVER.defaultBlockState(), comparator(Direction.NORTH));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesTheWholeSeamWhenOneSourceIsUnmodelled() {
        var plate = new Position(-17, 3, -23);
        var plateAcross = new Position(-16, 3, -23);
        var index = index(Map.of("dust", dust(), "comparator", comparator(Direction.WEST),
                "plate", Blocks.STONE_PRESSURE_PLATE.defaultBlockState(), "repeater", repeater(Direction.WEST))::get);

        var result = index.evaluateValidated(
                summary(X, A, Map.of(WEST, "dust", plate, "plate")),
                summary(X, B, Map.of(EAST, "comparator", plateAcross, "repeater")));

        assertEquals(REFUSED, result);
    }

    @Test
    void doesNotRefuseANonSourceBlockAtARepeaterRear() {
        // Scope guard: stone is not a signal source, so this rule projects no edge here. A strongly
        // powered conductor at a rear belongs to the conductor family, not to a disconnection proof.
        var result = across(X, WEST, EAST, Blocks.STONE.defaultBlockState(), repeater(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void unlistedSignalSourceAtARepeaterSideCannotLockIt() {
        // A repeater side reads diode direct signals only, so an unmodelled source there is no input.
        var result = across(Z, NORTH, SOUTH, Blocks.LEVER.defaultBlockState(), repeater(Direction.WEST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void ignoresInnerColumnsAndOtherBoundariesAtACorner() {
        var corner = new Position(-17, 3, -17);
        var inner = new Position(-18, 3, -17);
        var index = index(token -> {
            assertEquals(FIRST_STATE, token);
            return comparator(Direction.NORTH);
        });

        var result = index.evaluateValidated(summary(X, A, Map.of(corner, FIRST_STATE, inner, SECOND_STATE)),
                band(X, B, FIRST));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void partialRegistryCannotPublishAnOwnershipDecision() {
        var index = index(token -> fail("The public index must not evaluate a partial registry"));

        var result = index.evaluate(X, FIRST, FIRST, summary(X, A, Map.of(WEST, FIRST_STATE)), band(X, B, FIRST));

        assertEquals(REFUSED, result);
    }

    private static Detection across(Boundary boundary, Position first, Position second,
                                    BlockState firstState, BlockState secondState) {
        // Exercise only this rule. The public index always refuses this partial registry.
        return index(Map.of(FIRST_STATE, firstState, SECOND_STATE, secondState)::get).evaluateValidated(
                summary(boundary, boundary.first(), Map.of(first, FIRST_STATE)),
                summary(boundary, boundary.second(), Map.of(second, SECOND_STATE)));
    }

    private static BorderBandIndex index(VanillaObserverRule.StateResolver resolver) {
        return new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaDirectedSignalRule(resolver)));
    }

    private static Summary summary(Boundary boundary, Chunk side, Map<Position, String> states) {
        return new Summary(DIMENSION, boundary, side, FIRST, ID, -64, 320, states);
    }

    private static BlockState observer(Direction watched) {
        return Blocks.OBSERVER.defaultBlockState().setValue(ObserverBlock.FACING, watched);
    }

    private static BlockState standingTorch(boolean lit) {
        return Blocks.REDSTONE_TORCH.defaultBlockState().setValue(RedstoneTorchBlock.LIT, lit);
    }

    private static BlockState wallTorch(Direction facing, boolean lit) {
        return Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, facing)
                .setValue(RedstoneTorchBlock.LIT, lit);
    }

    private static BlockState dust() {
        // Default power is 0: the rule projects potential output, so power never gates an edge.
        return Blocks.REDSTONE_WIRE.defaultBlockState();
    }

    private static BlockState repeater(Direction rear) {
        return Blocks.REPEATER.defaultBlockState().setValue(DiodeBlock.FACING, rear);
    }

    private static BlockState comparator(Direction rear) {
        return Blocks.COMPARATOR.defaultBlockState().setValue(DiodeBlock.FACING, rear);
    }

    private static Detection signal(Position from, Position to) {
        return new Detection(Status.RESOLVED, List.of(new Dependency(Kind.SIGNAL,
                List.of(Node.block(from), Node.block(to)))), true);
    }

	@Test
	void namesTheFamilyWhoseUpdatesItDecides() {
		assertEquals(DependencyRuleRegistry.Family.SIGNAL, new VanillaDirectedSignalRule(token -> null).family());
	}
}
