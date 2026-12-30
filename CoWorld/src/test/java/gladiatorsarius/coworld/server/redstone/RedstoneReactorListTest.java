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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

/**
 * The reactor list is what decides whether a conductor's weak power reaches a receiver across a seam, so a vanilla
 * block missing from it is a dependency that would be cut. This walks every registered vanilla block and fails if one
 * reads a signal without being a reactor, so the list cannot fall behind the bundle.
 *
 * <p>The bundle gives a block one dispatch for both a power read and a shape reaction: a lamp reads the face it
 * touches and water flows, and both arrive through {@code neighborChanged}. So the hooks only nominate a candidate,
 * and what decides is whether the class's own bytes name one of the bundle's signal readers: a lamp names one, water
 * names none, which is the "verified non-reading" half of the rule. A read a block entity makes is neither, and the
 * list carries those by hand.
 *
 * <p>A shape update is deliberately not a read here: sand falling or water flowing is a reaction to a block change,
 * which the notification family owns, and not a read of power.
 *
 * <p>Every failure is one named case rather than one long assertion message, because the name of the failing case is
 * what a build log shows: a missing block names itself, and a reader the scan cannot see names the methods its class
 * actually declares.
 */
class RedstoneReactorListTest {
    /** The bundle's signal readers, which a read made inside any method names in its class's constant pool. */
    private static final Set<String> READ_CALLS = Set.of(
        "hasNeighborSignal", "getNeighborSignal", "hasSignal", "getSignal", "getDirectSignal", "getDirectSignalTo",
        "getControlInputSignal", "getAlternateSignal", "getInputSignal");

    /**
     * Blocks whose whole job is to read a signal, which is what the scan has to see to be worth anything. A rail is
     * not here: its junction switches on a neighbour signal, but this bundle gives it no neighbour-signal call for the
     * scan to see, so it is on the list from the wiki and from a lead who confirmed the behaviour, not from the scan.
     */
    private static final Map<String, Block> KNOWN_READERS = new LinkedHashMap<>();

    static {
        KNOWN_READERS.put("repeater", Blocks.REPEATER);
        KNOWN_READERS.put("comparator", Blocks.COMPARATOR);
        KNOWN_READERS.put("redstone-lamp", Blocks.REDSTONE_LAMP);
        KNOWN_READERS.put("oak-door", Blocks.OAK_DOOR);
        KNOWN_READERS.put("oak-trapdoor", Blocks.OAK_TRAPDOOR);
        KNOWN_READERS.put("oak-fence-gate", Blocks.OAK_FENCE_GATE);
        KNOWN_READERS.put("hopper", Blocks.HOPPER);
        KNOWN_READERS.put("piston", Blocks.PISTON);
        KNOWN_READERS.put("observer", Blocks.OBSERVER);
        KNOWN_READERS.put("tnt", Blocks.TNT);
        KNOWN_READERS.put("redstone-wire", Blocks.REDSTONE_WIRE);
    }

    /** One entry per class already scanned, so the registry walk reads each class's bytes once. */
    private static final Map<Class<?>, Boolean> READS_A_SIGNAL = new HashMap<>();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /**
     * One failing case per vanilla reader that is not on the list, named after the block, so a red build names every
     * block to add instead of burying them in one message.
     */
    @TestFactory
    Stream<DynamicTest> everyVanillaReaderIsOnTheReactorList() {
        var missing = new ArrayList<String>();
        for (var block : BuiltInRegistries.BLOCK) {
            var key = BuiltInRegistries.BLOCK.getResourceKey(block).orElse(null);
            if (key == null || !"minecraft".equals(key.identifier().getNamespace())) continue;
            if (BandSteps.readsSignal(block.defaultBlockState())) continue;
            if (namesASignalReader(block.getClass())) {
                missing.add("missing " + key.identifier() + " (" + block.getClass().getName() + ")");
            }
        }
        if (missing.isEmpty()) {
            return Stream.of(DynamicTest.dynamicTest("every vanilla reader is on the reactor list", () -> { }));
        }
        return missing.stream().map(name -> DynamicTest.dynamicTest(name, () -> {
            throw new AssertionError(name + " reads a redstone signal but is not on the reactor list, so a conductor"
                + " edge into it would be cut");
        }));
    }

