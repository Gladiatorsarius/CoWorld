package gladiatorsarius.coworld.server.redstone;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DependencyRuleRegistryTest {
    private static final Identity ID = new Identity("test-game", "test-mods", 1);

    @Test
    void derivesPartialCoverageWhenARequiredFamilyHasNoRule() {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, vanillaFamilies(), List.of(named(Family.SIGNAL)));

        assertEquals(Coverage.PARTIAL, registry.coverage());
    }

    @Test
    void reportsTheMissingFamiliesInTableOrder() {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, vanillaFamilies(), List.of(named(Family.SIGNAL)));

        assertEquals(List.of(Family.CONDUCTORS, Family.DUST, Family.REPEATERS_COMPARATORS,
                Family.UPDATES_OBSERVERS, Family.QUASI_CONNECTIVITY, Family.PISTONS_MOVING_BLOCKS),
                List.copyOf(registry.missingFamilies()));
    }

    @Test
    void derivesCompleteCoverageWhenEveryRequiredFamilyIsSupplied() {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, vanillaFamilies(), vanillaRules());

        assertEquals(Coverage.COMPLETE, registry.coverage());
    }

    @Test
    void doesNotRequireTheModsFamilyForAVanillaSet() {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, vanillaFamilies(), vanillaRules());

        assertEquals(Set.of(), registry.missingFamilies());
    }

    @Test
    void requiresTheModsFamilyOnceTheModSetNeedsIt() {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, modFamilies(), vanillaRules());

        assertEquals(Set.of(Family.MODS_NONLOCAL), registry.missingFamilies());
    }

    @Test
    void countsAFamilyBoundToAnOperationAsSupplied() {
        var required = Set.of(Family.PISTONS_MOVING_BLOCKS);
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, required, required, List.of());

        assertEquals(Coverage.COMPLETE, registry.coverage());
    }

    @Test
    void keepsARuleThatNamesNoFamilyFromCompletingTheRegistry() {
        var registry = new DependencyRuleRegistry(ID, Reach.BOUNDED, vanillaFamilies(), List.of(bands -> List.of()));

        assertEquals(Coverage.PARTIAL, registry.coverage());
    }

    @Test
    void derivesUnboundedCoverageFromTheAdapterReach() {
        var registry = new DependencyRuleRegistry(ID, Reach.UNBOUNDED, vanillaFamilies(), vanillaRules());

        assertEquals(Coverage.UNBOUNDED, registry.coverage());
    }

    private static Rule named(Family family) {
        return TestRuleSets.named(family, bands -> List.of());
    }

    private static List<Rule> vanillaRules() {
        var rules = new ArrayList<Rule>();
        for (var family : vanillaFamilies()) rules.add(named(family));
        return rules;
    }
}
