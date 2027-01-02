package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaConductorRuleTest {
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, D);
    // A's seam column is local x 15, B's is 0; z -24 is inside both bands.
    private static final Position INNER = new Position(-18, 3, -24);
    private static final Position SEAM = new Position(-17, 3, -24);
    private static final Position ACROSS = new Position(-16, 3, -24);
    private static final Position BELOW_SEAM = new Position(-17, 2, -24);
    private static final Position ABOVE_SEAM = new Position(-17, 4, -24);
    private static final Position SAME_CHUNK = new Position(-17, 3, -23);
    // The same seam on the positive z boundary, where A's local z 15 faces D's local z 0.
    private static final Position Z_FIRST = new Position(-24, 3, -17);
    private static final Position Z_SECOND = new Position(-24, 3, -16);
    private static final Position Z_BELOW_SECOND = new Position(-24, 2, -16);
    private static final Detection NO_MATCH = new Detection(Status.RESOLVED, List.of(), false);
    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);

    private static Map<String, BlockState> tokens() {
        return Map.ofEntries(
                Map.entry("stone", Blocks.STONE.defaultBlockState()),
                Map.entry("note-block", Blocks.NOTE_BLOCK.defaultBlockState()),
                Map.entry("detector-rail", Blocks.DETECTOR_RAIL.defaultBlockState()),
                Map.entry("crafter", Blocks.CRAFTER.defaultBlockState()),
                Map.entry("piston-head", Blocks.PISTON_HEAD.defaultBlockState()),
                Map.entry("resolved-air", Blocks.AIR.defaultBlockState()),
                Map.entry("planks", Blocks.OAK_PLANKS.defaultBlockState()),
                Map.entry("glass", Blocks.GLASS.defaultBlockState()),
                Map.entry("chest", Blocks.CHEST.defaultBlockState()),
                Map.entry("torch", Blocks.REDSTONE_TORCH.defaultBlockState()),
                Map.entry("wall-torch-east", Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.EAST)),
                Map.entry("wall-torch-north", Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.NORTH)),
                Map.entry("dust", Blocks.REDSTONE_WIRE.defaultBlockState()),
                Map.entry("lamp", Blocks.REDSTONE_LAMP.defaultBlockState()),
                Map.entry("redstone-block", Blocks.REDSTONE_BLOCK.defaultBlockState()),
                Map.entry("repeater-west", diode(Blocks.REPEATER, Direction.WEST)),
                Map.entry("repeater-east", diode(Blocks.REPEATER, Direction.EAST)),
                Map.entry("repeater-north", diode(Blocks.REPEATER, Direction.NORTH)),
                Map.entry("comparator-west", diode(Blocks.COMPARATOR, Direction.WEST)),
                Map.entry("comparator-north", diode(Blocks.COMPARATOR, Direction.NORTH)),
                Map.entry("observer-west", Blocks.OBSERVER.defaultBlockState()
                        .setValue(ObserverBlock.FACING, Direction.WEST)),
                Map.entry("piston-west", Blocks.PISTON.defaultBlockState()
                        .setValue(PistonBaseBlock.FACING, Direction.WEST)),
                Map.entry("piston-north", Blocks.PISTON.defaultBlockState()
                        .setValue(PistonBaseBlock.FACING, Direction.NORTH)),
                Map.entry("wall-torch-south", Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.SOUTH)),
                Map.entry("lever", Blocks.LEVER.defaultBlockState()
                        .setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.EAST)));
    }

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void torchBelowAConductorFeedsAMechanismAcrossNegativeX() {
        var result = powerPath("torch", "lamp", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void torchBesideAConductorCarriesNoDirectSignal() {
        var result = sidePath("torch", "lamp", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void torchAboveAConductorCarriesNoDirectSignal() {
        var result = detect(X, Map.of(ABOVE_SEAM, "torch", SEAM, "stone"), conductorFact(SEAM, Answer.flag(true)),
                Map.of(ACROSS, "lamp"), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void wallTorchBelowAConductorFeedsAMechanism() {
        var result = detect(X, Map.of(BELOW_SEAM, "wall-torch-east", SEAM, "stone"),
                conductorFact(SEAM, Answer.flag(true)), Map.of(ACROSS, "lamp"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void wallTorchBesideAConductorCarriesNoDirectSignal() {
        var result = sidePath("wall-torch-east", "lamp", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void redstoneBlockBesideAConductorCarriesNothing() {
        var result = sidePath("redstone-block", "lamp", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void dustAboveAConductorFeedsAMechanism() {
        var result = detect(X, Map.of(ABOVE_SEAM, "dust", SEAM, "stone"), conductorFact(SEAM, Answer.flag(true)),
                Map.of(ACROSS, "lamp"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void dustBesideAConductorFeedsAnotherDustLine() {
        var result = sidePath("dust", "dust", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(sourceEdge(ACROSS, SEAM),
                receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void dustBelowAConductorCarriesNothing() {
        var result = powerPath("dust", "lamp", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void repeaterOutputFeedsAConductor() {
        var result = sidePath("repeater-west", "lamp", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorOutputFeedsAConductor() {
        var result = sidePath("comparator-west", "lamp", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void observerOutputFeedsAConductor() {
        var result = sidePath("observer-west", "lamp", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void repeaterRearReadsAConductorsWeakPower() {
        var result = powerPath("torch", "repeater-west", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void repeaterSideDoesNotReadAConductorsWeakPower() {
        var result = powerPath("torch", "repeater-north", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void repeaterOutputFaceDoesNotReadAConductorsWeakPower() {
        var result = powerPath("torch", "repeater-east", Answer.flag(true));

        // The repeater still gives the conductor its own direct signal; it just does not read it back.
        assertDetection(new Detection(Status.RESOLVED, List.of(sourceEdge(ACROSS, SEAM)), true), result);
    }

    @Test
    void comparatorSideDoesNotReadAConductorsWeakPower() {
        var result = powerPath("torch", "comparator-north", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void observersWatchedFaceIsNotASignalRead() {
        var result = powerPath("torch", "observer-west", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void sourceAcrossTheSeamPublishesTheSourceEdge() {
        var result = detect(X, Map.of(SEAM, "stone", INNER, "lamp"), conductorFact(SEAM, Answer.flag(true)),
                Map.of(ACROSS, "dust"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(sourceEdge(ACROSS, SEAM),
                receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void cornerConductorPublishesTheReceiverEdgeWithoutAVisibleSource() {
        var conductor = new Position(-17, 3, -32);
        var receiver = new Position(-16, 3, -32);
        var result = detect(X, Map.of(conductor, "stone"),
                conductorFact(conductor, Answer.flag(true)), Map.of(receiver, "repeater-west"),
                conductorFact(receiver, Answer.flag(false)));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(conductor, receiver)), true), result);
    }

    @Test
    void cornerConductorOnTheFarCornerAlsoPublishesTheReceiverEdge() {
        var conductor = new Position(-17, 3, -17);
        var receiver = new Position(-16, 3, -17);
        var result = detect(X, Map.of(conductor, "stone"),
                conductorFact(conductor, Answer.flag(true)), Map.of(receiver, "repeater-west"),
                conductorFact(receiver, Answer.flag(false)));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(conductor, receiver)), true), result);
    }

    @Test
    void storedCaveAirAtASourceCellNeedsNoResolution() {
        var result = detect(X, Map.of(INNER, "minecraft:cave_air", SEAM, "stone"), BandFacts.NONE,
                Map.of(ACROSS, "lamp"), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void cornerCellWithKnownAirAcrossNeedsNoConductorAnswer() {
        var conductor = new Position(-17, 3, -32);
        var result = detect(X, Map.of(conductor, "stone"), BandFacts.NONE, Map.of(), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void verticalStepOutOfTheBandIsNoCorner() {
        var conductor = new Position(-17, -64, -24);
        var receiver = new Position(-16, -64, -24);
        var result = detect(X, Map.of(conductor, "stone"), BandFacts.NONE, Map.of(receiver, "lamp"),
                BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void pistonFacingAConductorDoesNotReadIt() {
        var result = powerPath("torch", "piston-west", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void pistonReadingAConductorOnAnotherFaceEmits() {
        var result = powerPath("torch", "piston-north", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void comparatorRearReadsAConductorsWeakPower() {
        var result = powerPath("torch", "comparator-west", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void standingTorchNeverReadsAConductorBesideIt() {
        var result = powerPath("torch", "torch", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void wallTorchReadsTheConductorItHangsOn() {
        var result = detect(X, Map.of(BELOW_SEAM, "torch", SEAM, "stone"),
                facts(Map.of(conductor(SEAM), Answer.flag(true), support(SEAM, Direction.EAST), Answer.flag(false))),
                Map.of(ACROSS, "wall-torch-east"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void wallTorchDoesNotReadAConductorOnAnotherFace() {
        var result = detect(X, Map.of(BELOW_SEAM, "torch", SEAM, "stone"), conductorFact(SEAM, Answer.flag(true)),
                Map.of(ACROSS, "wall-torch-north"), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void knownAirAtTheReceiverIsNoRead() {
        var result = powerPath("torch", null, Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void plainBlockAtTheReceiverIsNoRead() {
        var result = powerPath("torch", "stone", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void aSourceAtTheReceiverPositionIsNoRead() {
        var result = powerPath("torch", "redstone-block", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void anAnalogOutputBlockAtTheReceiverPositionIsNoRead() {
        var result = powerPath("torch", "chest", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void analogOutputOnlySourcePublishesNothingAndDoesNotRefuse() {
        var result = sidePath("chest", "lamp", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void aNoteBlockAtTheReceiverReadsTheConductorsWeakPower() {
        // A note block is a vanilla reactor and not a source, so it is the state that reaches the last answer in reads:
        // the conductor's weak power is an input it reads.
        var result = powerPath("torch", "note-block", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void aDetectorRailAtTheReceiverIsASourceThatReadsNothing() {
        // A detector rail is both a signal source and a reactor, so the source answer has to win: it feeds the
        // conductor, and composing it as a reactor as well would give the rail the conductor's weak power in return.
        var result = powerPath("torch", "detector-rail", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(sourceEdge(ACROSS, SEAM)), true), result);
    }

    @Test
    void aCrafterAtTheReceiverReadsTheConductorsWeakPower() {
        // The crafter is a reactor and not a signal source, so it is another state that reaches the last answer in
        // reads, beside the note block.
        var result = powerPath("torch", "crafter", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void aPistonHeadAtTheReceiverReadsTheConductorsWeakPower() {
        // A piston head is a reactor, is not a signal source and is not one of the mechanisms that read every face, so
        // it is the state the last two answers in reads decide: a plain block would be inert, and this one is not.
        var result = powerPath("torch", "piston-head", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void anAirStateFromTheResolverAtTheReceiverReadsNothing() {
        // The token is not one of the three air ids, so the receiver loop keeps it; the state it resolves to is air,
        // and known air reads nothing.
        var result = powerPath("torch", "resolved-air", Answer.flag(true));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void twoTouchingConductorsCarryNothingWithoutASource() {
        var result = detect(X, Map.of(INNER, "stone", SEAM, "stone"), BandFacts.NONE,
                Map.of(ACROSS, "lamp"), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void doesNotPublishAPathThatStaysInsideOneChunk() {
        var result = detect(X, Map.of(BELOW_SEAM, "torch", SEAM, "stone", SAME_CHUNK, "lamp"),
                conductorFact(SEAM, Answer.flag(true)), Map.of(), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void torchBelowAConductorFeedsAMechanismAcrossPositiveZFromTheSecondChunk() {
        var result = detect(Z, Map.of(Z_FIRST, "lamp"), BandFacts.NONE,
                Map.of(Z_BELOW_SECOND, "torch", Z_SECOND, "stone"), conductorFact(Z_SECOND, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(Z_SECOND, Z_FIRST)), true), result);
    }

    @Test
    void wallTorchDependsOnTheBlockItHangsOnAcrossTheSeam() {
        var result = detect(X, Map.of(SEAM, "stone"),
                facts(Map.of(support(SEAM, Direction.EAST), Answer.flag(true))),
                Map.of(ACROSS, "wall-torch-east"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(supportEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void wallTorchOnAnUnsupportedFacePublishesNoDependency() {
        var result = detect(X, Map.of(SEAM, "stone"),
                facts(Map.of(support(SEAM, Direction.EAST), Answer.flag(false))),
                Map.of(ACROSS, "wall-torch-east"), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void wallAttachedSupportInsideItsOwnChunkPublishesNoDependency() {
        var result = detect(X, Map.of(SEAM, "lever"), BandFacts.NONE, Map.of(), BandFacts.NONE);

        assertEquals(NO_MATCH, result);
    }

    @Test
    void leverDependsOnTheWallItHangsOnAcrossTheSeam() {
        var result = detect(X, Map.of(SEAM, "planks"),
                facts(Map.of(conductor(SEAM), Answer.flag(false), support(SEAM, Direction.EAST), Answer.flag(true))),
                Map.of(ACROSS, "lever"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(supportEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void wallTorchDependsOnItsSupportAcrossThePositiveZBoundary() {
        var result = detect(Z, Map.of(Z_FIRST, "stone"),
                facts(Map.of(support(Z_FIRST, Direction.SOUTH), Answer.flag(true))),
                Map.of(Z_SECOND, "wall-torch-south"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(supportEdge(Z_FIRST, Z_SECOND)), true), result);
    }

    @Test
    void aMissingConductorAnswerStillPublishesTheReceiverEdge() {
        // The plan carries the conductor answer only for the certified classes, so ordinary terrain has none.
        // Assuming the cell conducts publishes an edge the boundary may not need, and that only widens.
        var result = powerPath("torch", "lamp", null);

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void anUnknownConductorAnswerStillPublishesTheReceiverEdge() {
        var result = powerPath("torch", "lamp", Answer.unknown());

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void aNonConductorCarriesNoPower() {
        var result = powerPath("torch", "lamp", Answer.flag(false));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void theReactorListDecidesWhetherTheReceiverGetsTheEdge() {
        // This used to assert the opposite: glass is no plain block, so the old rule could not prove it does not
        // read and published the edge, which is what glued an ordinary world's seams into one unclaimable set. The
        // reactor list answers the question instead of refusing it, and the two answers point opposite ways.
        var plain = powerPath("torch", "glass", Answer.flag(true));
        assertEquals(NO_MATCH, plain,
            "glass reads nothing, so a conductor's weak power cannot reach it and the seam publishes no edge");

        var reader = powerPath("torch", "lamp", Answer.flag(true));
        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), reader);
    }

    @Test
    void refusesAtAReceiverTokenItCannotResolve() {
        var result = powerPath("torch", "unknown-fixture", Answer.flag(true));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAtASeamTokenItCannotResolve() {
        var result = detect(X, Map.of(SEAM, "unknown-fixture"), BandFacts.NONE, Map.of(), BandFacts.NONE);

        assertEquals(REFUSED, result);
    }

    @Test
    void anUnmodelledSourceAtAConductorPublishesTheReceiverEdge() {
        // A lever may give the conductor its direct signal, and the rule cannot prove which faces it reaches. The
        // conductor counts as powered, so its own receiver edge is published: that widens the set the unit keeps
        // together, while a refusal left the boundary unresolved and an unresolved component cannot be claimed either.
        var result = sidePath("lever", "lamp", Answer.flag(true));

        assertDetection(new Detection(Status.RESOLVED, List.of(receiverEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void unmodelledSourceAtANonConductorPublishesNothing() {
        var result = sidePath("lever", "lamp", Answer.flag(false));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void aMissingSupportAnswerStillPublishesTheStructuralEdge() {
        var result = detect(X, Map.of(SEAM, "stone"), BandFacts.NONE,
                Map.of(ACROSS, "wall-torch-east"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(supportEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void anUnknownSupportAnswerStillPublishesTheStructuralEdge() {
        var result = detect(X, Map.of(SEAM, "stone"),
                facts(Map.of(support(SEAM, Direction.EAST), Answer.unknown())),
                Map.of(ACROSS, "wall-torch-east"), BandFacts.NONE);

        assertDetection(new Detection(Status.RESOLVED, List.of(supportEdge(SEAM, ACROSS)), true), result);
    }

    @Test
    void partialRegistryCannotPublishAnOwnershipDecision() {
        var index = new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaConductorRule(token -> {
                    throw new AssertionError("The public index must not evaluate a partial registry");
                })));

        var result = index.evaluate(X, FIRST, FIRST,
                new Summary(DIMENSION, X, A, FIRST, ID, -64, 320, Map.of(SEAM, "stone"), BandFacts.NONE),
                new Summary(DIMENSION, X, B, FIRST, ID, -64, 320, Map.of(ACROSS, "lamp"), BandFacts.NONE));

        assertEquals(REFUSED, result);
    }

    /** A source below the seam conductor, which is the only face a torch gives its direct signal to. */
    private static Detection powerPath(String source, String receiver, Answer conductor) {
        return detect(X, Map.of(BELOW_SEAM, source, SEAM, "stone"), conductorFact(SEAM, conductor),
                receiver == null ? Map.of() : Map.of(ACROSS, receiver), BandFacts.NONE);
    }

    /** A source beside the seam conductor, on the face a diode or observer outputs toward. */
    private static Detection sidePath(String source, String receiver, Answer conductor) {
        return detect(X, Map.of(INNER, source, SEAM, "stone"), conductorFact(SEAM, conductor),
                receiver == null ? Map.of() : Map.of(ACROSS, receiver), BandFacts.NONE);
    }

    private static Detection detect(Boundary boundary, Map<Position, String> first, BandFacts firstFacts,
                                    Map<Position, String> second, BandFacts secondFacts) {
        // Exercise only this rule. The public index always refuses this partial registry.
        return index().evaluateValidated(
                new Summary(DIMENSION, boundary, boundary.first(), FIRST, ID, -64, 320, first, firstFacts),
                new Summary(DIMENSION, boundary, boundary.second(), FIRST, ID, -64, 320, second, secondFacts));
    }

    private static BorderBandIndex index() {
        return new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaConductorRule(tokens()::get)));
    }

    private static BandFacts conductorFact(Position cell, Answer answer) {
        return answer == null ? BandFacts.NONE : facts(Map.of(conductor(cell), answer));
    }

    private static BandFacts facts(Map<Fact, Answer> answers) {
        return new BandFacts(answers, Map.of(), Map.of(), !answers.isEmpty());
    }

    private static Fact conductor(Position cell) {
        return new Fact(Query.CONDUCTOR, cell, cell, null);
    }

    private static Fact support(Position cell, Direction face) {
        return new Fact(Query.SUPPORT, cell, cell, Face.of(face));
    }

    private static Dependency sourceEdge(Position source, Position conductor) {
        return new Dependency(Kind.SIGNAL, List.of(Node.block(source), Node.block(conductor)));
    }

    private static Dependency receiverEdge(Position conductor, Position receiver) {
        return new Dependency(Kind.SIGNAL, List.of(Node.block(conductor), Node.block(receiver)));
    }

    /** Compares status, the connected flag and the dependency set; edge order is not significant. */
    private static void assertDetection(Detection expected, Detection actual) {
        assertEquals(expected.status(), actual.status());
        assertEquals(expected.connected(), actual.connected());
        assertEquals(java.util.Set.copyOf(expected.dependencies()), java.util.Set.copyOf(actual.dependencies()));
    }

    private static Dependency supportEdge(Position support, Position component) {
        return new Dependency(Kind.STRUCTURAL, List.of(Node.block(support), Node.block(component)));
    }

    private static BlockState diode(Block block, Direction facing) {
        return block.defaultBlockState().setValue(DiodeBlock.FACING, facing);
    }

	@Test
	void namesTheFamilyWhoseUpdatesItDecides() {
		assertEquals(DependencyRuleRegistry.Family.CONDUCTORS, new VanillaConductorRule(token -> null).family());
	}
}
