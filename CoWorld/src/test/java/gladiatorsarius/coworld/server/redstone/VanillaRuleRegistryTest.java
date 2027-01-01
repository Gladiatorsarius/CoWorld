package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.redstone.BandTokens;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Coverage;
import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Family;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaRuleRegistryTest {
    private static final String GAME = "26.3";
    private static final String MODS = "4f9c";

    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void namesItsRulesAndTheFamiliesItNeeds() {
        var ruleSet = VanillaRuleRegistry.vanilla();

        assertTrue(ruleSet.rules().size() > 1, "the set carries the band-summary rules: " + ruleSet.rules());
        assertTrue(ruleSet.required().contains(Family.UPDATES_OBSERVERS),
            "the observer family is one this set needs: " + ruleSet.required());
    }

    @Test
    void bindsThePistonFamilyToItsOwnRule() {
        assertEquals(Family.PISTONS_MOVING_BLOCKS, VanillaRuleRegistry.vanilla().pistonMoves().family());
    }

    @Test
    void derivesCompleteCoverageForAVanillaModSet() {
        var registry = VanillaRuleRegistry.vanilla().registry(GAME, MODS);

        assertEquals(Coverage.COMPLETE, registry.coverage());
        assertTrue(registry.missingFamilies().isEmpty());
    }

    @Test
    void suppliesThePistonFamilyAsOneBoundToItsOperation() {
        var ruleSet = VanillaRuleRegistry.vanilla();

        assertTrue(ruleSet.registry(GAME, MODS).suppliedFamilies().contains(Family.PISTONS_MOVING_BLOCKS));
        assertTrue(ruleSet.rules().stream().noneMatch(rule -> rule.family() == Family.PISTONS_MOVING_BLOCKS));
    }

    @Test
    void stampsItsOwnRuleVersionAndTheGivenGameAndModSet() {
        var identity = VanillaRuleRegistry.vanilla().registry(GAME, MODS).identity();

        assertEquals(GAME, identity.gameVersion());
        assertEquals(MODS, identity.modSetIdentity());
        assertEquals(VanillaRuleRegistry.RULE_VERSION, identity.ruleVersion());
    }

    @Test
    void refusesAnIdentityFromAnotherRuleVersion() {
        var ruleSet = VanillaRuleRegistry.vanilla();
        var foreign = new DependencyRuleRegistry.Identity(GAME, MODS, VanillaRuleRegistry.RULE_VERSION + 1);

        assertThrows(IllegalArgumentException.class, () -> ruleSet.registry(foreign));
    }

    @Test
    void writesAndResolvesBandTokensThroughOneCodec() {
        var tokens = new BandTokens();
        var ruleSet = VanillaRuleRegistry.vanilla(tokens);
        var token = tokens.apply(Blocks.REPEATER.defaultBlockState());

        assertSame(tokens, ruleSet.tokens());
        assertEquals(Blocks.REPEATER.defaultBlockState(), tokens.resolve(token));
        assertNull(tokens.resolve("minecraft:not_a_block"));
    }
}
