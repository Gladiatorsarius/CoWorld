package gladiatorsarius.coworld.server.redstone;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

/**
 * Rules are provided by a version-specific adapter, not inferred from block or JAR names. The coverage a
 * boundary sees is derived from the families the supplied rules declare, so no adapter can claim a
 * complete registry while a family its mod set needs has no rule.
 *
 * <p>A family counts as supplied when a rule names it or when {@code boundFamilies} names it: a rule bound
 * to one pending operation instead of to a band summary, such as the piston move rule, cannot sit in
 * {@code rules} but still supplies its family. A family that is present but narrowed stays present: the
 * rule refuses the cases it cannot prove, and that refusal resolves the boundary, not the registry.
 */
public record DependencyRuleRegistry(Identity identity, Reach reach, Set<Family> required,
                                     Set<Family> boundFamilies, List<Rule> rules, List<BoundRule> boundRules) {
    /**
     * A rule bound to one pending operation instead of to a band summary, such as the piston move rule: it can only
     * publish dependencies for a boundary when the proposal it was bound to is in hand.
     */
    public interface BoundRule {
        List<Dependency> dependencies(BorderBandIndex.Bands bands, VanillaPistonMoveFootprint.Footprint footprint);
    }

    public DependencyRuleRegistry {
        Objects.requireNonNull(identity);
        Objects.requireNonNull(reach);
        Objects.requireNonNull(required);
        Objects.requireNonNull(boundFamilies);
        required = ordered(required);
        boundFamilies = ordered(boundFamilies);
        rules = List.copyOf(rules);
        boundRules = List.copyOf(boundRules);
    }

    public DependencyRuleRegistry(Identity identity, Reach reach, Set<Family> required,
                                  Set<Family> boundFamilies, List<Rule> rules) {
        this(identity, reach, required, boundFamilies, rules, List.of());
    }

    public DependencyRuleRegistry(Identity identity, Reach reach, Set<Family> required, List<Rule> rules) {
        this(identity, reach, required, Set.of(), rules, List.of());
    }

    /** The families a vanilla-only mod set needs: every family except the one mods must supply. */
    public static Set<Family> vanillaFamilies() {
        return Collections.unmodifiableSet(EnumSet.complementOf(EnumSet.of(Family.MODS_NONLOCAL)));
    }

    /** The families a mod set needs once it declares a mod that adds or alters a dependency. */
    public static Set<Family> modFamilies() {
        return Collections.unmodifiableSet(EnumSet.allOf(Family.class));
    }

    private static Set<Family> ordered(Set<Family> families) {
        return families.isEmpty() ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(families));
    }

    public record Identity(String gameVersion, String modSetIdentity, int ruleVersion) {
        public Identity {
            if (gameVersion.isBlank() || modSetIdentity.isBlank() || ruleVersion < 1) {
                throw new IllegalArgumentException("Invalid dependency rule identity");
            }
        }
    }

    /** The adapter's proof that every behavior its rules cover has a bounded reach. */
    public enum Reach { BOUNDED, UNBOUNDED }

    /**
     * COMPLETE requires a supplied rule for every family this mod set needs, and is derived from the
     * supplied rules rather than declared. UNBOUNDED outranks both: a reach the adapter cannot bound
     * refuses the world.
     */
    public enum Coverage { COMPLETE, PARTIAL, UNBOUNDED }

    /** The mandatory rule families of the dependency table in docs/redstone.md. */
    public enum Family {
        SIGNAL, CONDUCTORS, DUST, REPEATERS_COMPARATORS, UPDATES_OBSERVERS, QUASI_CONNECTIVITY,
        PISTONS_MOVING_BLOCKS, MODS_NONLOCAL
    }

    public Coverage coverage() {
        if (reach == Reach.UNBOUNDED) return Coverage.UNBOUNDED;
        return missingFamilies().isEmpty() ? Coverage.COMPLETE : Coverage.PARTIAL;
    }

    /** The families this mod set needs that no supplied rule covers, in table order. */
    public Set<Family> missingFamilies() {
        var missing = EnumSet.noneOf(Family.class);
        var supplied = suppliedFamilies();
        for (var family : required) {
            if (!supplied.contains(family)) missing.add(family);
        }
        return Collections.unmodifiableSet(missing);
    }

    /** Every family a supplied rule names, plus the families a rule bound to one operation covers. */
    public Set<Family> suppliedFamilies() {
        var supplied = EnumSet.noneOf(Family.class);
        supplied.addAll(boundFamilies);
        for (var rule : rules) {
            var family = rule.family();
            if (family != null) supplied.add(family);
        }
        return Collections.unmodifiableSet(supplied);
    }

    @FunctionalInterface
    public interface Rule {
        List<Dependency> dependencies(BorderBandIndex.Bands bands);

        /** The family this rule covers, or null when it names none, which cannot complete a registry. */
        default Family family() {
            return null;
        }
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
