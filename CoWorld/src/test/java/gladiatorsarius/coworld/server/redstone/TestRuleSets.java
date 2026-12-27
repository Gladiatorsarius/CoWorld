package gladiatorsarius.coworld.server.redstone;

import java.util.ArrayList;
import java.util.List;

import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/**
 * Test registries for callers that need a resolved boundary but are not testing the rule set itself.
 * The stub rule stands in for one family; the other families the mod set needs publish nothing.
 */
public final class TestRuleSets {
    public static DependencyRuleRegistry complete(Identity identity, Rule rule) {
        var rules = new ArrayList<Rule>();
        rules.add(named(Family.SIGNAL, rule));
        for (var family : vanillaFamilies()) {
            if (family != Family.SIGNAL) rules.add(named(family, bands -> List.of()));
        }
        return new DependencyRuleRegistry(identity, Reach.BOUNDED, vanillaFamilies(), rules);
    }

    /** The same rule under a family it names, so the registry can count it. */
    public static Rule named(Family family, Rule rule) {
        return new Rule() {
            @Override
            public List<Dependency> dependencies(BorderBandIndex.Bands bands) {
                return rule.dependencies(bands);
            }

            @Override
            public Family family() {
                return family;
            }
        };
    }

    private TestRuleSets() {}
}
