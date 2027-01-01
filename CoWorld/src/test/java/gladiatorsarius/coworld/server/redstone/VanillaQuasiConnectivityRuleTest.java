package gladiatorsarius.coworld.server.redstone;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class VanillaQuasiConnectivityRuleTest {
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, D);
    private static final Position MECHANISM = new Position(-17, 3, -24);
    private static final Position NODE = new Position(-17, 4, -24);
    private static final Position ACROSS = new Position(-16, 4, -24);
    private static final Position ABOVE_ACROSS = new Position(-16, 5, -24);
    private static final Position BEHIND_ACROSS = new Position(-15, 4, -24);
    private static final Position INNER = new Position(-18, 3, -24);
    private static final Position MECHANISM_Z = new Position(-24, 3, -17);
    private static final Position NODE_Z = new Position(-24, 4, -17);
    private static final Position ACROSS_Z = new Position(-24, 4, -16);
    private static final Position ABOVE_ACROSS_Z = new Position(-24, 5, -16);
    // The mirrored side: a mechanism in the second band's own column, its node, and the first band's seam
    // cell one step across from that node.
    private static final Position MIRRORED_MECHANISM = new Position(-16, 3, -24);
    private static final Position MIRRORED_NODE = new Position(-16, 4, -24);
    private static final Position MIRRORED_ACROSS = new Position(-17, 4, -24);
    private static final Position MIRRORED_ABOVE_ACROSS = new Position(-17, 5, -24);
    private static final String UNREADABLE_PISTON = "minecraft:piston[unreadable]";
    private static final String UNREADABLE_OTHER = "test:mystery_block";
    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);

    // Built after the vanilla bootstrap: a BlockState cannot be made before the game's own registries exist.
    private static Map<String, BlockState> TOKENS;
    private static String piston;
    private static String pistonHead;
    private static String stickyPiston;
    private static String dispenser;
    private static String dropper;
    private static String observer;
    private static String stone;
    private static String dust;
    private static String repeater;
    private static String redstoneBlock;
    private static String chest;
    private static String slab;
    private static String glass;
    private static String caveAir;
    private static String lever;
    private static String button;
    private static String plate;
    private static String detectorRail;
    private static String daylightDetector;

    @BeforeAll
    static void bootstrapVanillaBlocks() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var states = new HashMap<String, BlockState>();
        piston = register(states, Blocks.PISTON.defaultBlockState());
        pistonHead = register(states, Blocks.PISTON_HEAD.defaultBlockState());
        stickyPiston = register(states, Blocks.STICKY_PISTON.defaultBlockState());
        dispenser = register(states, Blocks.DISPENSER.defaultBlockState());
        dropper = register(states, Blocks.DROPPER.defaultBlockState());
        observer = register(states, Blocks.OBSERVER.defaultBlockState());
        stone = register(states, Blocks.STONE.defaultBlockState());
        dust = register(states, Blocks.REDSTONE_WIRE.defaultBlockState());
        repeater = register(states, Blocks.REPEATER.defaultBlockState());
        redstoneBlock = register(states, Blocks.REDSTONE_BLOCK.defaultBlockState());
        chest = register(states, Blocks.CHEST.defaultBlockState());
        slab = register(states, Blocks.STONE_SLAB.defaultBlockState());
        glass = register(states, Blocks.GLASS.defaultBlockState());
        caveAir = register(states, Blocks.CAVE_AIR.defaultBlockState());
        lever = register(states, Blocks.LEVER.defaultBlockState());
        button = register(states, Blocks.STONE_BUTTON.defaultBlockState());
        plate = register(states, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        detectorRail = register(states, Blocks.DETECTOR_RAIL.defaultBlockState());
        daylightDetector = register(states, Blocks.DAYLIGHT_DETECTOR.defaultBlockState());
        TOKENS = Map.copyOf(states);
    }

    static Stream<String> qcMechanismTokens() {
        return Stream.of(piston, stickyPiston, dispenser, dropper);
    }

    static Stream<String> uncertifiedCellTokens() {
        return Stream.of(chest, slab, piston);
    }

    static Stream<String> unreadableSourceTokens() {
        return Stream.of(lever, button, plate, detectorRail, daylightDetector);
    }

    @ParameterizedTest
    @MethodSource("qcMechanismTokens")
    void createsTheVirtualNodeAboveEachQcMechanism(String mechanism) {
        var result = evaluate(X, Map.of(MECHANISM, mechanism), Map.of());

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @ParameterizedTest
    @MethodSource("qcMechanismTokens")
    void theTokenGateAdmitsEveryMechanismTokenTheFormatCarries(String mechanism) {
        // The gate runs before the resolver and rests on the StateResolver contract: a token is the block id
        // followed by its state properties. These tokens come from this test's own helper, which mirrors the
        // existing capture test helper, because no capture adapter writes band tokens yet. This pins the
        // format the contract names, so an adapter that keeps it cannot silently turn every mechanism into
        // no edges.
        assertTrue(VanillaQuasiConnectivityRule.mayBeQcMechanism(mechanism));
    }

    @Test
    void doesNotAssignQcToAnObserver() {
        var result = evaluate(X, Map.of(MECHANISM, observer), Map.of());

        assertEquals(noDependency(), result);
    }

    @Test
    void doesNotAssignQcToAPistonHeadEvenThoughItsTokenStartsWithAMechanisms() {
        // The token gate is a prefix test, so it admits a piston head; the state predicate is what refuses it, and
        // without that second answer a piston head at the seam would carry a virtual node it does not have.
        var result = evaluate(X, Map.of(MECHANISM, pistonHead), Map.of());

        assertEquals(noDependency(), result);
    }

    @Test
    void ignoresAMechanismInTheInnerColumn() {
        var result = evaluate(X, Map.of(INNER, piston, NODE, repeater), Map.of());

        assertEquals(noDependency(), result);
    }

    @Test
    void readsKnownAirAcrossTheBorderAsZeroWithoutAFact() {
        // The common case: the seam cell one step across the node is air, which reads provably zero, so
        // the read needs no captured fact and never refuses.
        var result = evaluate(X, Map.of(MECHANISM, piston), Map.of());

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void readsCaveAirAcrossTheBorderAsZeroWithoutAFact() {
        // Cave air reaches the summary as its own token rather than as an omitted cell, and no adapter
        // collapses it to plain air yet. It is air, so it reads provably zero and needs no conductor fact
        // the plan never certifies for it.
        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, caveAir), Map.of());

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void readsAPoweredSourceAcrossTheBorderIntoTheNode() {
        var facts = Map.of(conductor(ACROSS), Answer.flag(false), signal(ACROSS, Face.WEST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, repeater), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(read(ACROSS, NODE))), result);
    }

    @Test
    void treatsAnUnpoweredSourceAcrossTheBorderAsNoRead() {
        var facts = Map.of(conductor(ACROSS), Answer.flag(false), signal(ACROSS, Face.WEST), Answer.level(0));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, repeater), facts);

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void readsARedstoneBlockAcrossTheBorderOnceThePlanCarriesItsSignal() {
        // Both facts are hand-supplied here, standing in for the certified plan: the facts lane certifies a
        // redstone block's constant fifteen toward every face and zero as a direct signal.
        var facts = Map.of(conductor(ACROSS), Answer.flag(false), signal(ACROSS, Face.WEST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, redstoneBlock), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(read(ACROSS, NODE))), result);
    }

    @Test
    void refusesARedstoneBlockAcrossTheCellWhenItsSignalFactIsAbsent() {
        // The plan certifies the block's constant signal, so a real capture supplies that fact. With it
        // absent - an unplanned band, or a capture that could not answer - the boundary refuses instead of
        // reading zero.
        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, redstoneBlock), Map.of());

        assertEquals(REFUSED, result);
    }

    @ParameterizedTest
    @MethodSource("uncertifiedCellTokens")
    void refusesAnUncertifiedAcrossCellWithoutAConductorFact(String uncertified) {
        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, uncertified), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAGlassAcrossCellBecauseThePlanCertifiesNoGlassFact() {
        // Vanilla glass is a GlassBlock, not a plain Block, and the certified set is class-exact, so a glass
        // cell carries no fact at all. Its conductor fact is absent and the boundary refuses; a test that
        // hand-supplied that fact would pass on an answer no adapter can produce.
        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, glass), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void readsAStronglyPoweredConductorAcrossTheBorder() {
        // The dust cell's own direct signal is zero in vanilla, so the hand-supplied answer here is
        // synthetic: it stands for any source that strongly powers the conductor, which is what the one
        // composed step reads.
        var facts = Map.of(conductor(ACROSS), Answer.flag(true),
                directSignal(ABOVE_ACROSS, Face.DOWN), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, ABOVE_ACROSS, dust), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(through(ABOVE_ACROSS, ACROSS, NODE))), result);
    }

    @Test
    void keepsAnUnpoweredConductorAsNoRead() {
        var facts = Map.of(conductor(ACROSS), Answer.flag(true),
                directSignal(ABOVE_ACROSS, Face.DOWN), Answer.level(0));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, ABOVE_ACROSS, dust), facts);

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void composesASourceBehindTheConductor() {
        var facts = Map.of(conductor(ACROSS), Answer.flag(true),
                directSignal(BEHIND_ACROSS, Face.WEST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, BEHIND_ACROSS, repeater), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(through(BEHIND_ACROSS, ACROSS, NODE))), result);
    }

    @Test
    void doesNotComposeThroughAnAcrossCellThatIsItselfASource() {
        // A source answers with its own signal. Composing it as a conductor too would add the strong power
        // of its neighbours, which the node does not read through a source.
        var facts = Map.of(conductor(ACROSS), Answer.flag(true),
                signal(ACROSS, Face.WEST), Answer.level(15),
                directSignal(BEHIND_ACROSS, Face.WEST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, redstoneBlock, BEHIND_ACROSS, repeater),
                facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(read(ACROSS, NODE))), result);
    }

    @Test
    void doesNotComposeAConductorThatIsAlsoASourceWithASubFifteenOutput() {
        // The skip is vanilla-exact only for a source that answers 15: vanilla composes the strong power of
        // a conductor's neighbours only below 15, so a modded conductor-source with a sub-15 output would
        // under-connect instead of gaining the neighbour edge. No vanilla block is both a source and a
        // conductor with a sub-15 answer, so this state stands in for that modded block and the facts are
        // hand-supplied.
        var facts = Map.of(conductor(ACROSS), Answer.flag(true), signal(ACROSS, Face.WEST), Answer.level(0),
                directSignal(BEHIND_ACROSS, Face.WEST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, redstoneBlock, BEHIND_ACROSS, repeater),
                facts);

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void doesNotRefuseANeighbourOfASourceAcrossTheCell() {
        // The same skip is what keeps a lever beside a source across the cell from refusing the boundary:
        // its direct-signal fact is never asked for.
        var facts = Map.of(conductor(ACROSS), Answer.flag(true), signal(ACROSS, Face.WEST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, redstoneBlock, BEHIND_ACROSS, lever), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(read(ACROSS, NODE))), result);
    }

    @ParameterizedTest
    @MethodSource("unreadableSourceTokens")
    void refusesAPotentialSourceWhoseDirectSignalFactIsAbsent(String source) {
        var facts = Map.of(conductor(ACROSS), Answer.flag(true));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, BEHIND_ACROSS, source), facts);

        assertEquals(REFUSED, result);
    }

    @Test
    void doesNotRefuseAProvablyNonSourceBehindTheConductor() {
        // A container's analog output is not power the node reads, so a chest there is no read and no
        // refusal; the container case belongs to the diode family, which asks a different question.
        var facts = Map.of(conductor(ACROSS), Answer.flag(true));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, BEHIND_ACROSS, chest), facts);

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void composesASourceAtTheNodeCellBackThroughTheConductor() {
        var facts = Map.of(conductor(ACROSS), Answer.flag(true), directSignal(NODE, Face.EAST), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, NODE, dust), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(through(NODE, ACROSS, NODE))), result);
    }

    @Test
    void keepsTheComposedReadWhenAConductorSitsAboveTheMechanism() {
        // The doc's powered-but-not-yet-updated QC case: the node space is conductive, so the mechanism
        // waits for the notification while the node already reads power.
        var facts = Map.of(conductor(ACROSS), Answer.flag(true),
                directSignal(ABOVE_ACROSS, Face.DOWN), Answer.level(15));

        var result = evaluate(X, Map.of(MECHANISM, piston, ACROSS, stone, NODE, stone, ABOVE_ACROSS, dust), facts);

        assertEquals(withReads(MECHANISM, NODE, List.of(through(ABOVE_ACROSS, ACROSS, NODE))), result);
    }

    @Test
    void readsThroughTheSecondBandAcrossNegativeZ() {
        var facts = Map.of(conductor(ACROSS_Z), Answer.flag(true),
                directSignal(ABOVE_ACROSS_Z, Face.DOWN), Answer.level(15));

        var result = evaluate(Z, Map.of(MECHANISM_Z, dropper, ACROSS_Z, stone, ABOVE_ACROSS_Z, dust), facts);

        assertEquals(withReads(MECHANISM_Z, NODE_Z, List.of(through(ABOVE_ACROSS_Z, ACROSS_Z, NODE_Z))), result);
    }

    @Test
    void readsFromTheFirstBandForAMechanismInTheSecondBand() {
        // Mirrored orientation: the mechanism sits in the second band's own column, so the rule must step
        // the opposite way and find the across cell, its facts and its source in the first band.
        var facts = Map.of(conductor(MIRRORED_ACROSS), Answer.flag(true),
                directSignal(MIRRORED_ABOVE_ACROSS, Face.DOWN), Answer.level(15));

        var result = evaluate(X, Map.of(MIRRORED_MECHANISM, piston, MIRRORED_ACROSS, stone,
                MIRRORED_ABOVE_ACROSS, dust), facts);

        assertEquals(withReads(MIRRORED_MECHANISM, MIRRORED_NODE,
                List.of(through(MIRRORED_ABOVE_ACROSS, MIRRORED_ACROSS, MIRRORED_NODE))), result);
    }

    @Test
    void refusesWhenTheNodeLeavesTheBuildHeight() {
        var index = new BorderBandIndex(DIMENSION, -64, 5,
                registry(Coverage.PARTIAL, new VanillaQuasiConnectivityRule(TOKENS::get)));

        var result = index.evaluateValidated(
                new Summary(DIMENSION, X, A, FIRST, ID, -64, 5, Map.of(NODE, piston)),
                new Summary(DIMENSION, X, B, FIRST, ID, -64, 5, Map.of()));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesAQcStateTokenItCannotResolve() {
        var result = evaluate(X, Map.of(MECHANISM, UNREADABLE_PISTON), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void doesNotResolveATokenThatNamesNoQcMechanism() {
        // The token gate is what keeps the seam scan cheap: a token naming none of the four block ids
        // cannot be one of them, so it is skipped instead of refusing the boundary.
        var result = evaluate(X, Map.of(MECHANISM, piston, NODE, UNREADABLE_OTHER), Map.of());

        assertEquals(nodeAndNotification(MECHANISM, NODE), result);
    }

    @Test
    void partialRegistryCannotPublishAnOwnershipDecision() {
        var index = index(token -> fail("The public index must not evaluate a partial registry"));

        var result = index.evaluate(X, FIRST, FIRST, summary(X, A, Map.of(MECHANISM, piston), Map.of()),
                band(X, B, FIRST));

        assertEquals(REFUSED, result);
    }

    private static String register(Map<String, BlockState> states, BlockState state) {
        var token = token(state);
        states.put(token, state);
        return token;
    }

    /** A summary token: the block id followed by every state property, as the capture test helper writes it. */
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

    private static Detection evaluate(Boundary boundary, Map<Position, String> states, Map<Fact, Answer> facts) {
        return index(TOKENS::get).evaluateValidated(summary(boundary, boundary.first(), states, facts),
                summary(boundary, boundary.second(), states, facts));
    }

    private static BorderBandIndex index(VanillaObserverRule.StateResolver resolver) {
        return new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.PARTIAL, new VanillaQuasiConnectivityRule(resolver)));
    }

    private static Detection nodeAndNotification(Position mechanism, Position node) {
        return withReads(mechanism, node, List.of());
    }

    private static Detection withReads(Position mechanism, Position node, List<Dependency> reads) {
        var dependencies = new ArrayList<Dependency>();
        dependencies.add(new Dependency(Kind.POTENTIAL_QC, List.of(virtual(node), Node.block(mechanism))));
        dependencies.add(new Dependency(Kind.UPDATE, List.of(Node.block(node), Node.block(mechanism))));
        dependencies.addAll(reads);
        return new Detection(Status.RESOLVED, dependencies, !reads.isEmpty());
    }

    private static Detection noDependency() {
        return new Detection(Status.RESOLVED, List.of(), false);
    }

    private static Dependency read(Position from, Position node) {
        return new Dependency(Kind.POTENTIAL_QC, List.of(Node.block(from), virtual(node)));
    }

    private static Dependency through(Position source, Position cell, Position node) {
        return new Dependency(Kind.POTENTIAL_QC, List.of(Node.block(source), Node.block(cell), virtual(node)));
    }

    private static Node virtual(Position node) {
        return new Node(node, NodeType.VIRTUAL_QC);
    }

    private static Fact conductor(Position cell) {
        return new Fact(Query.CONDUCTOR, cell, cell, null);
    }

    private static Fact signal(Position cell, Face face) {
        return new Fact(Query.SIGNAL, cell, cell, face);
    }

    private static Fact directSignal(Position cell, Face face) {
        return new Fact(Query.DIRECT_SIGNAL, cell, cell, face);
    }

	@Test
	void namesTheFamilyWhoseUpdatesItDecides() {
		assertEquals(DependencyRuleRegistry.Family.QUASI_CONNECTIVITY, new VanillaQuasiConnectivityRule(token -> null).family());
	}
}
