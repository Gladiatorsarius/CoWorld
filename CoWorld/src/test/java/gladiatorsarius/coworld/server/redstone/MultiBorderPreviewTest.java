package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static gladiatorsarius.coworld.server.redstone.RedstoneSetGraph.*;
import static org.junit.jupiter.api.Assertions.*;

class MultiBorderPreviewTest {
    private static final Chunk CENTER = new Chunk(-1, -1);
    private static final Chunk EAST = new Chunk(0, -1);
    private static final Chunk SOUTH = new Chunk(-1, 0);
    private static final Chunk DIAGONAL = new Chunk(0, 0);
    private static final Boundary X = new Boundary(CENTER, EAST);
    private static final Boundary Z = new Boundary(CENTER, SOUTH);
    private static final Boundary EAST_TO_DIAGONAL = new Boundary(EAST, DIAGONAL);
    private static final Boundary SOUTH_TO_DIAGONAL = new Boundary(SOUTH, DIAGONAL);
    private static final Position CORNER = new Position(-2, 0, -2);
    private static final Position EAST_LINK = new Position(8, 0, -1);
    private static final Position SOUTH_LINK = new Position(-1, 0, 8);
    private static final Revision BASE = new Revision(2, 4);
    private static final Revision NEXT = new Revision(2, 5);
    private static final Identity RULES = new Identity("test-game", "test-mods", 1);
    private static final String LINK = "test:link";
    private static final String X_ONLY = "test:x-only";
    private static final String Z_ONLY = "test:z-only";
    private static final String AIR = "minecraft:air";

    @Test
    void matchingCornerPlacementJoinsThreeOldComponentsThroughBothBorders() {
        var graph = graph(AIR, false);

        var preview = graph.preview(proposed(Z, LINK), proposed(X, LINK));

        assertEquals(new Preview(Status.RESOLVED, Set.of(component(CENTER), component(EAST), component(SOUTH)),
                Set.of(component(CENTER, EAST, SOUTH))), preview);
    }

    @Test
    void removingBothLinksAtOnceSplitsCenterButKeepsTheAlternateRoute() {
        var graph = graph(LINK, true);
        var explicitAir = proposal(X, BASE, Map.of(CORNER, AIR));

        var preview = graph.preview(explicitAir, proposed(Z, AIR));

        assertEquals(new Preview(Status.RESOLVED, Set.of(component(CENTER, EAST, SOUTH, DIAGONAL)),
                Set.of(component(CENTER), component(EAST, SOUTH, DIAGONAL))), preview);
    }

    @Test
    void oneCornerEditCanRemoveOneLinkAndAddTheOther() {
        var graph = graph(X_ONLY, false);

        var preview = graph.preview(proposed(X, Z_ONLY), proposed(Z, Z_ONLY));

        assertEquals(new Preview(Status.RESOLVED, Set.of(component(CENTER, EAST), component(SOUTH)),
                Set.of(component(CENTER, SOUTH), component(EAST))), preview);
    }

    @Test
    void successfulPreviewLeavesBothLiveEdgesAndTheirEvidenceUnchanged() {
        var graph = graph(LINK, false);

        var preview = graph.preview(proposed(X, AIR), proposed(Z, AIR));

        assertEquals(Status.RESOLVED, preview.status());
        assertTrue(graph.update(X, null, null).connected());
        assertTrue(graph.update(Z, null, null).connected());
        assertEquals(component(CENTER, EAST, SOUTH), graph.component(CENTER));
        assertTrue(graph.matchesRevision("test:world", CENTER, BASE));
    }

