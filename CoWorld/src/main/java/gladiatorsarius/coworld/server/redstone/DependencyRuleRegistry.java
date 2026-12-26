package gladiatorsarius.coworld.server.redstone;

import java.util.List;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

/** Rules are provided by a version-specific adapter, not inferred from block or JAR names. */
public record DependencyRuleRegistry(Identity identity, Coverage coverage, List<Rule> rules) {
    public DependencyRuleRegistry {
        Objects.requireNonNull(identity);
        Objects.requireNonNull(coverage);
        rules = List.copyOf(rules);
    }

    public record Identity(String gameVersion, String modSetIdentity, int ruleVersion) {
        public Identity {
            if (gameVersion.isBlank() || modSetIdentity.isBlank() || ruleVersion < 1) {
                throw new IllegalArgumentException("Invalid dependency rule identity");
            }
        }
    }

    /** COMPLETE requires proof from the adapter for exactly this game/mod set and rule version. */
    public enum Coverage { COMPLETE, PARTIAL, UNBOUNDED }

    @FunctionalInterface
    public interface Rule {
        List<Dependency> dependencies(BorderBandIndex.Bands bands);
    }

    public enum Kind { SIGNAL, POTENTIAL_QC, UPDATE, STRUCTURAL, MOVEMENT }

    public enum NodeType { BLOCK, VIRTUAL_QC }

    public record Node(Position position, NodeType type) {
        public Node {
            Objects.requireNonNull(position);
            Objects.requireNonNull(type);
        }

        public static Node block(Position position) {
            return new Node(position, NodeType.BLOCK);
        }
    }

    /** Ordered nodes with explicit face-adjacent steps, including any intermediate position. */
    public record Dependency(Kind kind, List<Node> path) {
        public Dependency {
            Objects.requireNonNull(kind);
            path = List.copyOf(path);
            if (path.size() < 2 || path.size() > 3) {
                throw new IllegalArgumentException("A local dependency needs one or two steps");
            }
            for (int i = 1; i < path.size(); i++) {
                if (!path.get(i - 1).position().isFaceAdjacent(path.get(i).position())) {
                    throw new IllegalArgumentException("Dependency step is not face adjacent");
                }
            }
        }
    }
}
