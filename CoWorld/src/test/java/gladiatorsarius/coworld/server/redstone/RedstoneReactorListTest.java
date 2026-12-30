package gladiatorsarius.coworld.server.redstone;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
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
 * reads a signal without being a reactor, so the list cannot fall behind the bundle.
 *
 * <p>It checks the bundle two ways, because a read can be declared or made. The class hooks are the declared path: a
 * block that overrides no neighbour-changed handler and no signal getter declares no read. A read inside a tick, an
 * on-place or a use handler is not a hook, so the second check reads each block class's own class bytes and looks for
 * a call to one of the bundle's signal readers. A read a block entity makes is neither, and the list carries those by
 * hand.
 *
 * <p>A shape update is deliberately not a read here: sand falling or water flowing is a reaction to a block change,
 * which the notification family owns, and not a read of power.
 */
class RedstoneReactorListTest {
    /**
     * The read paths a block can override. The signal getters are here because a mechanism that reads the face it
     * touches answers through one, and the walk cannot tell that apart from a component that only emits; a component
     * that emits therefore lands on the list too, which widens the edge set and never narrows it.
     */
    private static final Set<String> READ_HOOKS = Set.of(
        "handleNeighborChanged", "neighborChanged", "getSignal", "getDirectSignal", "getDirectSignalTo");

    /** The bundle's signal readers, which a read made inside any method names in its class's constant pool. */
    private static final Set<String> READ_CALLS = Set.of(
        "hasNeighborSignal", "getBestNeighborSignal", "getSignal", "getDirectSignal", "getDirectSignalTo");

    /** One entry per class already scanned, so the registry walk reads each class's bytes once. */
    private static final Map<Class<?>, Boolean> READS_A_SIGNAL = new HashMap<>();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyVanillaBlockIsAReactorOrReadsNothing() {
        var missing = new ArrayList<String>();
        for (var block : BuiltInRegistries.BLOCK) {
            var key = BuiltInRegistries.BLOCK.getResourceKey(block).orElse(null);
            if (key == null || !"minecraft".equals(key.identifier().getNamespace())) continue;
            if (BandSteps.readsSignal(block.defaultBlockState())) continue;
            if (readsASignal(block.getClass())) {
                missing.add(key.identifier() + " (" + block.getClass().getSimpleName() + ")");
            }
        }

        assertTrue(missing.isEmpty(), "these vanilla blocks read a redstone signal but are not on the reactor list,"
            + " so a conductor edge into them would be cut: " + missing);
    }

    @Test
    void theChecksFindKnownReaders() {
        // The control for the test above: a check that found nothing anywhere would pass it for the wrong reason.
        assertTrue(declaresAReadHook(Blocks.REPEATER.getClass()), "a repeater reads the input at its rear");
        assertTrue(declaresAReadHook(Blocks.OAK_DOOR.getClass()), "a door opens on a signal");
        assertTrue(callsASignalReader(Blocks.TNT.getClass()), "TNT reads a neighbour signal where it is placed");
        assertFalse(callsASignalReader(Blocks.STONE.getClass()), "stone's bytes name no signal reader");
    }

    @Test
    void theListDecidesWhatReads() {
        assertTrue(BandSteps.readsSignal(Blocks.REDSTONE_LAMP.defaultBlockState()), "a lamp reads a signal");
        assertTrue(BandSteps.readsSignal(Blocks.RAIL.defaultBlockState()), "a rail switches its junction on a signal");
        assertFalse(BandSteps.readsSignal(Blocks.STONE.defaultBlockState()), "stone reads nothing");
        assertFalse(BandSteps.readsSignal(Blocks.SAND.defaultBlockState()), "sand falls, but it reads no signal");
        assertFalse(BandSteps.readsSignal(Blocks.WATER.defaultBlockState()), "water flows, but it reads no signal");
    }

    /** Whether this class or a superclass below {@link BlockBehaviour} declares or makes a read. */
    private static boolean readsASignal(Class<?> blockClass) {
        var cached = READS_A_SIGNAL.get(blockClass);
        if (cached != null) return cached;
        boolean reads = false;
        for (var type = blockClass; type != null && type != BlockBehaviour.class; type = type.getSuperclass()) {
            if (declaresAReadHook(type) || callsASignalReader(type)) {
                reads = true;
                break;
            }
        }
        READS_A_SIGNAL.put(blockClass, reads);
        return reads;
    }

    /** Whether this class itself declares one of the read hooks. */
    private static boolean declaresAReadHook(Class<?> type) {
        for (var method : type.getDeclaredMethods()) {
            if (READ_HOOKS.contains(method.getName())) return true;
        }
        return false;
    }

    /** Whether this class's own bytes name one of the bundle's signal readers, wherever the read is made. */
    private static boolean callsASignalReader(Class<?> type) {
        return constantPoolStrings(type).stream().anyMatch(READ_CALLS::contains);
    }

    /**
     * The UTF-8 entries of a class's constant pool: every class name, member name and descriptor the class refers to.
     * A call to a signal reader appears here, which a reflection walk over declared methods cannot see.
     */
    private static Set<String> constantPoolStrings(Class<?> type) {
        var path = "/" + type.getName().replace('.', '/') + ".class";
        byte[] bytes;
        try (var in = type.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("the bundle's class bytes are not reachable at " + path
                    + ", so the read-call scan cannot run");
            }
            bytes = in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        var data = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
        if (data.getInt() != 0xCAFEBABE) throw new IllegalStateException("not a class file: " + path);
        data.getShort(); // minor version
        data.getShort(); // major version
        int count = data.getShort() & 0xFFFF;
        var strings = new HashSet<String>();
        for (int i = 1; i < count; i++) {
            switch (data.get() & 0xFF) {
                case 1 -> {
                    byte[] utf = new byte[data.getShort() & 0xFFFF];
                    data.get(utf);
                    strings.add(new String(utf, StandardCharsets.UTF_8));
                }
                case 7, 8, 16, 19, 20 -> data.getShort(); // name, string, method type, module, package
                case 15 -> { // method handle: reference kind, then a pool index
                    data.get();
                    data.getShort();
                }
                case 3, 4, 9, 10, 11, 12, 17, 18 -> data.getInt(); // int, float, the member references, dynamic
                case 5, 6 -> { // long, double take two pool slots
                    data.getLong();
                    i++;
                }
                default -> throw new IllegalStateException("unknown constant pool tag in " + path);
            }
        }
        return strings;
    }
}
