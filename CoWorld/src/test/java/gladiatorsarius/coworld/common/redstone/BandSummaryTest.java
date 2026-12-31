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

    private static BandSummary withProposals(List<BandSummary.Proposal> proposals) {
        return new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7,
                "26.3", "4f9c", 1, MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(),
                List.of(), List.of(), List.of(), proposals);
    }

    private static List<BandSummary.Move> moves(int count) {
        var moves = new ArrayList<BandSummary.Move>(count);
        for (int i = 0; i < count; i++) {
            moves.add(new BandSummary.Move(-18, -48, -24, -18, -48, -25));
        }
        return moves;
    }

    private static List<BandSummary.Cell> cells(int count) {
        var cells = new ArrayList<BandSummary.Cell>(count);
        for (int i = 0; i < count; i++) {
            cells.add(new BandSummary.Cell(-17, -48, -25));
        }
        return cells;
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

    /**
     * A proposal is the layer a capture beside a piston carries: the base, the head one step from it, every move and
     * every destroyed cell. No test built one at all, so the whole layer was unmeasured: it could have been dropped
     * from the bytes and nothing would have failed.
     */
    @Test
    void roundTripsAProposalBesideItsBand() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(new BandSummary.Move(-18, -48, -24, -18, -48, -25)),
                List.of(new BandSummary.Cell(-17, -48, -25)));

        var decoded = BandSummary.fromBytes(withProposals(List.of(proposal)).toBytes());

        assertEquals(List.of(proposal), decoded.proposals());
    }

    @Test
    void acceptsAProposalWithEveryMoveItMayCarry() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                moves(BandSummary.MAX_PROPOSAL_MOVES), List.of());

        assertEquals(BandSummary.MAX_PROPOSAL_MOVES, withProposals(List.of(proposal)).proposals().get(0).moves().size());
    }

    @Test
    void refusesAProposalWithOneMoveTooMany() {
        assertThrows(IllegalArgumentException.class, () -> new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                moves(BandSummary.MAX_PROPOSAL_MOVES + 1), List.of()));
    }

    @Test
    void acceptsAProposalWithEveryDestroyedCellItMayCarry() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(), cells(BandSummary.MAX_PROPOSAL_DESTROYED));

        assertEquals(BandSummary.MAX_PROPOSAL_DESTROYED,
                withProposals(List.of(proposal)).proposals().get(0).destroyed().size());
    }

    @Test
    void refusesAProposalWithOneDestroyedCellTooMany() {
        assertThrows(IllegalArgumentException.class, () -> new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(), cells(BandSummary.MAX_PROPOSAL_DESTROYED + 1)));
    }

    /** A proposal row is one block step, which is what makes its cells a move rather than a second claim. */
    @Test
    void refusesAProposalHeadThatIsNotOneStepFromItsBase() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -16, -48, -24, List.of(), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalCellOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, MAX_Y, -24, -17, MAX_Y, -24, List.of(), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }
}
