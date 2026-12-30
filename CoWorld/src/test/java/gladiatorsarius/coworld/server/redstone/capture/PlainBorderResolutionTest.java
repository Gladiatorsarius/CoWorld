package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.redstone.BandTokens;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Detection;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import gladiatorsarius.coworld.server.redstone.BandFacts;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An ordinary border has to resolve. Plain terrain is the case every server has, and a boundary the rules
 * refuse on grass, dirt, stone, water or a gametest platform leaves every component in the world unresolved:
 * the chain hit exactly that, with claim rounds over 625 tracked chunks and not one component resolved.
 *
 * <p>These run the production rule set and the production fact plan over tokens the production codec writes,
 * so a state that the rules cannot resolve here is a state they cannot resolve on a server either.
 */
class PlainBorderResolutionTest {
    private static final Chunk A = new Chunk(0, 0);
    private static final Chunk B = new Chunk(1, 0);
    private static final Boundary EAST = new Boundary(A, B);
    private static final Revision REV = new Revision(0, 1);
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 320;
    private static final BandTokens TOKENS = new BandTokens();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aPlainBorderResolvesAndKeepsTheTwoChunksApart() {
        var terrain = column("minecraft:stone");
        terrain.put("minecraft:dirt", "61..63");
        terrain.put("minecraft:grass_block", "64");

        assertSeparate(terrain,
            "stone, dirt and grass across a border carry no dependency, so the two chunks are separate sets");
    }

    @Test
    void aPlainBorderWithNoGroundAtAllResolves() {
        var air = column("minecraft:air");

        assertSeparate(air, "two open-air columns across a border have nothing to connect");
    }

    @Test
    void aBorderUnderWaterResolvesAndKeepsTheTwoChunksApart() {
        var ocean = column("minecraft:stone");
        ocean.put("minecraft:water", "56..62");

        assertSeparate(ocean, "water reads no signal, so an ocean border carries no dependency either");
    }

    @Test
    void aBorderThroughSandAndLeavesResolvesAndKeepsTheTwoChunksApart() {
        var beach = column("minecraft:stone");
        beach.put("minecraft:sand", "60..62");
        beach.put("minecraft:oak_leaves", "70..73");

        assertSeparate(beach, "sand and leaves read no signal, so they are not a dependency across a seam");
    }

    @Test
    void aGametestPlatformBorderResolvesAndKeepsTheTwoChunksApart() {
        var platform = column("minecraft:stone");
        platform.put("minecraft:bedrock", "-64..-60");
        platform.put("minecraft:sandstone", "60..63");
        platform.put("minecraft:barrier", "70..71");

        assertSeparate(platform,
            "the gametest platform is bedrock, sandstone and a barrier layer, and the chain's own boundary "
                + "between (-906573,-248557) and (-906573,-248556) carried exactly those blocks");
    }

    @Test
    void aLampPoweredAcrossTheSeamStillJoinsTheTwoChunks() {
        // The positive control for the assertions above: a torch under a conductor whose weak power reaches a lamp
        // across the seam is a dependency, and it has to keep the two chunks in one set. The sides differ, because a
        // lamp is no conductor itself: the torch and the stone conductor stand in the first chunk and the lamp is the
        // receiver across the seam at the conductor's own height.
        var powered = column("minecraft:stone");
        powered.put("minecraft:redstone_torch", "63");
        var receiver = column("minecraft:stone");
        receiver.put("minecraft:redstone_lamp", "64");

        var detection = detect(powered, receiver);

        assertEquals(Status.RESOLVED, detection.status(), "a torch beside a lamp is a resolvable boundary");
        assertTrue(detection.connected(),
            "a lamp powered across the seam is a dependency, so the two chunks must stay one set");
    }

    /** The boundary resolves, and nothing joins the two chunks: they are separate sets a claim can offer. */
    private static void assertSeparate(Map<String, String> spec, String why) {
        var detection = detect(spec);

        assertEquals(Status.RESOLVED, detection.status(), why);
        assertFalse(detection.connected(), why);
    }

    /** y -> token bands, e.g. "minecraft:stone" from -64 up, then overrides written after it. */
    private static Map<String, String> column(String base) {
        var map = new LinkedHashMap<String, String>();
        map.put(base, "-64..80");
        return map;
    }

    private static Detection detect(Map<String, String> spec) {
        return detect(spec, spec);
    }

