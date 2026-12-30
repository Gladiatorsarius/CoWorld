package gladiatorsarius.coworld.server.redstone;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Set;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The reactor list is what decides whether a conductor's weak power reaches a receiver across a seam, so a vanilla
 * block missing from it is a dependency that would be cut. This walks every registered vanilla block and fails if one
 * overrides a redstone read hook without being a reactor, so the list cannot fall behind the bundle.
 *
 * <p>The check is by class hook, not by block name: a block whose class declares no neighbour-changed handler, no
 * signal getter and no direct-signal getter has no path through which redstone can reach it, whatever it is called. A
 * shape update is deliberately not a hook here - sand falling or water flowing is a reaction to a block change, which
 * the notification family owns, and not a read of power.
 */
class RedstoneReactorListTest {
    /** The read paths a block can override to take a signal. Emitting a signal is not one of them. */
    private static final Set<String> READ_HOOKS = Set.of(
        "handleNeighborChanged", "neighborChanged", "getSignal", "getDirectSignal", "getDirectSignalTo");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyVanillaBlockIsAReactorOrHasNoReadHook() {
        var missing = new ArrayList<String>();
        for (var block : BuiltInRegistries.BLOCK) {
            var key = BuiltInRegistries.BLOCK.getResourceKey(block).orElse(null);
            if (key == null || !"minecraft".equals(key.identifier().getNamespace())) continue;
            if (BandSteps.readsSignal(block.defaultBlockState())) continue;
            if (declaresAReadHook(block.getClass())) {
                missing.add(key.identifier() + " (" + block.getClass().getSimpleName() + ")");
            }
        }

        assertTrue(missing.isEmpty(), "these vanilla blocks override a redstone read hook but are not on the reactor"
            + " list, so a conductor edge into them would be cut: " + missing);
    }

    @Test
    void theHookCheckFindsKnownReaders() {
        // The control for the test above: a check that found nothing anywhere would pass it for the wrong reason.
        assertTrue(declaresAReadHook(Blocks.REPEATER.getClass()), "a repeater reads the input at its rear");
        assertTrue(declaresAReadHook(Blocks.OAK_DOOR.getClass()), "a door opens on a signal");
    }

    @Test
    void theListDecidesWhatReads() {
        assertTrue(BandSteps.readsSignal(Blocks.REDSTONE_LAMP.defaultBlockState()), "a lamp reads a signal");
        assertTrue(BandSteps.readsSignal(Blocks.RAIL.defaultBlockState()), "a rail switches its junction on a signal");
        assertFalse(BandSteps.readsSignal(Blocks.STONE.defaultBlockState()), "stone reads nothing");
        assertFalse(BandSteps.readsSignal(Blocks.SAND.defaultBlockState()), "sand falls, but it reads no signal");
        assertFalse(BandSteps.readsSignal(Blocks.WATER.defaultBlockState()), "water flows, but it reads no signal");
    }

    /** Whether this class or a superclass below {@link BlockBehaviour} declares one of the read hooks. */
    private static boolean declaresAReadHook(Class<?> blockClass) {
        for (var type = blockClass; type != null && type != BlockBehaviour.class; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) {
                if (READ_HOOKS.contains(method.getName())) return true;
            }
        }
        return false;
    }
}