    /**
     * The control for the walk above: a check that saw no hook anywhere would pass it for the wrong reason. Each case
     * names the methods the class actually declares, so a hook this bundle does not give reads as itself.
     */
    @TestFactory
    Stream<DynamicTest> theScanSeesEveryKnownReader() {
        return KNOWN_READERS.entrySet().stream().map(entry -> {
            var type = entry.getValue().getClass();
            // The case name carries the names that look like a read, so a reader this scan misses names the method
            // the bundle gives it instead of failing anonymously.
            var suspects = signalNames(type);
            return DynamicTest.dynamicTest("scan sees " + entry.getKey() + " suspects=" + suspects,
                () -> assertTrue(namesASignalReader(type),
                    entry.getKey() + " reads a signal, so its class bytes have to name one of " + READ_CALLS
                        + " or a getter it declares: " + suspects));
        });
    }

    /** The names in this class's pool that look like a redstone read or write, for a failure to name. */
    private static List<String> signalNames(Class<?> type) {
        var found = new ArrayList<String>();
        for (var name : constantPoolStrings(type)) {
            var lower = name.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("ignal") || lower.contains("eighbor")) found.add(name);
        }
        found.sort(String::compareTo);
        return found;
    }

    /** The control for the byte scan: it has to find a read the walk cannot see, and find none in plain stone. */
    @TestFactory
    Stream<DynamicTest> theScanSeesAReadAndStoneHasNone() {
        return Stream.of(
            DynamicTest.dynamicTest("scan finds a read in the redstone wire", () -> assertTrue(
                callsASignalReader(Blocks.REDSTONE_WIRE.getClass()),
                "a wire reads its neighbours, so its class bytes have to name a reader: "
                    + constantPoolStrings(Blocks.REDSTONE_WIRE.getClass()))),
            DynamicTest.dynamicTest("scan finds no read in stone", () -> assertFalse(
                callsASignalReader(Blocks.STONE.getClass()),
                "stone's bytes name no signal reader: " + constantPoolStrings(Blocks.STONE.getClass()))));
    }

    /**
     * One failing case per listed class that no registered block uses, named with the class. A dead entry decides
     * nothing, and it is how a list can look complete while covering the wrong class.
     */
    @TestFactory
    Stream<DynamicTest> everyListedClassIsAClassTheRegistryUses() {
        var used = new HashSet<Class<?>>();
        for (var block : BuiltInRegistries.BLOCK) {
            for (Class<?> type = block.getClass(); type != null && type != BlockBehaviour.class;
                 type = type.getSuperclass()) {
                used.add(type);
            }
        }
        return BandSteps.reactors().stream().map(type -> DynamicTest.dynamicTest(
            "listed " + type.getName() + " used=" + used.contains(type),
            () -> assertTrue(used.contains(type),
                type.getName() + " is on the reactor list but no registered block's class is or extends it")));
    }

    @Test
    void theListDecidesWhatReads() {
        assertTrue(BandSteps.readsSignal(Blocks.REDSTONE_LAMP.defaultBlockState()), "a lamp reads a signal");
        assertTrue(BandSteps.readsSignal(Blocks.RAIL.defaultBlockState()), "a rail switches its junction on a signal");
        assertFalse(BandSteps.readsSignal(Blocks.STONE.defaultBlockState()), "stone reads nothing");
        assertFalse(BandSteps.readsSignal(Blocks.SAND.defaultBlockState()), "sand falls, but it reads no signal");
        assertFalse(BandSteps.readsSignal(Blocks.WATER.defaultBlockState()), "water flows, but it reads no signal");
    }

    /**
     * Whether this class or a superclass below {@link BlockBehaviour} names a signal reader in its own bytes, which is
     * a call to one or a getter it declares: declaring a getter is emitting, and a component that emits a signal is a
     * component a conductor's edge into is not wasted on.
     */
    private static boolean namesASignalReader(Class<?> blockClass) {
        var cached = READS_A_SIGNAL.get(blockClass);
        if (cached != null) return cached;
        boolean reads = false;
        for (var type = blockClass; type != null && type != BlockBehaviour.class; type = type.getSuperclass()) {
            if (callsASignalReader(type)) {
                reads = true;
                break;
            }
        }
        READS_A_SIGNAL.put(blockClass, reads);
        return reads;
    }

    /** The method names this class and its superclasses below {@link BlockBehaviour} declare, sorted for a log. */
    private static List<String> declaredNames(Class<?> blockClass) {
        var names = new HashSet<String>();
        for (var type = blockClass; type != null && type != BlockBehaviour.class; type = type.getSuperclass()) {
            for (var method : type.getDeclaredMethods()) names.add(method.getName());
        }
        var sorted = new ArrayList<>(names);
        sorted.sort(String::compareTo);
        return sorted;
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
