package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BandChangeTriggerTest {
    private static final Chunk CHUNK = new Chunk(-2, -2);
    private static final int ORIGIN_X = -32;
    private static final int ORIGIN_Z = -32;
    private static final Boundary WEST = new Boundary(new Chunk(-3, -2), CHUNK);
    private static final Boundary EAST = new Boundary(CHUNK, new Chunk(-1, -2));
    private static final Boundary NORTH = new Boundary(new Chunk(-2, -3), CHUNK);
    private static final Boundary SOUTH = new Boundary(CHUNK, new Chunk(-2, -1));

    @Test
    void marksNothingForACellInTheInterior() {
        assertEquals(List.of(), BandChangeTrigger.touched(CHUNK, cell(8, 8)));
    }

    @Test
    void marksTheBoundaryWhoseBandHoldsTheFirstTwoColumns() {
        assertEquals(List.of(WEST), BandChangeTrigger.touched(CHUNK, cell(0, 8)));
        assertEquals(List.of(WEST), BandChangeTrigger.touched(CHUNK, cell(1, 8)));
    }

    @Test
    void marksTheBoundaryWhoseBandHoldsTheLastTwoColumns() {
        assertEquals(List.of(EAST), BandChangeTrigger.touched(CHUNK, cell(14, 8)));
        assertEquals(List.of(EAST), BandChangeTrigger.touched(CHUNK, cell(15, 8)));
    }

    @Test
    void marksBothBoundariesOfACornerCell() {
        assertEquals(List.of(WEST, NORTH), BandChangeTrigger.touched(CHUNK, cell(0, 0)));
        assertEquals(List.of(EAST, SOUTH), BandChangeTrigger.touched(CHUNK, cell(15, 15)));
    }

    @Test
    void ignoresTheVerticalPositionOfTheCell() {
        assertEquals(List.of(EAST), BandChangeTrigger.touched(CHUNK, new Position(ORIGIN_X + 15, -64, ORIGIN_Z + 8)));
        assertEquals(List.of(EAST), BandChangeTrigger.touched(CHUNK, new Position(ORIGIN_X + 15, 319, ORIGIN_Z + 8)));
    }

    private static Position cell(int localX, int localZ) {
        return new Position(ORIGIN_X + localX, 3, ORIGIN_Z + localZ);
    }
}
