package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class RedstoneSetGraphTest {
    private static final Boundary AB = new Boundary(A, B);
    private static final Boundary BC = new Boundary(B, C);
    private static final Boundary CD = new Boundary(D, C);
    private static final Boundary DA = new Boundary(A, D);
    private static final Set<Chunk> SQUARE = Set.of(A, B, C, D);

    @Test
    void matchesRevisionOnlyTheObservedStampOfThatChunk() {
        var graph = graph(Coverage.COMPLETE);
        graph.observe(A, NEXT);

        assertTrue(graph.matchesRevision(DIMENSION, A, NEXT));
        assertFalse(graph.matchesRevision(DIMENSION, A, FIRST));
        assertFalse(graph.matchesRevision(DIMENSION, B, NEXT));
        assertFalse(graph.matchesRevision("test:other", A, NEXT));
    }

    @Test
    void removalKeepsAnAlternateRoute() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(BC, CD, DA));

        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, SQUARE), graph.component(A));
    }

    @Test
    void removalSplitsTheRecomputedComponent() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(BC, CD));

        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(A)), graph.component(A));
        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(B, C, D)), graph.component(B));
    }

    @Test
    void staleFarBorderRefusesTheWholeKnownComponent() {
        var graph = square(Coverage.COMPLETE);
        graph.observe(C, NEW_OWNER);

        assertEquals(new RedstoneSetGraph.Component(Status.STALE, SQUARE), graph.component(A));
    }

    @Test
    void aTrackedNeighbourWithoutAVerdictCannotProveAConnectedPairIsComplete() {
        var graph = graph(Coverage.COMPLETE);
        graph.observe(A, FIRST);
        graph.observe(B, FIRST);
        // C is tracked, so its border with B is an unproven seam rather than the edge of the tracked region.
        graph.observe(C, FIRST);
        publish(graph, AB, FIRST, FIRST, Set.of(AB));

        assertEquals(new RedstoneSetGraph.Component(Status.MISSING, Set.of(A, B)), graph.component(A));
    }

    @Test
    void partialRegistryRefusesAnOtherwiseClosedComponent() {
        var graph = square(Coverage.PARTIAL);

        assertEquals(Status.UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void unboundedBehaviorRefusesTheDimensionEvenWithNoBandMetadata() {
        var graph = graph(Coverage.UNBOUNDED);

        assertEquals(Status.WORLD_UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void outOfOrderPublicationCannotReplaceNewerTopology() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(BC, CD));
        publish(graph, AB, FIRST, FIRST, Set.of(AB));

        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(A)), graph.component(A));
    }

    @Test
    void conflictingSummaryAtSameStampRetainsKnownLinks() {
        var graph = square(Coverage.COMPLETE);
        publish(graph, AB, FIRST, FIRST, Set.of());

        assertEquals(new RedstoneSetGraph.Component(Status.UNSUPPORTED, SQUARE), graph.component(A));
    }

    @Test
    void otherSideAdvancingDoesNotPermitConflictingPayloadAtAnUnchangedStamp() {
        var graph = square(Coverage.COMPLETE);
        graph.observe(B, NEXT);
        publish(graph, AB, FIRST, NEXT, Set.of());

        assertEquals(Status.UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void conflictingVersionRemainsDisputedWhenOriginalSummaryReturns() {
        var graph = square(Coverage.COMPLETE);
        publish(graph, AB, FIRST, FIRST, Set.of());
        publish(graph, AB, FIRST, FIRST, Set.of(AB));

        assertEquals(Status.UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void currentSideConflictIsIngestedWhenThePeerIsStale() {
        var graph = square(Coverage.COMPLETE);
        graph.update(AB, band(AB, A, FIRST), band(AB, B, new Revision(2, 3)));
        publish(graph, AB, FIRST, FIRST, Set.of(AB));

        assertEquals(Status.UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void currentSideConflictIsIngestedWhenThePeerIsMissing() {
        var graph = square(Coverage.COMPLETE);
        graph.update(AB, band(AB, A, FIRST), null);
        publish(graph, AB, FIRST, FIRST, Set.of(AB));

        assertEquals(Status.UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void ruleRefusalDoesNotDiscardValidlyStampedEvidence() {
        var graph = graph(Coverage.COMPLETE);
        graph.observe(A, FIRST);
        graph.observe(B, FIRST);
        var cell = cross(AB).getFirst().path().getLast().position();
        var unknown = new Summary(DIMENSION, AB, A, FIRST, ID, -64, 320, Map.of(cell, "test:unknown"));
        graph.update(AB, unknown, band(AB, B, FIRST));
        var replay = graph.update(AB, band(AB, A, FIRST), band(AB, B, FIRST));

        assertEquals(Status.UNSUPPORTED, replay.status());
    }

    @Test
    void malformedSideDoesNotReplacePreviouslyAcceptedEvidence() {
        var graph = square(Coverage.COMPLETE);
        var wrongDimension = new Summary("test:other", AB, A, FIRST, ID, -64, 320, Map.of());
        graph.update(AB, wrongDimension, band(AB, B, FIRST));

        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, SQUARE), graph.component(A));
    }

    /**
     * A retired chunk is one this server is not simulating, so the seams beside it are the edge of the tracked
     * region and the remaining set stays whole instead of being refused: a boundary stamped MISSING by the retire
     * is not an unproven seam, because no capture here could ever settle a chunk that is not loaded.
     */
    @Test
    void retiringAChunkLeavesItsNeighboursAsTheEdgeOfTheTrackedRegion() {
        var graph = square(Coverage.COMPLETE);
        graph.retire(B);

        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(A, C, D)), graph.component(A));
    }

    /**
     * The other half of that rule: a chunk that comes back is tracked again with no verdict, so its seams are
     * unproven until a capture settles them and the set is not offered in pieces while they are. Once both seams
     * are captured the connected set merges again.
     */
    @Test
    void aChunkThatComesBackLeavesTheSeamUnprovenUntilItIsCapturedAgain() {
        var graph = square(Coverage.COMPLETE);
        graph.retire(B);
        graph.observe(B, NEW_OWNER);

        assertEquals(new RedstoneSetGraph.Component(Status.MISSING, Set.of(A, C, D)), graph.component(A),
            "a neighbour tracked again with no verdict is an unproven seam, so the set beside it is not ranked");

        publish(graph, AB, FIRST, NEW_OWNER, Set.of(AB));
        assertEquals(new RedstoneSetGraph.Component(Status.MISSING, Set.of(A, B, C, D)), graph.component(A),
            "one captured seam is not the whole set: the other boundaries of the returning chunk are unproven too");

        // Every boundary of the returning chunk has to be captured, not only the two inside the set: a border
        // toward a chunk this server tracks again carries the retire's stamp until a capture replaces it.
        for (var border : Boundary.around(B)) {
            if (border.equals(AB) || border.equals(BC)) continue;
            publish(graph, border, border.first().equals(B) ? NEW_OWNER : FIRST,
                border.second().equals(B) ? NEW_OWNER : FIRST, Set.of(AB, BC));
        }
        publish(graph, BC, NEW_OWNER, FIRST, Set.of(AB, BC));

        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, SQUARE), graph.component(A),
            "with every seam of the returning chunk captured, the connected set is whole again");
    }

    @Test
    void retiringOtherSidePreservesLiveSideDisputes() {
        var graph = square(Coverage.COMPLETE);
        publish(graph, AB, FIRST, FIRST, Set.of());
        graph.retire(B);
        graph.observe(B, NEW_OWNER);
        publish(graph, AB, FIRST, NEW_OWNER, Set.of(AB));

        assertEquals(Status.UNSUPPORTED, graph.component(A).status());
    }

    @Test
    void reevaluatesRulesOnlyWhenCurrentPairChanges() {
        var evaluations = new AtomicInteger();
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, bands -> {
            evaluations.incrementAndGet();
            return cross(bands.boundary());
        }));
        var graph = new RedstoneSetGraph(index);
        graph.observe(A, FIRST);
        graph.observe(B, FIRST);
        var first = band(AB, A, FIRST);
        var second = band(AB, B, FIRST);
        var initial = graph.update(AB, first, second);
        var duplicate = graph.update(AB, band(AB, A, FIRST), band(AB, B, FIRST));
        var stale = graph.update(AB, band(AB, A, new Revision(2, 3)), null);
        var missing = graph.update(AB, null, null);

        assertEquals(initial, duplicate);
        assertEquals(initial, stale);
        assertEquals(initial, missing);
        assertEquals(1, evaluations.get());

        graph.observe(A, NEXT);
        graph.update(AB, band(AB, A, NEXT), second);

        assertEquals(2, evaluations.get());
    }

    @Test
    void oldOwnerObservationCannotRollBackNewOwner() {
        var graph = square(Coverage.COMPLETE);
        graph.observe(A, NEW_OWNER);
        graph.observe(A, NEXT);

        assertEquals(Status.STALE, graph.component(A).status());
    }

    @Test
    void previewJoinsOnlyTheAffectedOldComponents() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(BC, CD));

        var preview = graph.preview(AB, proposed(AB, NEXT, "test:link"), band(AB, B, FIRST));

        assertEquals(Status.RESOLVED, preview.status());
        assertEquals(Set.of(resolved(A), resolved(B, C, D)), preview.before());
        assertEquals(Set.of(resolved(A, B, C, D)), preview.after());
    }

    @Test
    void previewSplitsTheOldComponentAtItsOnlyLink() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(AB, BC, CD));

        var preview = graph.preview(AB, band(AB, A, NEXT), band(AB, B, FIRST));

        assertEquals(Status.RESOLVED, preview.status());
        assertEquals(Set.of(resolved(A, B, C, D)), preview.before());
        assertEquals(Set.of(resolved(A), resolved(B, C, D)), preview.after());
    }

    @Test
    void previewRemovalPreservesAnAlternatePath() {
        var graph = square(Coverage.COMPLETE);

        var preview = graph.preview(AB, band(AB, A, FIRST), band(AB, B, FIRST));

        assertEquals(Status.RESOLVED, preview.status());
        assertEquals(Set.of(resolved(A, B, C, D)), preview.before());
        assertEquals(preview.before(), preview.after());
    }

    @Test
    void previewLeavesLiveTopologyAndCurrentBandEvidenceUnchanged() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(AB, BC, CD));
        graph.preview(AB, band(AB, A, NEXT), band(AB, B, FIRST));

        var replay = graph.update(AB, null, null);

        assertEquals(Status.RESOLVED, replay.status());
        assertTrue(replay.connected());
        assertEquals(resolved(A, B, C, D), graph.component(A));
    }

    @Test
    void previewResultComponentSetsAreImmutable() {
        var graph = square(Coverage.COMPLETE);
        var preview = graph.preview(AB, band(AB, A, FIRST), band(AB, B, FIRST));

        assertThrows(UnsupportedOperationException.class, () -> preview.before().clear());
        assertThrows(UnsupportedOperationException.class, () -> preview.after().clear());
        assertThrows(UnsupportedOperationException.class, () -> preview.after().iterator().next().chunks().clear());
    }

    @Test
    void previewRefusesAnOldOwnerEvenWithANewerVersion() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEW_OWNER, Set.of(AB, BC, CD));

        var preview = graph.preview(AB, band(AB, A, NEXT), band(AB, B, FIRST));

        assertRefused(Status.STALE, preview);
    }

    @Test
    void previewRefusesANewerUncommittedBaseVersion() {
        var graph = square(Coverage.COMPLETE);

        var preview = graph.preview(AB, band(AB, A, NEXT), band(AB, B, FIRST));

        assertRefused(Status.STALE, preview);
    }

    @Test
    void previewRefusesAStaleFarBorderEvenIfItWouldBeSplitOff() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(AB, BC, CD));
        graph.observe(C, NEXT);

        var preview = graph.preview(AB, band(AB, A, NEXT), band(AB, B, FIRST));

        assertRefused(Status.STALE, preview);
    }

    @Test
    void anUntrackedNeighbourOwnedByAUnitStillRefusesTheComponent() {
        // The neighbour is not tracked here, but a unit of this server simulates it, so its seam is unreadable
        // rather than the edge of the tracked region: reading it as an edge would give one seam two authorities.
        var graph = new RedstoneSetGraph(new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE,
            bands -> List.of())), chunk -> chunk.equals(new Chunk(-2, -3)));
        graph.observe(A, FIRST);
        graph.observe(B, FIRST);
        publish(graph, AB, FIRST, FIRST, Set.of(AB));

        var component = graph.component(A);
        assertEquals(Status.MISSING, component.status(),
            "an owned neighbour this server does not track is an unreadable seam, not a region edge");
        assertTrue(component.chunks().contains(A));
    }

    @Test
    void aNeighbourThatStartsBeingTrackedRefusesThePairUntilItsSeamHasAVerdictThenMerges() {
        var graph = graph(Coverage.COMPLETE);
        graph.observe(A, FIRST);
        graph.observe(B, FIRST);
        publish(graph, AB, FIRST, FIRST, Set.of(AB));
        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(A, B)), graph.component(A));

        // C starts ticking, so the seam it shares with B is unproven until it is captured.
        graph.observe(C, FIRST);
        assertEquals(new RedstoneSetGraph.Component(Status.MISSING, Set.of(A, B)), graph.component(A));

        publish(graph, BC, FIRST, FIRST, Set.of(AB, BC));
        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(A, B, C)), graph.component(A));
    }

    @Test
    void previewRefusesAPairWithATrackedNeighbourThatHasNoVerdict() {
        var graph = graph(Coverage.COMPLETE);
        graph.observe(A, FIRST);
        graph.observe(B, FIRST);
        graph.observe(C, FIRST);
        publish(graph, AB, FIRST, FIRST, Set.of());

        var preview = graph.preview(AB, proposed(AB, FIRST, "test:link"), band(AB, B, FIRST));

        assertRefused(Status.MISSING, preview);
    }

    @Test
    void previewRefusesMissingProposedEvidenceRatherThanReusingTheCachedSide() {
        var graph = square(Coverage.COMPLETE);

        var preview = graph.preview(AB, band(AB, A, FIRST), null);

        assertRefused(Status.MISSING, preview);
    }

    @Test
    void previewRefusesAnUnsupportedProposedRuleEvenIfTheLivePairWasResolved() {
        var graph = square(Coverage.COMPLETE);

        var preview = graph.preview(AB, proposed(AB, FIRST, "test:unknown"), band(AB, B, FIRST));

        assertRefused(Status.UNSUPPORTED, preview);
        assertEquals(resolved(A, B, C, D), graph.component(A));
    }

    @Test
    void previewRefusesAConflictingLivePairEvenWithValidProposedBands() {
        var graph = square(Coverage.COMPLETE);
        publish(graph, AB, FIRST, FIRST, Set.of());

        var preview = graph.preview(AB, proposed(AB, FIRST, "test:link"), band(AB, B, FIRST));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void previewRefusesAPartialRegistry() {
        var graph = square(Coverage.PARTIAL);

        var preview = graph.preview(AB, proposed(AB, FIRST, "test:link"), band(AB, B, FIRST));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void previewRefusesAChangedCornerSharedWithAnotherBorder() {
        var graph = square(Coverage.COMPLETE);
        var corner = new Position(A.x() * 16 + 15, 3, A.z() * 16 + 15);
        var changed = new Summary(DIMENSION, AB, A, FIRST, ID, -64, 320, Map.of(corner, "test:link"));

        var preview = graph.preview(AB, changed, band(AB, B, FIRST));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void previewAllowsANonCornerChangeAcrossAZBoundary() {
        var graph = square(Coverage.COMPLETE);
        replace(graph, A, NEXT, Set.of(BC, CD));

        var preview = graph.preview(DA, proposed(DA, NEXT, "test:link"), band(DA, D, FIRST));

        assertEquals(Status.RESOLVED, preview.status());
        assertEquals(Set.of(resolved(A), resolved(B, C, D)), preview.before());
        assertEquals(Set.of(resolved(A, B, C, D)), preview.after());
    }

    @Test
    void previewRefusesACornerChangeAcrossAZBoundary() {
        var graph = square(Coverage.COMPLETE);
        var corner = new Position(A.x() * 16 + 1, 3, A.z() * 16 + 14);
        var changed = new Summary(DIMENSION, DA, A, FIRST, ID, -64, 320, Map.of(corner, "test:link"));

        var preview = graph.preview(DA, changed, band(DA, D, FIRST));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void previewRefusesRemovingACornerPresentInTheCachedBands() {
        var corner = new Position(A.x() * 16 + 15, 3, A.z() * 16 + 15);
        var graph = square(Coverage.COMPLETE, corner);
        assertEquals(resolved(A, B, C, D), graph.component(A));

        var preview = graph.preview(DA, proposed(DA, FIRST, "test:link"), band(DA, D, FIRST));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    private static RedstoneSetGraph.Component resolved(Chunk... chunks) {
        return new RedstoneSetGraph.Component(Status.RESOLVED, Set.of(chunks));
    }

    private static void assertRefused(Status status, RedstoneSetGraph.Preview preview) {
        assertEquals(status, preview.status());
        assertTrue(preview.before().isEmpty());
        assertTrue(preview.after().isEmpty());
    }

    private static Summary proposed(Boundary boundary, Revision base, String state) {
        var cell = cross(boundary).getFirst().path().getLast().position();
        return new Summary(DIMENSION, boundary, boundary.first(), base, ID, -64, 320, Map.of(cell, state));
    }

    private static RedstoneSetGraph graph(Coverage coverage) {
        return new RedstoneSetGraph(new BorderBandIndex(DIMENSION, -64, 320, registry(coverage, bands -> {
            var dependencies = cross(bands.boundary());
            var state = bands.stateAt(dependencies.getFirst().path().getLast().position());
            return switch (state) {
                case "test:link" -> dependencies;
                case "test:unknown" -> throw bands.unsupported();
                default -> List.of();
            };
        })));
    }

    @Test
    void anUpdateThatBreaksOneBorderMovesTheComponentWithoutAnotherObserve() {
        var graph = square(Coverage.COMPLETE);
        assertEquals(new RedstoneSetGraph.Component(Status.RESOLVED, SQUARE), graph.component(A));

        // One border of the square stops carrying the link, reported through update() alone: no observe, no retire.
        publish(graph, BC, FIRST, FIRST, Set.of(AB, CD, DA));

        var after = graph.component(A);
        assertTrue(after.status() != Status.RESOLVED || !after.chunks().containsAll(SQUARE),
            "the component is recomputed from the border that changed, not answered from the cached one: " + after);
    }

    private static RedstoneSetGraph square(Coverage coverage) {
        return square(coverage, null);
    }

    private static RedstoneSetGraph square(Coverage coverage, Position cachedCorner) {
        var graph = graph(coverage);
        var borders = SQUARE.stream().flatMap(chunk -> Boundary.around(chunk).stream()).distinct().toList();
        borders.forEach(border -> {
            graph.observe(border.first(), FIRST);
            graph.observe(border.second(), FIRST);
        });
        var links = Set.of(AB, BC, CD, DA);
        borders.forEach(border -> {
            var first = border.first();
            var second = border.second();
            var firstBand = links.contains(border) ? proposed(border, FIRST, "test:link") : band(border, first, FIRST);
            graph.update(border, copyWithCorner(firstBand, cachedCorner),
                    copyWithCorner(band(border, second, FIRST), cachedCorner));
        });
        return graph;
    }

    private static Summary copyWithCorner(Summary original, Position corner) {
        if (corner == null || !original.boundary().includes(original.chunk(), corner)) {
            return original;
        }
        var states = new HashMap<>(original.states());
        states.put(corner, "test:cached");
        return new Summary(original.dimension(), original.boundary(), original.chunk(), original.revision(),
                original.rules(), original.minY(), original.maxYExclusive(), states);
    }

    private static void replace(RedstoneSetGraph graph, Chunk chunk, Revision revision, Set<Boundary> links) {
        graph.observe(chunk, revision);
        Boundary.around(chunk).forEach(boundary -> publish(graph, boundary,
                boundary.first().equals(chunk) ? revision : FIRST,
                boundary.second().equals(chunk) ? revision : FIRST, links));
    }

    private static void publish(RedstoneSetGraph graph, Boundary boundary, Revision first, Revision second,
                                Set<Boundary> links) {
        var cell = cross(boundary).getFirst().path().getLast().position();
        var band = new Summary(DIMENSION, boundary, boundary.first(), first, ID, -64, 320,
                links.contains(boundary) ? Map.of(cell, "test:link") : Map.of());
        graph.update(boundary, band, band(boundary, boundary.second(), second));
    }
}
