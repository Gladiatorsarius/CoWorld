package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BandFacts.*;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class BandFactsTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Position CELL = new Position(-17, 3, -24);
    private static final Position NEIGHBOUR = new Position(-18, 3, -24);
    private static final Fact SELF = new Fact(Query.CONDUCTOR, CELL, CELL, null);
    private static final Fact FROM_NEIGHBOUR = new Fact(Query.CONDUCTOR, CELL, NEIGHBOUR, null);
    private static final BlockEntityShape CLOSED = new BlockEntityShape("test:shulker", "0,0,0,1,0.5,1");
    private static final BlockEntityShape OPEN = new BlockEntityShape("test:shulker", "0,0,0,1,1,1");
    private static BandFacts facts(Map<Fact, Answer> answers, Map<Position, BlockEntityShape> blockEntities,
                                   Map<Position, ProposedCell> proposed) {
        return new BandFacts(answers, blockEntities, proposed, true);
    }

    private static final Detection REFUSED = new Detection(Status.UNSUPPORTED, List.of(), false);

    @Test
    void keysAConductorFactByItsStateAndQueryPositions() {
        var facts = facts(Map.of(SELF, Answer.flag(true), FROM_NEIGHBOUR, Answer.flag(false)),
                Map.of(), Map.of());

        var result = detect(bands -> bands.flag(SELF) && !bands.flag(FROM_NEIGHBOUR)
                ? cross(bands.boundary()) : List.of(), Map.of(CELL, "minecraft:shulker_box"), facts, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void refusesAFactTheBandNeverCaptured() {
        assertRefusedOnlyByTheConsult(bands -> {
            bands.flag(SELF);
            return cross(bands.boundary());
        }, Map.of(), BandFacts.NONE, BandFacts.NONE);
    }

    @Test
    void keepsAnUnknownAnswerDistinctFromFalse() {
        var unknown = facts(Map.of(SELF, Answer.unknown()), Map.of(), Map.of());
        var no = facts(Map.of(SELF, Answer.flag(false)), Map.of(), Map.of());

        var answeredFalse = detect(bands -> bands.flag(SELF) ? cross(bands.boundary()) : List.of(),
                Map.of(), no, BandFacts.NONE);

        assertEquals(REFUSED, detect(bands -> {
            bands.flag(SELF);
            return cross(bands.boundary());
        }, Map.of(), unknown, BandFacts.NONE));
        assertEquals(Status.RESOLVED, answeredFalse.status());
        assertFalse(answeredFalse.connected());
    }

    @Test
    void refusesAConsultOutsideThePairedBands() {
        var interior = new Fact(Query.CONDUCTOR, new Position(-19, 3, -24), new Position(-19, 3, -24), null);

        assertRefusedOnlyByTheConsult(bands -> {
            bands.fact(interior);
            return cross(bands.boundary());
        }, Map.of(), BandFacts.NONE, BandFacts.NONE);
    }

    @Test
    void rejectsASummaryFactWhoseQueryLeavesItsOwnBand() {
        var outside = new Fact(Query.CONDUCTOR, CELL, new Position(-16, 3, -24), null);
        var facts = facts(Map.of(outside, Answer.flag(true)), Map.of(), Map.of());

        assertThrows(IllegalArgumentException.class,
                () -> new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320, Map.of(), facts));
    }

    @Test
    void readsACapturedSignalAnswer() {
        var toward = new Fact(Query.SIGNAL, CELL, CELL, Face.UP);
        var signal = facts(Map.of(toward, Answer.level(9)), Map.of(), Map.of());

        var result = detect(bands -> bands.level(toward) == 9 ? cross(bands.boundary()) : List.of(),
                Map.of(), signal, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void answersAProposedFactThroughTheProposedQueryCell() {
        var pair = new Fact(Query.SUPPORT, CELL, NEIGHBOUR, Face.UP);
        var completed = facts(Map.of(pair, Answer.flag(true)), Map.of(), Map.of());
        var proposed = BandFacts.withProposal(completed, Map.of(NEIGHBOUR,
                new ProposedCell("minecraft:air", null, Map.of(pair, Answer.flag(false)))));

        var result = detect(bands -> bands.flag(pair) && Answer.flag(false).equals(bands.proposedFact(pair))
                ? cross(bands.boundary())
                : List.of(), Map.of(), proposed, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void rejectsAProposalWhoseAnswerLeavesTheBand() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(), Map.of());
        var outside = new Fact(Query.CONDUCTOR, CELL, new Position(-16, 3, -24), null);
        var proposed = BandFacts.withProposal(completed,
                Map.of(CELL, new ProposedCell("minecraft:air", null, Map.of(SELF, Answer.flag(false),
                        outside, Answer.flag(false)))));

        assertThrows(IllegalArgumentException.class,
                () -> new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320, Map.of(CELL, "minecraft:stone"), proposed));
    }

    @Test
    void reportsNoCapturedFactsForAnUncapturedBand() {
        var result = detect(bands -> {
            assertFalse(bands.hasFacts());
            return cross(bands.boundary());
        }, Map.of(), BandFacts.NONE, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void reportsCapturedFactsForACapturedFactFreeBand() {
        var empty = facts(Map.of(), Map.of(), Map.of());

        var result = detect(bands -> {
            assertTrue(bands.hasFacts());
            assertNull(bands.blockEntityAt(CELL));
            return cross(bands.boundary());
        }, Map.of(), empty, empty);

        assertTrue(result.connected());
    }

    @Test
    void reportsNoCapturedFactsWhenOneSideWasNotCaptured() {
        var empty = facts(Map.of(), Map.of(), Map.of());

        var result = detect(bands -> {
            assertFalse(bands.hasFacts());
            return cross(bands.boundary());
        }, Map.of(), empty, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void keepsTheCapturedMarkerThroughAProposal() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(CELL, CLOSED), Map.of());

        assertTrue(BandFacts.withProposal(completed, Map.of(CELL,
                new ProposedCell("minecraft:air", null, Map.of(SELF, Answer.flag(false))))).captured());
        assertFalse(BandFacts.withProposal(BandFacts.NONE, Map.of()).captured());
    }

    @Test
    void reportsNoBlockEntityForACapturedCellWithoutOne() {
        var empty = facts(Map.of(), Map.of(), Map.of());

        var result = detect(bands -> {
            assertNull(bands.blockEntityAt(CELL));
            return cross(bands.boundary());
        }, Map.of(), empty, empty);

        assertTrue(result.connected());
    }

    @Test
    void refusesABlockEntityConsultOnAnUncapturedBand() {
        var result = detect(bands -> {
            bands.blockEntityAt(CELL);
            return cross(bands.boundary());
        }, Map.of(), BandFacts.NONE, BandFacts.NONE);

        assertEquals(REFUSED, result);
    }

    @Test
    void rejectsAProposedCellThatAnswersAnotherCellsFact() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(), Map.of());
        var elsewhere = new Fact(Query.CONDUCTOR, NEIGHBOUR, NEIGHBOUR, null);

        assertThrows(IllegalArgumentException.class, () -> BandFacts.withProposal(completed,
                Map.of(CELL, new ProposedCell("minecraft:air", null, Map.of(elsewhere, Answer.flag(false))))));
    }

    @Test
    void refusesAProposedStateForACellTheProposalDoesNotName() {
        assertRefusedOnlyByTheConsult(bands -> {
            bands.proposedStateAt(CELL);
            return cross(bands.boundary());
        }, Map.of(), BandFacts.NONE, BandFacts.NONE);
    }

    @Test
    void rejectsASummaryFactOutsideItsOwnBand() {
        var outside = new Fact(Query.CONDUCTOR, new Position(-19, 3, -24), new Position(-19, 3, -24), null);
        var facts = facts(Map.of(outside, Answer.flag(true)), Map.of(), Map.of());

        assertThrows(IllegalArgumentException.class,
                () -> new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320, Map.of(), facts));
    }

    @Test
    void readsASignalAnswerOnlyAsASignal() {
        var signal = facts(Map.of(SELF, Answer.level(9)), Map.of(), Map.of());

        var result = detect(bands -> {
            assertEquals(9, bands.level(SELF));
            bands.flag(SELF);
            return cross(bands.boundary());
        }, Map.of(), signal, BandFacts.NONE);

        assertEquals(REFUSED, result);
    }

    @Test
    void keepsProposalFactsBesideTheCompletedFacts() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(CELL, CLOSED), Map.of());
        var proposed = BandFacts.withProposal(completed, Map.of(CELL, new ProposedCell(
                "minecraft:shulker_box[open=true]", OPEN, Map.of(SELF, Answer.flag(false)))));

        var result = detect(bands -> {
            assertEquals("minecraft:shulker_box[open=false]", bands.stateAt(CELL));
            assertEquals("minecraft:shulker_box[open=true]", bands.proposedStateAt(CELL));
            assertEquals(CLOSED, bands.blockEntityAt(CELL));
            assertEquals(OPEN, bands.proposedBlockEntityAt(CELL));
            assertTrue(bands.proposed(CELL));
            assertTrue(bands.flag(SELF));
            assertEquals(Answer.flag(false), bands.proposedFact(SELF));
            return cross(bands.boundary());
        }, Map.of(CELL, "minecraft:shulker_box[open=false]"), proposed, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void carriesABlockEntityShapeChangeWithNoBlockStateChange() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(CELL, CLOSED), Map.of());
        var proposed = BandFacts.withProposal(completed, Map.of(CELL, new ProposedCell(
                "minecraft:shulker_box[open=false]", OPEN, Map.of(SELF, Answer.flag(false)))));

        var result = detect(bands -> {
            assertEquals(bands.stateAt(CELL), bands.proposedStateAt(CELL));
            assertNotEquals(bands.blockEntityAt(CELL), bands.proposedBlockEntityAt(CELL));
            assertTrue(bands.flag(SELF));
            assertEquals(Answer.flag(false), bands.proposedFact(SELF));
            return cross(bands.boundary());
        }, Map.of(CELL, "minecraft:shulker_box[open=false]"), proposed, BandFacts.NONE);

        assertTrue(result.connected());
    }

    @Test
    void refusesAProposedFactForACellTheProposalDoesNotName() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(), Map.of());

        assertRefusedOnlyByTheConsult(bands -> {
            bands.proposedFact(SELF);
            return cross(bands.boundary());
        }, Map.of(), completed, BandFacts.NONE);
    }

    @Test
    void rejectsAProposalThatDropsACompletedFact() {
        var completed = facts(Map.of(SELF, Answer.flag(true)), Map.of(), Map.of());

        assertThrows(IllegalArgumentException.class, () -> BandFacts.withProposal(completed,
                Map.of(CELL, new ProposedCell("minecraft:shulker_box", null, Map.of()))));
    }

    @Test
    void rejectsAFaceOnTheConductorPredicate() {
        assertThrows(IllegalArgumentException.class, () -> new Fact(Query.CONDUCTOR, CELL, CELL, Face.UP));
    }

    @Test
    void rejectsAFacedPredicateWithoutAFace() {
        assertThrows(IllegalArgumentException.class, () -> new Fact(Query.SUPPORT, CELL, CELL, null));
    }

    @Test
    void rejectsASignalOutsideTheVanillaRange() {
        assertThrows(IllegalArgumentException.class, () -> Answer.level(16));
    }

    @Test
    void rejectsAnIncompleteBlockEntityShape() {
        assertThrows(IllegalArgumentException.class, () -> new BlockEntityShape("", "0,0,0,1,1,1"));
    }

    /**
     * The fail-closed refusal, and the same bands resolving when the rule makes no consult, so the refusal is
     * attributable to the consult the test set up rather than to the bands themselves.
     */
    private static void assertRefusedOnlyByTheConsult(Rule consult, Map<Position, String> states,
                                                      BandFacts first, BandFacts second) {
        assertEquals(REFUSED, detect(consult, states, first, second));
        assertEquals(Status.RESOLVED, detect(bands -> cross(bands.boundary()), states, first, second).status());
    }

    private static Detection detect(Rule rule, Map<Position, String> states, BandFacts first, BandFacts second) {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, rule));
        return index.evaluate(EAST, FIRST, FIRST,
                new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320, states, first),
                new Summary(DIMENSION, EAST, B, FIRST, ID, -64, 320, Map.of(), second));
    }
}