    @Test
    void refusesWhenOnlyOneBandChangesTheSharedCell() {
        var graph = graph(AIR, false);

        var preview = graph.preview(proposed(X, LINK), proposed(Z, AIR));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void refusesWhenCachedBandsDisagreeAboutTheOldSharedCell() {
        var graph = graph(LINK, AIR, false);

        var preview = graph.preview(proposed(X, AIR), proposed(Z, AIR));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void refusesAnEditAtAnotherCornerNotCoveredByTheProposal() {
        var graph = graph(AIR, false);
        var otherCorner = new Position(-16, 0, -1);
        var extra = proposal(Z, BASE, Map.of(CORNER, LINK, otherCorner, LINK));

        var preview = graph.preview(proposed(X, LINK), extra);

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void refusesAnEditToTheOtherSideOfAProposedBand() {
        var graph = graph(AIR, false);
        var otherSide = band(X, EAST, BASE, Map.of(new Position(0, 0, -8), LINK));
        var extra = new BorderProposal(X, proposed(X, LINK).first(), otherSide);

        var preview = graph.preview(extra, proposed(Z, LINK));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void refusesParallelBandsEvenThoughTheyShareAChunk() {
        var graph = graph(AIR, false);
        var west = new Boundary(CENTER, new Chunk(-2, -1));
        var duplicateAxis = new BorderProposal(west, band(west, west.first(), BASE, Map.of()),
                band(west, CENTER, BASE, Map.of()));

        var preview = graph.preview(proposed(X, LINK), duplicateAxis);

        assertRefused(Status.UNSUPPORTED, preview);
    }

    @Test
    void refusesAStaleRevisionOnTheUnchangedSideOfAProposedBand() {
        var graph = graph(AIR, false);
        graph.observe(SOUTH, NEXT);

        var preview = graph.preview(proposed(X, LINK), proposed(Z, LINK));

        assertRefused(Status.STALE, preview);
    }

    @Test
    void refusesWhenAFarBorderOfAnOldComponentIsStale() {
        var graph = graph(LINK, true);
        graph.observe(DIAGONAL, NEXT);

        var preview = graph.preview(proposed(X, AIR), proposed(Z, AIR));

        assertRefused(Status.STALE, preview);
    }

    @Test
    void refusesWhenTheOldComponentsHaveMissingBorders() {
        var graph = emptyGraph();
        graph.observe(CENTER, BASE);
        graph.observe(EAST, BASE);
        graph.observe(SOUTH, BASE);
        // The rest of CENTER's neighbours are tracked, so their borders are unproven seams.
        graph.observe(new Chunk(-1, -2), BASE);
        graph.observe(new Chunk(-2, -1), BASE);
        publish(graph, proposed(X, AIR));
        publish(graph, proposed(Z, AIR));

        var preview = graph.preview(proposed(X, LINK), proposed(Z, LINK));

        assertRefused(Status.MISSING, preview);
    }

    @Test
    void refusesIfEitherProposedBandCannotResolveItsDependencies() {
        var graph = graph(AIR, false);

        var preview = graph.preview(proposed(X, "test:unsupported"), proposed(Z, "test:unsupported"));

        assertRefused(Status.UNSUPPORTED, preview);
    }

    private static void assertRefused(Status status, Preview preview) {
        assertEquals(new Preview(status, Set.of(), Set.of()), preview);
    }

    private static Component component(Chunk... members) {
        return new Component(Status.RESOLVED, Set.of(members));
    }

    private static RedstoneSetGraph graph(String cornerState, boolean alternateRoute) {
        return graph(cornerState, cornerState, alternateRoute);
    }

    private static RedstoneSetGraph graph(String xState, String zState, boolean alternateRoute) {
        var graph = emptyGraph();
        var borders = Set.of(CENTER, EAST, SOUTH, DIAGONAL).stream()
                .flatMap(chunk -> Boundary.around(chunk).stream()).distinct().toList();
        for (var border : borders) {
            graph.observe(border.first(), BASE);
            graph.observe(border.second(), BASE);
        }
        for (var border : borders) {
            var states = Map.<Position, String>of();
            if (border.equals(X)) {
                states = cornerStates(xState);
            } else if (border.equals(Z)) {
                states = cornerStates(zState);
            } else if (alternateRoute && border.equals(EAST_TO_DIAGONAL)) {
                states = Map.of(EAST_LINK, LINK);
            } else if (alternateRoute && border.equals(SOUTH_TO_DIAGONAL)) {
                states = Map.of(SOUTH_LINK, LINK);
            }
            publish(graph, proposal(border, BASE, states));
        }
        return graph;
    }

    private static RedstoneSetGraph emptyGraph() {
        var registry = TestRuleSets.complete(RULES, (bands -> {
            var boundary = bands.boundary();
            Position source;
            if (boundary.equals(X) || boundary.equals(Z)) {
                source = CORNER;
            } else if (boundary.equals(EAST_TO_DIAGONAL)) {
                source = EAST_LINK;
            } else if (boundary.equals(SOUTH_TO_DIAGONAL)) {
                source = SOUTH_LINK;
            } else {
                return List.of();
            }
            var state = bands.stateAt(source);
            if (boundary.equals(Z) && state.equals("test:unsupported")) {
                throw bands.unsupported();
            }
            boolean connected = state.equals(LINK) || (boundary.equals(X) && state.equals(X_ONLY))
                    || (boundary.equals(Z) && state.equals(Z_ONLY));
            if (!connected) {
                return List.of();
            }
            boolean xAxis = boundary.first().x() != boundary.second().x();
            int dx = xAxis ? 1 : 0;
            int dz = xAxis ? 0 : 1;
            var next = new Position(source.x() + dx, source.y(), source.z() + dz);
            if (source.equals(CORNER)) {
                var across = new Position(next.x() + dx, next.y(), next.z() + dz);
                return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(source), Node.block(next), Node.block(across))));
            }
            return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(source), Node.block(next))));
        }));
        return new RedstoneSetGraph(new BorderBandIndex("test:world", -4, 4, registry));
    }

    private static void publish(RedstoneSetGraph graph, BorderProposal proposal) {
        graph.update(proposal.boundary(), proposal.first(), proposal.second());
    }

    private static BorderProposal proposed(Boundary boundary, String cornerState) {
        return proposal(boundary, BASE, cornerStates(cornerState));
    }

    private static Map<Position, String> cornerStates(String state) {
        return state.equals(AIR) ? Map.of() : Map.of(CORNER, state);
    }

    private static BorderProposal proposal(Boundary boundary, Revision revision, Map<Position, String> firstStates) {
        return new BorderProposal(boundary, band(boundary, boundary.first(), revision, firstStates),
                band(boundary, boundary.second(), revision, Map.of()));
    }

    private static Summary band(Boundary boundary, Chunk chunk, Revision revision, Map<Position, String> states) {
        return new Summary("test:world", boundary, chunk, revision, RULES, -4, 4, states);
    }
}
