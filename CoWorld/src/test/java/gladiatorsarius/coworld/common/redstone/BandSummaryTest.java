package gladiatorsarius.coworld.common.redstone;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BandSummaryTest {
    private static final int MIN_Y = -64;
    private static final int MAX_Y = -32;

    private static BandSummary band(List<String> palette, int[] indices) {
        return new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7,
                "26.3", "4f9c", 1, MIN_Y, MAX_Y, true, palette, indices,
                List.of(new BandSummary.Fact(BandSummary.Query.SIGNAL, BandSummary.Face.EAST,
                        -17, -48, -24, -18, -48, -24, BandSummary.AnswerKind.LEVEL, 15)),
                List.of(new BandSummary.Shape(-17, -48, -24, "minecraft:shulker_box", "box")),
                List.of(new BandSummary.Proposed(-17, -48, -24, "minecraft:redstone_wire[power=3]", null, List.of())));
    }

    private static int[] empty() {
        return new int[BandSummary.cells(MIN_Y, MAX_Y)];
    }

    @Test
    void roundTripsThroughItsBytes() {
        var indices = empty();
        indices[0] = 1;
        indices[indices.length - 1] = 2;
        var band = band(List.of("minecraft:air", "minecraft:redstone_wire[power=0]", "minecraft:stone"), indices);

        var decoded = BandSummary.fromBytes(band.toBytes());

        assertEquals(band.dimension(), decoded.dimension());
        assertArrayEquals(band.indices(), decoded.indices());
        assertEquals(band.palette(), decoded.palette());
        assertEquals(band.facts(), decoded.facts());
        assertEquals(band.shapes(), decoded.shapes());
        assertEquals(band.proposed(), decoded.proposed());
        assertTrue(decoded.factsCaptured());
        assertEquals(band.toBytes().length, decoded.toBytes().length);
    }

    @Test
    void keepsTheBandsOwnCellOrderForBothAxes() {
        var xBand = band(List.of("minecraft:air"), empty());
        var zBand = new BandSummary("test:world", -2, -2, -2, -1, -2, -2, 3, 7, "26.3", "4f9c", 1,
                MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(), List.of(), List.of(), List.of());

        assertArrayEquals(new int[]{-18, MIN_Y, -32}, xBand.cellPosition(0));
        assertArrayEquals(new int[]{-17, MIN_Y, -32}, xBand.cellPosition(1));
        assertArrayEquals(new int[]{-18, MIN_Y, -31}, xBand.cellPosition(2));
        assertArrayEquals(new int[]{-32, MIN_Y, -18}, zBand.cellPosition(0));
        assertArrayEquals(new int[]{-31, MIN_Y, -18}, zBand.cellPosition(1));
        assertArrayEquals(new int[]{-32, MIN_Y, -17}, zBand.cellPosition(16));
    }

    @Test
    void refusesATrailingByte() {
        var bytes = band(List.of("minecraft:air"), empty()).toBytes();
        var extended = Arrays.copyOf(bytes, bytes.length + 1);

        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(extended));
    }

    @Test
    void refusesAnIndexOutsideItsPalette() {
        var indices = empty();
        indices[0] = 1;

        assertThrows(IllegalArgumentException.class,
                () -> band(List.of("minecraft:air"), indices));
    }

    @Test
    void refusesACellCountThatDoesNotMatchTheHeight() {
        assertThrows(IllegalArgumentException.class,
                () -> band(List.of("minecraft:air"), new int[16]));
    }

    @Test
    void refusesAFactOutsideTheBandColumns() {
        var facts = List.of(new BandSummary.Fact(BandSummary.Query.CONDUCTOR, null,
                -20, -48, -24, -20, -48, -24, BandSummary.AnswerKind.FLAG, 1));

        assertThrows(IllegalArgumentException.class, () -> new BandSummary("test:world", -2, -2, -1, -2, -2, -2,
                3, 7, "26.3", "4f9c", 1, MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(), facts, List.of(),
                List.of()));
    }

    @Test
    void refusesADuplicatePaletteToken() {
        assertThrows(IllegalArgumentException.class,
                () -> band(List.of("minecraft:air", "minecraft:air"), empty()));
    }

    @Test
    void refusesAPayloadOverItsByteBound() {
        var tokens = new ArrayList<String>();
        for (int i = 0; i < BandSummary.MAX_PALETTE_TOKENS; i++) {
            tokens.add("minecraft:block_" + i + "[a=b,c=d,e=f]" + "x".repeat(80));
        }
        var indices = empty();
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i % tokens.size();
        }
        var wide = band(tokens, indices);

        assertThrows(IllegalArgumentException.class, wide::toBytes);
    }

    @Test
    void refusesAnUnsupportedFormatVersion() {
        var bytes = band(List.of("minecraft:air"), empty()).toBytes();
        bytes[0] = 9;

        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(bytes));
    }
}
