package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.redstone.BandTokens;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Family;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Reach;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Rule;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.vanillaFamilies;

/**
 * The vanilla 26.3 dependency-rule set of docs/redstone.md, and the registry built from it.
 *
 * <p>Every band-summary family is supplied by a rule of this set, and the piston move family is supplied
 * as a bound family: {@link VanillaPistonMoveRule} needs the resolved proposal beside the two bands, so it
 * cannot sit in the registry's rule list. The coverage the registry reports is therefore derived from these
 * rules, not declared here.
 *
 * <p>One {@link BandTokens} instance serves both directions of the token format for this set, so the token
 * a capture writes and the state a rule resolves cannot drift, and its bounded caches stay confined to the
 * server thread that captures and evaluates bands.
 *
 * <p>The identity is the versioned triple docs/redstone.md requires: the game version, the mod-set identity
 * derived from the execution manifest, and {@link #RULE_VERSION}, which this rule source owns and bumps
 * whenever a rule's published dependencies change.
 */
public final class VanillaRuleRegistry {
    /** The rule source's own version. Bump it whenever a rule's published dependencies change. */
    public static final int RULE_VERSION = 2;

    private final BandTokens tokens;
    private final VanillaPistonMoveRule pistonMoves;
    private final List<Rule> rules;
    private final Set<Family> required;

    private VanillaRuleRegistry(BandTokens tokens, VanillaPistonMoveRule pistonMoves, List<Rule> rules,
                                Set<Family> required) {
        this.tokens = tokens;
        this.pistonMoves = pistonMoves;
        this.rules = List.copyOf(rules);
        this.required = Set.copyOf(required);
    }

    /** The vanilla rule set with its own token codec. */
    public static VanillaRuleRegistry vanilla() {
        return vanilla(new BandTokens());
    }

    /** The vanilla rule set over a caller's token codec, so a capture and its rules share one instance. */
    public static VanillaRuleRegistry vanilla(BandTokens tokens) {
        Objects.requireNonNull(tokens);
        VanillaObserverRule.StateResolver resolver = tokens::resolve;
        return new VanillaRuleRegistry(tokens, new VanillaPistonMoveRule(resolver), List.of(
                new VanillaDirectedSignalRule(resolver, true),
                new VanillaConductorRule(resolver),
                new VanillaDustRule(),
                new VanillaRepeaterComparatorRule(resolver),
                new VanillaObserverRule(resolver),
                new VanillaObserverRearNotificationRule(resolver),
                new VanillaNeighborNotificationRule(resolver),
                new VanillaQuasiConnectivityRule(resolver)), vanillaFamilies());
    }

    /** The one token codec this set writes and reads. */
    public BandTokens tokens() {
        return tokens;
    }

    /** The piston move rule, supplied as the bound {@code PISTONS_MOVING_BLOCKS} family. */
    public VanillaPistonMoveRule pistonMoves() {
        return pistonMoves;
    }

    /** The band-summary rules, in table order. */
    public List<Rule> rules() {
        return rules;
    }

    /** The families this set needs: every family except the one a mod must supply. */
    public Set<Family> required() {
        return required;
    }

    /** The identity a summary of this rule set carries. */
    public Identity identity(String gameVersion, String modSetIdentity) {
        return new Identity(gameVersion, modSetIdentity, RULE_VERSION);
    }

    /**
     * The registry for one identity. The identity must name this source's own rule version: a summary
     * evaluated under another version's rules would compare equal to rules that did not produce it.
     */
    public DependencyRuleRegistry registry(Identity identity) {
        Objects.requireNonNull(identity);
        if (identity.ruleVersion() != RULE_VERSION) {
            throw new IllegalArgumentException("Rule identity is not this rule source's version");
        }
        return new DependencyRuleRegistry(identity, Reach.BOUNDED, required,
                Set.of(Family.PISTONS_MOVING_BLOCKS), rules, List.of(pistonMoves::dependencies));
    }

    public DependencyRuleRegistry registry(String gameVersion, String modSetIdentity) {
        return registry(identity(gameVersion, modSetIdentity));
    }
}
