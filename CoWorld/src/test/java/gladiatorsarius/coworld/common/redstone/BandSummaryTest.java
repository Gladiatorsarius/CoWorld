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


    /**
     * A summary of the boundary (-2,-2)-(-1,-2) with the fields the validation tests vary. Every test below
     * moves one field at a time off the value the others keep, so a refusal names the field it is about.
     */
    private static BandSummary summary(String dimension, String gameVersion, String modSetIdentity,
                                       long generation, long version, int minY, int maxY, int chunkX,
                                       List<String> palette, List<BandSummary.Fact> facts,
                                       List<BandSummary.Shape> shapes, List<BandSummary.Proposed> proposed,
                                       List<BandSummary.Proposal> proposals) {
        return new BandSummary(dimension, -2, -2, -1, -2, chunkX, -2, generation, version, gameVersion,
                modSetIdentity, 1, minY, maxY, true, palette, new int[BandSummary.cells(minY, maxY)],
                facts, shapes, proposed, proposals);
    }

    private static BandSummary plain(long generation, long version, int minY, int maxY, int chunkX,
                                     List<String> palette, List<BandSummary.Proposal> proposals) {
        return summary("test:world", "26.3", "4f9c", generation, version, minY, maxY, chunkX, palette,
                List.of(), List.of(), List.of(), proposals);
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

    @Test
    void acceptsADimensionAtItsCharBoundAndRefusesOneOver() {
        assertEquals("d".repeat(BandSummary.MAX_DIMENSION_CHARS),
                summary("d".repeat(BandSummary.MAX_DIMENSION_CHARS), "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2,
                        List.of("minecraft:air"), List.of(), List.of(), List.of(), List.of()).dimension());
        assertThrows(IllegalArgumentException.class,
                () -> summary("d".repeat(BandSummary.MAX_DIMENSION_CHARS + 1), "26.3", "4f9c", 3, 7,
                        MIN_Y, MAX_Y, -2, List.of("minecraft:air"), List.of(), List.of(), List.of(), List.of()));
    }

    @Test
    void acceptsAGameVersionAtItsCharBoundAndRefusesOneOver() {
        assertEquals("1".repeat(BandSummary.MAX_VERSION_CHARS),
                summary("test:world", "1".repeat(BandSummary.MAX_VERSION_CHARS), "4f9c", 3, 7, MIN_Y, MAX_Y,
                        -2, List.of("minecraft:air"), List.of(), List.of(), List.of(), List.of()).gameVersion());
        assertThrows(IllegalArgumentException.class,
                () -> summary("test:world", "1".repeat(BandSummary.MAX_VERSION_CHARS + 1), "4f9c", 3, 7,
                        MIN_Y, MAX_Y, -2, List.of("minecraft:air"), List.of(), List.of(), List.of(), List.of()));
    }

    @Test
    void acceptsAModSetIdentityAtItsCharBoundAndRefusesOneOver() {
        assertEquals("a".repeat(BandSummary.MAX_IDENTITY_CHARS),
                summary("test:world", "26.3", "a".repeat(BandSummary.MAX_IDENTITY_CHARS), 3, 7, MIN_Y, MAX_Y,
                        -2, List.of("minecraft:air"), List.of(), List.of(), List.of(), List.of()).modSetIdentity());
        assertThrows(IllegalArgumentException.class,
                () -> summary("test:world", "26.3", "a".repeat(BandSummary.MAX_IDENTITY_CHARS + 1), 3, 7,
                        MIN_Y, MAX_Y, -2, List.of("minecraft:air"), List.of(), List.of(), List.of(), List.of()));
    }

    /** Revision zero is the first one: a fresh band is not a negative one. */
    @Test
    void acceptsTheFirstRevisionOfABand() {
        var first = plain(0, 0, MIN_Y, MAX_Y, -2, List.of("minecraft:air"), List.of());

        assertEquals(0, first.generation());
        assertEquals(0, first.version());
    }

    @Test
    void refusesABandWhoseHeightEndsWhereItStarts() {
        assertThrows(IllegalArgumentException.class,
                () -> plain(3, 7, MIN_Y, MIN_Y, -2, List.of("minecraft:air"), List.of()));
    }

    @Test
    void acceptsABandOfTheFullBuildHeight() {
        var full = plain(3, 7, 0, 4096, -2, List.of("minecraft:air"), List.of());

        assertEquals(4096, full.maxYExclusive() - full.minY());
    }

    @Test
    void refusesABandOneLayerOverTheFullBuildHeight() {
        assertThrows(IllegalArgumentException.class,
                () -> plain(3, 7, 0, 4097, -2, List.of("minecraft:air"), List.of()));
    }

    /** The height a band carries is its own extent, whatever its two ends add up to. */
    @Test
    void acceptsABandWhoseEndsSitHighInTheWorld() {
        var high = plain(3, 7, 3000, 4000, -2, List.of("minecraft:air"), List.of());

        assertEquals(1000, high.maxYExclusive() - high.minY());
    }

    @Test
    void refusesABandWhoseChunkIsNotPartOfItsBoundary() {
        assertThrows(IllegalArgumentException.class,
                () -> plain(3, 7, MIN_Y, MAX_Y, 5, List.of("minecraft:air"), List.of()));
    }

    @Test
    void acceptsAPaletteTokenAtItsCharBound() {
        var token = "minecraft:block[" + "x".repeat(BandTokens.MAX_TOKEN_CHARS - 17) + "]";
        assertEquals(BandTokens.MAX_TOKEN_CHARS, token.length());

        assertEquals(List.of(token), plain(3, 7, MIN_Y, MAX_Y, -2, List.of(token), List.of()).palette());
    }

    @Test
    void acceptsEveryProposalItMayCarryAndRefusesOneMore() {
        var proposals = new ArrayList<BandSummary.Proposal>(BandSummary.MAX_PROPOSALS);
        for (int i = 0; i < BandSummary.MAX_PROPOSALS; i++) {
            proposals.add(new BandSummary.Proposal(-18, -48, -24, -17, -48, -24, List.of(), List.of()));
        }
        assertEquals(BandSummary.MAX_PROPOSALS,
                plain(3, 7, MIN_Y, MAX_Y, -2, List.of("minecraft:air"), proposals).proposals().size());

        proposals.add(new BandSummary.Proposal(-18, -48, -24, -17, -48, -24, List.of(), List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> plain(3, 7, MIN_Y, MAX_Y, -2, List.of("minecraft:air"), proposals));
    }
}
