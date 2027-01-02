package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaDustRuleTest {
    private static final Boundary X = new Boundary(A, B);
    private static final Boundary Z = new Boundary(A, D);
    // A's seam column is local x 15, B's is 0; z -24 is inside both bands.
    private static final Position SEAM = new Position(-17, 3, -24);
    private static final Position ACROSS = new Position(-16, 3, -24);
    private static final Position INNER = new Position(-18, 3, -24);
    private static final Position ABOVE_SEAM = new Position(-17, 4, -24);
    private static final Position BELOW_SEAM = new Position(-17, 2, -24);
    private static final Position ACROSS_ABOVE = new Position(-16, 4, -24);
    private static final Position ACROSS_BELOW = new Position(-16, 2, -24);
    // The same seam on the positive z boundary, where A's local z 15 faces D's local z 0.
    private static final Position Z_FIRST = new Position(-24, 3, -17);
    private static final Position Z_FIRST_ABOVE = new Position(-24, 4, -17);
    private static final Position Z_SECOND = new Position(-24, 3, -16);
    private static final Position Z_SECOND_ABOVE = new Position(-24, 4, -16);
    private static final Position Z_SECOND_BELOW = new Position(-24, 2, -16);
    private static final String DUST = "minecraft:redstone_wire[power=15]";
    private static final String STONE = "minecraft:stone";
    private static final String GLASS = "minecraft:glass";
    private static final Detection NO_MATCH = new Detection(Status.RESOLVED, List.of(), false);
    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);

    @Test
    void namesTheFamilyWhoseUpdatesItDecides() {
        assertEquals(Family.DUST, new VanillaDustRule().family());
    }

    @Test
    void theHorizontalLinkRunsFromTheCornerToTheDust() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(), Map.of(ACROSS, DUST), Map.of());

        // First side's scan first: the corner in the second chunk powers the dust in the first.
        assertEquals(List.of(edge(ACROSS, SEAM), edge(SEAM, ACROSS)), result.dependencies());
        assertTrue(result.connected());
    }

    @Test
    void dustAboveAConductorAcrossTheSeamPublishesTheAscendingLink() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(),
                Map.of(ACROSS, STONE, ACROSS_ABOVE, DUST), facts(ACROSS, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(ACROSS_ABOVE, ACROSS, SEAM),
                path(SEAM, ABOVE_SEAM, ACROSS_ABOVE)), true), result);
    }

    @Test
    void aConductorAboveTheDustStopsTheAscendingLink() {
        var result = detect(X, Map.of(SEAM, DUST, ABOVE_SEAM, STONE), facts(ABOVE_SEAM, Answer.flag(true)),
                Map.of(ACROSS, STONE, ACROSS_ABOVE, DUST), facts(ACROSS, Answer.flag(true)));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void dustBelowANonConductorAcrossTheSeamPublishesTheDescendingLink() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(), Map.of(ACROSS_BELOW, DUST), Map.of());

        assertDetection(new Detection(Status.RESOLVED,
                List.of(path(ACROSS_BELOW, ACROSS, SEAM)), true), result);
    }

    @Test
    void aConductorBesideTheDustStopsTheDescendingLink() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(),
                Map.of(ACROSS, STONE, ACROSS_BELOW, DUST), facts(ACROSS, Answer.flag(true)));

        assertEquals(NO_MATCH, result);
    }

    @Test
    void dustBesideDustAlsoReadsTheCellBelowTheCorner() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(),
                Map.of(ACROSS, DUST, ACROSS_BELOW, DUST), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(edge(ACROSS, SEAM), edge(SEAM, ACROSS),
                path(ACROSS_BELOW, ACROSS, SEAM)), true), result);
    }

    @Test
    void dustInTheSecondChunkPublishesTheAscendingLink() {
        var result = detect(X, Map.of(SEAM, STONE, ABOVE_SEAM, DUST), facts(SEAM, Answer.flag(true)),
                Map.of(ACROSS, DUST), Map.of());

        assertDetection(new Detection(Status.RESOLVED, List.of(path(ABOVE_SEAM, SEAM, ACROSS),
                path(ACROSS, ACROSS_ABOVE, ABOVE_SEAM)), true), result);
    }

    @Test
    void dustInTheSecondChunkPublishesTheDescendingLink() {
        var result = detect(X, Map.of(BELOW_SEAM, DUST), Map.of(), Map.of(ACROSS, DUST), Map.of());

        assertDetection(new Detection(Status.RESOLVED,
                List.of(path(BELOW_SEAM, SEAM, ACROSS)), true), result);
    }

    @Test
    void theAscendingLinkCrossesThePositiveZBoundaryTheSameWay() {
        var result = detect(Z, Map.of(Z_FIRST, DUST), Map.of(),
                Map.of(Z_SECOND, STONE, Z_SECOND_ABOVE, DUST), facts(Z_SECOND, Answer.flag(true)));

        assertDetection(new Detection(Status.RESOLVED, List.of(path(Z_SECOND_ABOVE, Z_SECOND, Z_FIRST),
                path(Z_FIRST, Z_FIRST_ABOVE, Z_SECOND_ABOVE)), true), result);
    }

    @Test
    void theDescendingLinkCrossesThePositiveZBoundaryTheSameWay() {
        var result = detect(Z, Map.of(Z_FIRST, DUST), Map.of(), Map.of(Z_SECOND_BELOW, DUST), Map.of());

        assertDetection(new Detection(Status.RESOLVED,
                List.of(path(Z_SECOND_BELOW, Z_SECOND, Z_FIRST)), true), result);
    }

    @Test
    void doesNotPublishALinkThatStaysInsideOneChunk() {
        var result = detect(X, Map.of(INNER, DUST, SEAM, DUST), Map.of(), Map.of(), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void aPlainBlockBesideTheSeamDustPublishesNothing() {
        var result = detect(X, Map.of(SEAM, STONE), facts(SEAM, Answer.flag(true)), Map.of(ACROSS, DUST), Map.of());

        assertEquals(NO_MATCH, result);
    }

    @Test
    void aCapturedNonConductorBesideTheDustPublishesTheDescendingLink() {
        // Glass is not a conductor and the capture says so: the answer is a fact and not a missing one, so the rule
        // reads the wire below the corner instead of refusing, and it does not look above the corner either.
        var result = detect(X, Map.of(SEAM, DUST), Map.of(),
                Map.of(ACROSS, GLASS, ACROSS_BELOW, DUST), facts(ACROSS, Answer.flag(false)));

        assertDetection(new Detection(Status.RESOLVED,
                List.of(path(ACROSS_BELOW, ACROSS, SEAM)), true), result);
    }

    @Test
    void refusesWhenTheCornerConductorAnswerIsMissing() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(), Map.of(ACROSS, GLASS), Map.of());

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesWhenTheCornerConductorAnswerIsUnknown() {
        var result = detect(X, Map.of(SEAM, DUST), Map.of(), Map.of(ACROSS, STONE),
                facts(ACROSS, Answer.unknown()));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesWhenTheClearanceConductorAnswerIsMissing() {
        var result = detect(X, Map.of(SEAM, DUST, ABOVE_SEAM, GLASS), Map.of(),
                Map.of(ACROSS, STONE, ACROSS_ABOVE, DUST), facts(ACROSS, Answer.flag(true)));

        assertEquals(REFUSED, result);
    }

    @Test
    void refusesWhenTheClearanceStepLeavesTheBuildHeight() {
        var seam = new Position(-17, 319, -24);
        var across = new Position(-16, 319, -24);
        var result = detect(X, Map.of(seam, DUST), Map.of(), Map.of(across, STONE),
                facts(across, Answer.flag(true)));

        assertEquals(REFUSED, result);
    }

    private static Detection detect(Boundary boundary, Map<Position, String> first, Map<Fact, Answer> firstFacts,
                                    Map<Position, String> second, Map<Fact, Answer> secondFacts) {
        // Exercise only this rule. The public index always refuses this partial registry.
        return index().evaluateValidated(
                summary(boundary, boundary.first(), first, firstFacts),
                summary(boundary, boundary.second(), second, secondFacts));
    }

    private static BorderBandIndex index() {
        return new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL, new VanillaDustRule()));
    }

    private static Map<Fact, Answer> facts(Position cell, Answer answer) {
        return Map.of(conductor(cell), answer);
    }

    private static Fact conductor(Position cell) {
        return new Fact(Query.CONDUCTOR, cell, cell, null);
    }

    private static Dependency edge(Position from, Position to) {
        return new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(to)));
    }

    private static Dependency path(Position from, Position corner, Position to) {
        return new Dependency(Kind.SIGNAL, List.of(Node.block(from), Node.block(corner), Node.block(to)));
    }

    /** Compares status, the connected flag and the dependency set; edge order is not significant. */
    private static void assertDetection(Detection expected, Detection actual) {
        assertEquals(expected.status(), actual.status());
        assertEquals(expected.connected(), actual.connected());
        assertEquals(Set.copyOf(expected.dependencies()), Set.copyOf(actual.dependencies()));
    }
}
