package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ComparatorMode;
import net.minecraft.world.level.block.state.properties.Property;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaRepeaterComparatorRuleTest {
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, D);
    // A's seam column is local x 15, B's is 0; z -24 is inside both bands.
    private static final Position INNER = new Position(-18, 3, -24);
    private static final Position SEAM = new Position(-17, 3, -24);
    private static final Position ACROSS = new Position(-16, 3, -24);
    private static final Position ACROSS_INNER = new Position(-15, 3, -24);
    private static final Position SIDE_BELOW = new Position(-16, 2, -24);
    // The same seam on the positive z boundary, where A's local z 15 faces D's local z 0.
    private static final Position Z_FIRST = new Position(-24, 3, -17);
    private static final Position Z_SECOND = new Position(-24, 3, -16);
    private static final String UNREADABLE_DIODE = "minecraft:comparator[broken]";
    private static final String UNREADABLE_OTHER = "test:mystery_block";
    private static final Detection NO_MATCH = new Detection(Status.RESOLVED, List.of(), false);
    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);

    // Built after the vanilla bootstrap: a BlockState cannot be made before the game's own registries exist.
    private static Map<String, BlockState> TOKENS;
    private static String stone;
    private static String glass;
    private static String chest;
    private static String hopper;
    private static String lamp;
    private static String dust;
    private static String redstoneBlock;
    private static String torch;
    private static String lever;
    private static String observerWest;
    private static String repeaterNorth;
    private static String repeaterWest;
    private static String repeaterEast;
    private static String lockedRepeaterWest;
    private static String comparatorNorth;
    private static String comparatorWest;
    private static String comparatorEast;
    private static String subtractingComparatorWest;

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var states = new HashMap<String, BlockState>();
        stone = register(states, Blocks.STONE.defaultBlockState());
        glass = register(states, Blocks.GLASS.defaultBlockState());
        chest = register(states, Blocks.CHEST.defaultBlockState());
        hopper = register(states, Blocks.HOPPER.defaultBlockState());
        lamp = register(states, Blocks.REDSTONE_LAMP.defaultBlockState());
        dust = register(states, Blocks.REDSTONE_WIRE.defaultBlockState());
        redstoneBlock = register(states, Blocks.REDSTONE_BLOCK.defaultBlockState());
        torch = register(states, Blocks.REDSTONE_TORCH.defaultBlockState());
        lever = register(states, Blocks.LEVER.defaultBlockState()
                .setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.EAST));
        observerWest = register(states, Blocks.OBSERVER.defaultBlockState()
                .setValue(ObserverBlock.FACING, Direction.WEST));
        repeaterNorth = register(states, diode(Blocks.REPEATER, Direction.NORTH));
        repeaterWest = register(states, diode(Blocks.REPEATER, Direction.WEST));
        repeaterEast = register(states, diode(Blocks.REPEATER, Direction.EAST));
        lockedRepeaterWest = register(states, diode(Blocks.REPEATER, Direction.WEST)
                .setValue(RepeaterBlock.LOCKED, true));
        comparatorNorth = register(states, diode(Blocks.COMPARATOR, Direction.NORTH));
        comparatorWest = register(states, diode(Blocks.COMPARATOR, Direction.WEST));
        comparatorEast = register(states, diode(Blocks.COMPARATOR, Direction.EAST));
        subtractingComparatorWest = register(states, diode(Blocks.COMPARATOR, Direction.WEST)
                .setValue(ComparatorBlock.MODE, ComparatorMode.SUBTRACT));
        TOKENS = Map.copyOf(states);
    }

    @Test
    void comparatorRearReadsAContainerAcrossTheSeam() {
        var result = evaluate(X, Map.of(SEAM, chest, ACROSS, comparatorWest), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorRearReadsAContainerWhileUnpoweredAndSubtracting() {
        var result = evaluate(X, Map.of(SEAM, hopper, ACROSS, subtractingComparatorWest), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorRearReadsAContainerOnThePositiveZBoundary() {
        var result = evaluate(Z, Map.of(Z_FIRST, chest, Z_SECOND, comparatorNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(Z_FIRST, Z_SECOND)), true), result);
    }

    @Test
    void comparatorRearReadsAContainerThroughOneConductor() {
        var result = evaluate(X, Map.of(INNER, chest, SEAM, stone, ACROSS, comparatorWest),
                conductorFact(SEAM, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(INNER, SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorRearReadsTheCellBeyondAConductorWithNoStateThere() {
        var result = evaluate(X, Map.of(SEAM, stone, ACROSS, comparatorWest),
                conductorFact(SEAM, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(INNER, SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorRearDoesNotReadThroughANonConductor() {
        var result = evaluate(X, Map.of(INNER, chest, SEAM, observerWest, ACROSS, comparatorWest),
                conductorFact(SEAM, Answer.flag(false)));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void comparatorRearPublishesNothingWhenTheContainerStaysInsideOneChunk() {
        var result = evaluate(X, Map.of(INNER, chest, SEAM, comparatorWest), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void comparatorRearStopsWhenNeitherStepLeavesTheChunk() {
        // The rear cell is a conductor and not a container, so the analog branch does not answer first and the two-step
        // path has to decide for itself: both cells sit in the diode's own chunk, so neither step crosses.
        var result = evaluate(X, Map.of(ACROSS, comparatorEast, ACROSS_INNER, stone),
                conductorFact(ACROSS_INNER, Answer.flag(true)));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void repeaterRearIgnoresAContainer() {
        var result = evaluate(X, Map.of(SEAM, chest, ACROSS, repeaterWest), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void refusesWhenTheRearConductorAnswerIsMissing() {
        var result = evaluate(X, Map.of(INNER, chest, SEAM, glass, ACROSS, comparatorWest), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesWhenTheRearTokenCannotBeResolved() {
        var result = evaluate(X, Map.of(SEAM, UNREADABLE_OTHER, ACROSS, comparatorWest), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesWhenTheDiodeTokenCannotBeResolved() {
        var result = evaluate(X, Map.of(ACROSS, UNREADABLE_DIODE), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void repeaterSideIsLockedByARepeaterPointingIntoIt() {
        var result = evaluate(X, Map.of(SEAM, repeaterWest, ACROSS, repeaterNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void repeaterSideIgnoresARepeaterPointingAway() {
        var result = evaluate(X, Map.of(SEAM, repeaterEast, ACROSS, repeaterNorth), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void repeaterSideIgnoresASourceThatIsNotADiode() {
        var result = evaluate(X, Map.of(SEAM, dust, ACROSS, repeaterNorth), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void lockedRepeaterStillPublishesItsOutput() {
        var result = evaluate(X, Map.of(SEAM, lockedRepeaterWest, ACROSS, lamp), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorSideReadsADustCellAcrossTheSeam() {
        var result = evaluate(X, Map.of(SEAM, dust, ACROSS, comparatorNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorSideReadsARedstoneBlockAcrossTheSeam() {
        var result = evaluate(X, Map.of(SEAM, redstoneBlock, ACROSS, comparatorNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorSideReadsADiodeThatPointsIntoIt() {
        var result = evaluate(X, Map.of(SEAM, repeaterWest, ACROSS, comparatorNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorSideReadsAnObserverThatPointsIntoIt() {
        var result = evaluate(X, Map.of(SEAM, observerWest, ACROSS, comparatorNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorSideReadsASourceWhoseDirectSignalIsNotModelled() {
        var result = evaluate(X, Map.of(SEAM, lever, ACROSS, comparatorNorth), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void aRepeatersClockwiseSideTakesADiodeAcrossTheSeam() {
        // Every other side case asks the counter-clockwise side of a diode standing in the second chunk. This one asks
        // the clockwise side of a diode in the first chunk, which is the only way that side leaves the chunk.
        var result = evaluate(X, Map.of(SEAM, repeaterNorth, ACROSS, repeaterEast), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(ACROSS, SEAM)), true), result);
    }

    @Test
    void aComparatorsClockwiseSideReadsADustCellAcrossTheSeam() {
        // The clockwise twin of comparatorSideReadsADustCellAcrossTheSeam: the diode stands in the first chunk, so its
        // clockwise side is the one that leaves the chunk, and dust has no output of its own to stand in for the edge.
        var result = evaluate(X, Map.of(SEAM, comparatorNorth, ACROSS, dust), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(ACROSS, SEAM)), true), result);
    }

    @Test
    void comparatorSideIgnoresADiodeThatPointsAway() {
        var result = evaluate(X, Map.of(SEAM, comparatorNorth, ACROSS, repeaterNorth), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void comparatorSideIgnoresAnObserverThatPointsAway() {
        var result = evaluate(X, Map.of(SEAM, comparatorNorth, ACROSS, observerWest), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void comparatorSideIgnoresATorchBesideIt() {
        var result = evaluate(X, Map.of(SEAM, torch, ACROSS, comparatorNorth), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void comparatorSideIgnoresAConductor() {
        var result = evaluate(X, Map.of(SEAM, stone, ACROSS, comparatorNorth), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void repeaterOutputReachesAMechanismAcrossTheSeam() {
        var result = evaluate(X, Map.of(SEAM, repeaterWest, ACROSS, lamp), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorOutputReachesAMechanismAcrossTheSeam() {
        var result = evaluate(X, Map.of(SEAM, comparatorWest, ACROSS, lamp), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(SEAM, ACROSS)), true), result);
    }

    @Test
    void diodeDoesNotOutputTowardItsInputFace() {
        var result = evaluate(X, Map.of(SEAM, repeaterEast, ACROSS, lamp), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void outputIgnoresKnownAirAcross() {
        var result = evaluate(X, Map.of(SEAM, repeaterWest), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void sideInputBelowTheDiodeIsNotASide() {
        var result = evaluate(X, Map.of(SIDE_BELOW, dust, ACROSS, comparatorNorth), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void comparatorRearReadsAContainerThroughOneConductorWhenOnlyTheFarCellCrosses() {
        var result = evaluate(X, Map.of(SEAM, stone, ACROSS, chest, INNER, comparatorEast),
                conductorFact(SEAM, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(ACROSS, SEAM, INNER)), true), result);
    }

    @Test
    void comparatorRearReadsAContainerThroughOneConductorWhenOnlyTheFarCellCrossesOnTheOtherSide() {
        var result = evaluate(X, Map.of(SEAM, chest, ACROSS, stone, ACROSS_INNER, comparatorWest),
                conductorFact(ACROSS, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(SEAM, ACROSS, ACROSS_INNER)), true), result);
    }

    @Test
    void comparatorRearReadsTheCellBeyondAConductorWhenOnlyTheFarCellCrosses() {
        var result = evaluate(X, Map.of(SEAM, stone, INNER, comparatorEast),
                conductorFact(SEAM, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(ACROSS, SEAM, INNER)), true), result);
    }

    @Test
    void modelsBothVanillaDiodes() {
        assertTrue(VanillaRepeaterComparatorRule.modelsDiode(Blocks.REPEATER.defaultBlockState()));
        assertTrue(VanillaRepeaterComparatorRule.modelsDiode(Blocks.COMPARATOR.defaultBlockState()));
    }

    @Test
    void doesNotModelAnotherBlock() {
        assertFalse(VanillaRepeaterComparatorRule.modelsDiode(Blocks.STONE.defaultBlockState()));
    }

    @Test
    void partialRegistryCannotPublishAnOwnershipDecision() {
        // A diode this rule does not model refuses the boundary, and until every family and every mod rule
        // is supplied the registry stays partial, so no boundary is resolved at all.
        var index = new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaRepeaterComparatorRule(token -> {
                    throw new AssertionError("The public index must not evaluate a partial registry");
                })));

        var result = index.evaluate(X, FIRST, FIRST,
                new Summary(DIMENSION, X, A, FIRST, ID, -64, 320, Map.of(SEAM, stone), BandFacts.NONE),
                new Summary(DIMENSION, X, B, FIRST, ID, -64, 320, Map.of(ACROSS, lamp), BandFacts.NONE));

        assertEquals(REFUSED, result);
    }

    @Test
    void resolvesEachDistinctTokenOncePerEvaluation() {
        // A band repeats the same few tokens across thousands of cells and this rule resolves every cell to
        // recognise a diode, so one evaluation must ask the resolver once per distinct token, not per cell.
        var calls = new HashMap<String, Integer>();
        var rule = new VanillaRepeaterComparatorRule(token -> {
            calls.merge(token, 1, Integer::sum);
            return TOKENS.get(token);
        });
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL, rule));

        var states = new HashMap<Position, String>();
        for (int y = 3; y < 43; y++) {
            states.put(new Position(INNER.x(), y, INNER.z()), stone);
        }

        index.evaluateValidated(
                summary(X, X.first(), states, Map.of()),
                summary(X, X.second(), states, Map.of()));

        assertEquals(1, calls.get(stone), "forty cells of one token are resolved once");
        assertEquals(1, calls.size(), "no other token is resolved");
    }

    private static Detection evaluate(Boundary boundary, Map<Position, String> states, Map<Fact, Answer> facts) {
        // Exercise only this rule. The public index always refuses this partial registry.
        return index().evaluateValidated(summary(boundary, boundary.first(), states, facts),
                summary(boundary, boundary.second(), states, facts));
    }

    private static BorderBandIndex index() {
        return new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaRepeaterComparatorRule(TOKENS::get)));
    }

    private static Map<Fact, Answer> conductorFact(Position cell, Answer answer) {
        return Map.of(new Fact(Query.CONDUCTOR, cell, cell, null), answer);
    }

    private static Dependency edge(Position from, Position to) {
        return new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(to)));
    }

    private static Dependency path(Position from, Position middle, Position to) {
        return new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(middle), Node.block(to)));
    }

    /** Compares status, the connected flag and the dependency set; edge order is not significant. */
    private static void assertDetection(Detection expected, Detection actual) {
        assertEquals(expected.status(), actual.status());
        assertEquals(expected.connected(), actual.connected());
        assertEquals(java.util.Set.copyOf(expected.dependencies()), java.util.Set.copyOf(actual.dependencies()));
    }

    private static BlockState diode(net.minecraft.world.level.block.Block block, Direction facing) {
        return block.defaultBlockState().setValue(DiodeBlock.FACING, facing);
    }

    private static String register(Map<String, BlockState> states, BlockState state) {
        var token = token(state);
        states.put(token, state);
        return token;
    }

    private static String token(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getResourceKey(state.getBlock())
                .orElseThrow(() -> new IllegalStateException("unregistered block")).identifier().toString();
        var properties = state.getBlock().getStateDefinition().getProperties();
        if (properties.isEmpty()) return id;
        var text = new StringBuilder(id).append('[');
        var separator = "";
        for (var property : properties) {
            text.append(separator).append(property.getName()).append('=').append(value(property, state));
            separator = ",";
        }
        return text.append(']').toString();
    }

    private static <T extends Comparable<T>> String value(Property<T> property, BlockState state) {
        return property.getName(state.getValue(property));
    }

	@Test
	void namesTheFamilyWhoseUpdatesItDecides() {
		assertEquals(DependencyRuleRegistry.Family.REPEATERS_COMPARATORS, new VanillaRepeaterComparatorRule(token -> null).family());
	}
}