    /** One boundary whose first chunk holds {@code first} and whose second holds {@code second}, cell for cell. */
    private static Detection detect(Map<String, String> first, Map<String, String> second) {
        var states = new HashMap<Position, String>();
        for (int x = 14; x <= 17; x++) {
            var spec = x < 16 ? first : second;
            for (int z = 0; z <= 15; z++) {
                for (int y = MIN_Y; y <= 80; y++) {
                    var state = stateAt(spec, y);
                    if (state != null) {
                        states.put(new Position(x, y, z), TOKENS.apply(state));
                    }
                }
            }
        }
        var identity = VanillaRuleRegistry.vanilla().registry("26.3", "plain").identity();
        var facts = VanillaBandFacts.planFacts(states, MIN_Y, TOKENS::resolve);
        var answers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
        var getter = new MapGetter(states);
        for (var planned : facts) {
            answers.put(planned.fact(), VanillaBandFacts.read(getter, planned.fact()));
        }
        var index = new BorderBandIndex("minecraft:overworld", MIN_Y, MAX_Y,
            VanillaRuleRegistry.vanilla().registry("26.3", "plain"));
        return index.evaluate(EAST, REV, REV, summary(EAST, A, states, answers, identity),
            summary(EAST, B, states, answers, identity));
    }

    private static Summary summary(Boundary boundary, Chunk chunk, Map<Position, String> states,
                                   Map<BandFacts.Fact, BandFacts.Answer> answers,
                                   DependencyRuleRegistry.Identity identity) {
        var own = new HashMap<Position, String>();
        var ownAnswers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
        for (var entry : states.entrySet()) {
            if (owns(chunk, entry.getKey())) own.put(entry.getKey(), entry.getValue());
        }
        for (var entry : answers.entrySet()) {
            if (owns(chunk, entry.getKey().state())) ownAnswers.put(entry.getKey(), entry.getValue());
        }
        return new Summary("minecraft:overworld", boundary, chunk, REV, identity, MIN_Y, MAX_Y, own,
            new BandFacts(ownAnswers, Map.of(), Map.of(), !ownAnswers.isEmpty()));
    }

    private static boolean owns(Chunk chunk, Position position) {
        return (position.x() >> 4) == chunk.x() && (position.z() >> 4) == chunk.z();
    }

    private static BlockState stateAt(Map<String, String> spec, int y) {
        // Later entries override earlier ones, so the base column is written first and read last.
        var entries = new java.util.ArrayList<>(spec.entrySet());
        java.util.Collections.reverse(entries);
        for (var entry : entries) {
            var range = entry.getValue();
            int dots = range.indexOf("..");
            int from = Integer.parseInt(dots < 0 ? range : range.substring(0, dots));
            int to = Integer.parseInt(dots < 0 ? range : range.substring(dots + 2));
            if (y >= from && y <= to) return resolve(entry.getKey());
        }
        return null;
    }

    private static BlockState resolve(String token) {
        return switch (token) {
            case "minecraft:air" -> Blocks.AIR.defaultBlockState();
            case "minecraft:stone" -> Blocks.STONE.defaultBlockState();
            case "minecraft:dirt" -> Blocks.DIRT.defaultBlockState();
            case "minecraft:grass_block" -> Blocks.GRASS_BLOCK.defaultBlockState();
            case "minecraft:sand" -> Blocks.SAND.defaultBlockState();
            case "minecraft:water" -> Blocks.WATER.defaultBlockState();
            case "minecraft:oak_leaves" -> Blocks.OAK_LEAVES.defaultBlockState();
            case "minecraft:oak_log" -> Blocks.OAK_LOG.defaultBlockState();
            case "minecraft:short_grass" -> Blocks.SHORT_GRASS.defaultBlockState();
            case "minecraft:gravel" -> Blocks.GRAVEL.defaultBlockState();
            case "minecraft:chest" -> Blocks.CHEST.defaultBlockState();
            case "minecraft:snow" -> Blocks.SNOW.defaultBlockState();
            case "minecraft:barrier" -> Blocks.BARRIER.defaultBlockState();
            case "minecraft:bedrock" -> Blocks.BEDROCK.defaultBlockState();
            case "minecraft:sandstone" -> Blocks.SANDSTONE.defaultBlockState();
            case "minecraft:redstone_block" -> Blocks.REDSTONE_BLOCK.defaultBlockState();
            case "minecraft:redstone_wire" -> Blocks.REDSTONE_WIRE.defaultBlockState();
            case "minecraft:redstone_torch" -> Blocks.REDSTONE_TORCH.defaultBlockState();
            case "minecraft:redstone_lamp" -> Blocks.REDSTONE_LAMP.defaultBlockState();
            default -> null;
        };
    }

    private record MapGetter(Map<Position, String> states) implements BlockGetter {
        @Override
        public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            var token = states.get(new Position(pos.getX(), pos.getY(), pos.getZ()));
            var state = token == null ? null : TOKENS.resolve(token);
            return state == null ? Blocks.AIR.defaultBlockState() : state;
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return MAX_Y;
        }

        @Override
        public int getMinY() {
            return MIN_Y;
        }
    }
}
