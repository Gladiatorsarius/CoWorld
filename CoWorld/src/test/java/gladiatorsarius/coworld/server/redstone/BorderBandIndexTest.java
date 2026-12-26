package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.*;

class BorderBandIndexTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Boundary SOUTH = new Boundary(B, C);

    @Test
    void detectsBothDirectionsAcrossXAtNegativeCoordinates() {
        var reverse = cross(EAST).getFirst();
        var forward = new Dependency(Kind.SIGNAL, reverse.path().reversed());
        var result = detect(EAST, bands -> List.of(reverse, forward));

        assertEquals(Status.RESOLVED, result.status());
        assertEquals(List.of(reverse, forward), result.dependencies());
        assertTrue(result.connected());
    }

    @Test
    void detectsZCrossingAtNegativeCoordinates() {
        var result = detect(SOUTH, bands -> cross(bands.boundary()));

        assertTrue(result.connected());
    }

    @Test
    void admitsExactlyTwoColumnsOnEitherSideIncludingCornersAndBuildHeight() {
        var result = detect(EAST, bands -> {
            assertEquals("minecraft:air", bands.stateAt(new Position(-18, -64, -32)));
            assertEquals("minecraft:air", bands.stateAt(new Position(-15, 319, -17)));
            return List.of();
        });

        assertEquals(Status.RESOLVED, result.status());
        assertFalse(result.connected());
    }

    @Test
    void refusesInteriorRead() {
        var result = detect(EAST, bands -> {
            bands.stateAt(new Position(-19, 3, -24));
            return List.of();
        });

        assertEquals(Status.UNSUPPORTED, result.status());
        assertTrue(result.dependencies().isEmpty());
    }

    @Test
    void refusesMatchingSummariesThatDoNotSpanAuthoritativeBuildHeight() {
        var index = new BorderBandIndex(DIMENSION, -64, 320,
                registry(Coverage.COMPLETE, bands -> fail("truncated rule input")));
        var first = new Summary(DIMENSION, EAST, A, FIRST, ID, 0, 1, Map.of());
        var second = new Summary(DIMENSION, EAST, B, FIRST, ID, 0, 1, Map.of());
        var result = index.evaluate(EAST, FIRST, FIRST, first, second);

        assertEquals(Status.UNSUPPORTED, result.status());
    }

    @Test
    void refusesSummaryThatContainsInterior() {
        assertThrows(IllegalArgumentException.class, () -> new Summary(DIMENSION, EAST, A,
                FIRST, ID, -64, 320, Map.of(new Position(-19, 3, -24), "minecraft:stone")));
    }

    @Test
    void composesLocalPathsThroughConductorAndVirtualNodeWithoutChangingKind() {
        var source = Node.block(new Position(-18, 4, -24));
        var conductor = Node.block(new Position(-17, 4, -24));
        var qc = new Node(new Position(-16, 4, -24), NodeType.VIRTUAL_QC);
        var mechanism = Node.block(new Position(-16, 3, -24));
        var input = new Dependency(Kind.POTENTIAL_QC, List.of(source, conductor, qc));
        var target = new Dependency(Kind.POTENTIAL_QC, List.of(qc, mechanism));

        var result = detect(EAST, bands -> List.of(input, target));

        assertEquals(List.of(input, target), result.dependencies());
        assertTrue(result.connected());
    }

    @Test
    void refusesTruncatedPathOutsideBand() {
        var outside = Node.block(new Position(-19, 4, -24));
        var inside = Node.block(new Position(-18, 4, -24));
        var result = detect(EAST, bands -> List.of(new Dependency(Kind.UPDATE, List.of(outside, inside))));

        assertEquals(Status.UNSUPPORTED, result.status());
    }

    @Test
    void rejectsDiagonalHop() {
        var a = Node.block(new Position(-17, 3, -24));
        var b = Node.block(new Position(-16, 4, -24));

        assertThrows(IllegalArgumentException.class, () -> new Dependency(Kind.SIGNAL, List.of(a, b)));
    }

    @Test
    void rejectsMoreThanTwoHopsInOneLocalCheck() {
        var a = Node.block(new Position(-18, 3, -24));
        var b = Node.block(new Position(-17, 3, -24));
        var c = Node.block(new Position(-16, 3, -24));
        var d = Node.block(new Position(-15, 3, -24));

        assertThrows(IllegalArgumentException.class, () -> new Dependency(Kind.SIGNAL, List.of(a, b, c, d)));
    }

    @Test
    void refusesStaleStateVersion() {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, bands -> fail("stale rule input")));
        var result = index.evaluate(EAST, NEXT, FIRST, band(EAST, A, FIRST), band(EAST, B, FIRST));

        assertEquals(Status.STALE, result.status());
    }

    @Test
    void refusesStaleOwnerGeneration() {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, bands -> fail("old owner")));
        var result = index.evaluate(EAST, NEW_OWNER, FIRST, band(EAST, A, FIRST), band(EAST, B, FIRST));

        assertEquals(Status.STALE, result.status());
    }

    @Test
    void refusesMissingSummary() {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, bands -> fail("missing rule input")));
        var result = index.evaluate(EAST, FIRST, FIRST, band(EAST, A, FIRST), null);

        assertEquals(Status.MISSING, result.status());
    }

    @Test
    void refusesRegistryMismatchBeforeCallingRules() {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, bands -> fail("registry mismatch")));
        var different = new Summary(DIMENSION, EAST, A, FIRST,
                new Identity("test-game", "test-mods", 2), -64, 320, Map.of());
        var result = index.evaluate(EAST, FIRST, FIRST, different, band(EAST, B, FIRST));

        assertEquals(Status.UNSUPPORTED, result.status());
    }

    @Test
    void partialRegistryCannotProveDisconnection() {
        var index = new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.PARTIAL, bands -> List.of()));
        var result = index.evaluate(EAST, FIRST, FIRST, band(EAST, A, FIRST), band(EAST, B, FIRST));

        assertEquals(Status.UNSUPPORTED, result.status());
    }
}
