package gladiatorsarius.coworld.server.redstone;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

final class BorderRuleFixtures {
    static final Chunk A = new Chunk(-2, -2);
    static final Chunk B = new Chunk(-1, -2);
    static final Chunk C = new Chunk(-1, -1);
    static final Chunk D = new Chunk(-2, -1);
    static final Revision FIRST = new Revision(2, 4);
    static final Revision NEXT = new Revision(2, 5);
    static final Revision NEW_OWNER = new Revision(3, 0);
    static final Identity ID = new Identity("test-game", "test-mods", 1);
    static final String DIMENSION = "test:world";

    static DependencyRuleRegistry registry(Coverage coverage, Rule rule) {
        return switch (coverage) {
            case COMPLETE -> TestRuleSets.complete(ID, rule);
            case PARTIAL -> new DependencyRuleRegistry(ID, Reach.BOUNDED, vanillaFamilies(), List.of(rule));
            case UNBOUNDED -> new DependencyRuleRegistry(ID, Reach.UNBOUNDED, vanillaFamilies(), List.of(rule));
        };
    }

    static Summary band(Boundary side, Chunk chunk, Revision revision) {
        return new Summary(DIMENSION, side, chunk, revision, ID, -64, 320, Map.of());
    }

    static Detection detect(Boundary boundary, Rule rule) {
        return new BorderBandIndex(DIMENSION, -64, 320, registry(Coverage.COMPLETE, rule)).evaluate(
                boundary, FIRST, FIRST, band(boundary, boundary.first(), FIRST),
                band(boundary, boundary.second(), FIRST));
    }

    static Summary summary(Boundary boundary, Chunk chunk, Map<Position, String> states) {
        return summary(boundary, chunk, states, Map.of());
    }

    /** A band that carries only the cells it owns and the facts whose state cell it owns. */
    static Summary summary(Boundary boundary, Chunk chunk, Map<Position, String> states,
                           Map<BandFacts.Fact, BandFacts.Answer> facts) {
        var own = new HashMap<Position, String>();
        var answers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
        for (var entry : states.entrySet()) {
            if (owns(chunk, entry.getKey())) own.put(entry.getKey(), entry.getValue());
        }
        for (var entry : facts.entrySet()) {
            if (owns(chunk, entry.getKey().state())) answers.put(entry.getKey(), entry.getValue());
        }
        return new Summary(DIMENSION, boundary, chunk, FIRST, ID, -64, 320, own,
                new BandFacts(answers, Map.of(), Map.of(), !answers.isEmpty()));
    }

    static boolean owns(Chunk chunk, Position position) {
        return (position.x() >> 4) == chunk.x() && (position.z() >> 4) == chunk.z();
    }

    static List<Dependency> cross(Boundary side) {
        var a = side.first();
        boolean xAxis = a.x() != side.second().x();
        var from = new Position(a.x() * 16 + (xAxis ? 15 : 8), 3, a.z() * 16 + (xAxis ? 8 : 15));
        var to = new Position(from.x() + (xAxis ? 1 : 0), 3, from.z() + (xAxis ? 0 : 1));
        return List.of(new Dependency(Kind.UPDATE, List.of(Node.block(to), Node.block(from))));
    }

    private BorderRuleFixtures() {}
}
