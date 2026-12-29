package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A plain border has to resolve: ordinary terrain is the case every server has, and a boundary the rules refuse on
 * stone, dirt, grass and air leaves every component in the world unresolved. The chain hit exactly that - claim
 * rounds over 625 tracked chunks with not one component resolved - so this pins the plain case against the
 * production rule set and the production fact plan, not a test rule set.
 */
class PlainBorderResolutionTest {
    private static final Chunk A = new Chunk(0, 0);
    private static final Chunk B = new Chunk(1, 0);
    private static final Boundary EAST = new Boundary(A, B);
    private static final Revision REV = new Revision(0, 1);
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 320;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aPlainBorderResolves() {
        var terrain = column("minecraft:stone");
        terrain.put("minecraft:dirt", "61..63");
        terrain.put("minecraft:grass_block", "64");

        assertEquals(Status.RESOLVED, evaluate(terrain),
            "stone, dirt, grass and air across a border is the everyday case and it must resolve");
    }

    @Test
    void aPlainBorderWithNoGroundAtAllResolves() {
        assertEquals(Status.RESOLVED, evaluate(column("minecraft:air")),
            "two open-air columns across a border have nothing to connect and must resolve");
    }

    /** y -> token bands, e.g. "minecraft:stone" from -64 up, then overrides. */
    private static Map<String, String> column(String base) {
        var map = new LinkedHashMap<String, String>();
        map.put(base, "-64..64");
        return map;
    }

    private static Status evaluate(Map<String, String> spec) {
        var states = new HashMap<Position, String>();
        for (int x = 14; x <= 17; x++) {
            for (int z = 0; z <= 15; z++) {
                for (int y = MIN_Y; y <= 64; y++) {
                    var token = tokenAt(spec, y);
                    if (token != null) {
                        states.put(new Position(x, y, z), token);
                    }
                }
            }
        }
        var identity = VanillaRuleRegistry.vanilla().registry("26.3", "plain").identity();
        var facts = VanillaBandFacts.planFacts(states, MIN_Y, PlainBorderResolutionTest::resolve);
        var answers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
        var getter = new MapGetter(states);
        for (var planned : facts) {
            answers.put(planned.fact(), VanillaBandFacts.read(getter, planned.fact()));
        }
        var index = new BorderBandIndex("minecraft:overworld", MIN_Y, MAX_Y,
            VanillaRuleRegistry.vanilla().registry("26.3", "plain"));
        return index.evaluate(EAST, REV, REV, summary(EAST, A, states, answers, identity),
            summary(EAST, B, states, answers, identity)).status();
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

    private static String tokenAt(Map<String, String> spec, int y) {
        for (var entry : spec.entrySet()) {
            var range = entry.getValue().split("\\.\\.");
            int from = Integer.parseInt(range[0]);
            int to = Integer.parseInt(range[1]);
            if (y >= from && y <= to) return entry.getKey();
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
            var state = token == null ? null : resolve(token);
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
