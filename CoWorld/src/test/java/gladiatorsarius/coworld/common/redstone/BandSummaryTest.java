package gladiatorsarius.coworld.common.redstone;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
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

    /** The tail of a payload that carries no facts, shapes, proposed cells or proposals. */
    private interface Tail {
        void write(DataOutputStream out) throws IOException;
    }

    /**
     * A minimal summary in the wire format: the fixed header, a one-token palette, all-zero indices, and whatever
     * the caller writes after them. Each reader test writes one field wrong, so the refusal names that field.
     */
    private static byte[] payload(int indexWidth, Tail tail) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(BandSummary.FORMAT_VERSION);
            out.writeUTF("test:world");
            out.writeInt(-2);
            out.writeInt(-2);
            out.writeInt(-1);
            out.writeInt(-2);
            out.writeInt(-2);
            out.writeInt(-2);
            out.writeLong(3L);
            out.writeLong(7L);
            out.writeUTF("26.3");
            out.writeUTF("4f9c");
            out.writeInt(1);
            out.writeInt(MIN_Y);
            out.writeInt(MAX_Y);
            out.writeBoolean(true);
            out.writeInt(1);
            out.writeUTF("minecraft:air");
            out.writeByte(indexWidth);
            out.write(new byte[BandSummary.cells(MIN_Y, MAX_Y) * indexWidth / 8]);
            tail.write(out);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return bytes.toByteArray();
    }

    private static byte[] payload(Tail tail) {
        return payload(1, tail);
    }

    private static void noEntries(DataOutputStream out) throws IOException {
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(0);
    }

    private static void proposal(DataOutputStream out, int baseX, int baseY, int baseZ, int headX, int headY,
                                 int headZ) throws IOException {
        out.writeInt(baseX);
        out.writeInt(baseY);
        out.writeInt(baseZ);
        out.writeInt(headX);
        out.writeInt(headY);
        out.writeInt(headZ);
        out.writeInt(0);
        out.writeInt(0);
    }

    /** Every count the reader bounds is refused one past its bound, not at it. */
    @Test
    void refusesAFactCountOverItsBound() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(BandSummary.MAX_FACTS + 1);
        })));
    }

    @Test
    void refusesAShapeCountOverItsBound() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(BandSummary.MAX_SHAPES + 1);
        })));
    }

    @Test
    void refusesAProposedCountOverItsBound() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(BandSummary.MAX_PROPOSED_CELLS + 1);
        })));
    }

    /** The proposal count is read from the wire and bounded there before the summary's own bound is asked. */
    @Test
    void acceptsEveryProposalTheWireMayCarry() {
        var decoded = BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(BandSummary.MAX_PROPOSALS);
            for (int i = 0; i < BandSummary.MAX_PROPOSALS; i++) {
                proposal(out, -18, -48, -24, -17, -48, -24);
            }
        }));

        assertEquals(BandSummary.MAX_PROPOSALS, decoded.proposals().size());
    }

    @Test
    void refusesAProposalCountOverItsBound() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(BandSummary.MAX_PROPOSALS + 1);
        })));
    }

    @Test
    void refusesAWireProposalCellOutsideTheBuildHeight() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(1);
            proposal(out, -18, MAX_Y, -24, -17, MAX_Y, -24);
        })));
    }

    @Test
    void refusesAProposalRowThatIsNotOneStep() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(0);
            out.writeInt(1);
            proposal(out, -18, -48, -24, -16, -48, -24);
        })));
    }

    /** A fact's three fields are ordinals on the wire; one past the last value of each is not a fact. */
    @Test
    void refusesAFactWhoseQueryIsUnknown() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(1);
            out.writeByte(BandSummary.Query.values().length);
            out.writeByte(-1);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(BandSummary.AnswerKind.FLAG.ordinal());
            out.writeInt(0);
        })));
    }

    @Test
    void refusesAFactWhoseFaceIsOutsideTheDirections() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(1);
            out.writeByte(BandSummary.Query.SIGNAL.ordinal());
            out.writeByte(BandSummary.Face.values().length);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(BandSummary.AnswerKind.FLAG.ordinal());
            out.writeInt(0);
        })));
    }

    @Test
    void refusesAShapePositionOutsideTheBuildHeight() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(1);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(MAX_Y - MIN_Y);
            out.writeUTF("minecraft:chest");
            out.writeUTF("single");
        })));
    }

    @Test
    void refusesAShapeTypeOverItsCharBound() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(0);
            out.writeInt(1);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeUTF("t".repeat(129));
            out.writeUTF("single");
        })));
    }

    @Test
    void refusesAnIndexWidthThatDoesNotMatchItsPalette() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(2, BandSummaryTest::noEntries)));
    }

    /** A band's cell count is two columns of sixteen at every height, which is what the index count is checked against. */
    @Test
    void countsTheCellsOfABandOfAnyHeight() {
        assertEquals(32, BandSummary.cells(MIN_Y, MIN_Y + 1));
        assertEquals(32 * 3, BandSummary.cells(MIN_Y, MIN_Y + 3));
        assertEquals(32 * 4096, BandSummary.cells(0, 4096));
    }

    /** One token needs one bit, and the width grows at the first palette size that no longer fits. */
    @Test
    void namesThePaletteWidthInTheFewestBitsThatFit() {
        assertEquals(1, BandSummary.bits(1));
        assertEquals(1, BandSummary.bits(2));
        assertEquals(2, BandSummary.bits(3));
        assertEquals(2, BandSummary.bits(4));
        assertEquals(3, BandSummary.bits(5));
        assertEquals(12, BandSummary.bits(BandSummary.MAX_PALETTE_TOKENS));
    }

    @Test
    void refusesABoundaryOfOneChunkWithItself() {
        assertThrows(IllegalArgumentException.class, () -> new BandSummary("test:world", -2, -2, -2, -2, -2, -2,
                3, 7, "26.3", "4f9c", 1, MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(), List.of(),
                List.of(), List.of()));
    }

    /** Each chunk of a boundary carries only the two columns that face the other one. */
    @Test
    void keepsFactsToTheColumnsThatFaceTheBoundary() {
        assertEquals(1, summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2,
                List.of("minecraft:air"), List.of(factAt(-18, -17)), List.of(), List.of(), List.of()).facts().size());
        assertEquals(1, summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -1,
                List.of("minecraft:air"), List.of(factAt(-15, -16)), List.of(), List.of(), List.of()).facts().size());

        assertThrows(IllegalArgumentException.class, () -> summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y,
                -2, List.of("minecraft:air"), List.of(factAt(-19, -17)), List.of(), List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y,
                -1, List.of("minecraft:air"), List.of(factAt(-14, -16)), List.of(), List.of(), List.of()));
    }

    private static BandSummary.Fact factAt(int stateX, int queryX) {
        return new BandSummary.Fact(BandSummary.Query.SIGNAL, BandSummary.Face.EAST,
                stateX, -48, -24, queryX, -48, -24, BandSummary.AnswerKind.FLAG, 0);
    }

    @Test
    void handsOutItsIndicesWithoutHandingOverItsOwn() {
        var indices = empty();
        indices[0] = 0;
        var band = band(List.of("minecraft:air"), indices);

        var handedOut = band.indices();
        assertArrayEquals(indices, handedOut);
        handedOut[0] = 5;
        assertEquals(0, band.indices()[0]);
    }

    @Test
    void roundTripsAFactThatAsksNoDirection() {
        var facts = List.of(new BandSummary.Fact(BandSummary.Query.CONDUCTOR, null,
                -18, -48, -24, -18, -48, -24, BandSummary.AnswerKind.FLAG, 1));
        var summary = new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7, "26.3", "4f9c", 1,
                MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(), facts, List.of(), List.of());

        assertEquals(facts, BandSummary.fromBytes(summary.toBytes()).facts());
    }

    /** A proposed cell carries the shape it will have and the answers for it, not only its state token. */
    @Test
    void roundTripsAProposedCellWithAShapeAndAnswers() {
        var answers = List.of(new BandSummary.Fact(BandSummary.Query.SUPPORT, BandSummary.Face.DOWN,
                -17, -49, -24, -17, -48, -24, BandSummary.AnswerKind.LEVEL, 15));
        var proposed = List.of(new BandSummary.Proposed(-17, -48, -24, "minecraft:redstone_wire[power=3]",
                new BandSummary.Shape(-17, -48, -24, "minecraft:chest", "single"), answers));
        var summary = new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7, "26.3", "4f9c", 1,
                MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(), List.of(), List.of(), proposed);

        assertEquals(proposed, BandSummary.fromBytes(summary.toBytes()).proposed());
    }

    /** The layer of a cell is its index over the cells of one layer, added to the band's own bottom. */
    @Test
    void placesTheSecondLayerOneAboveTheFirst() {
        var band = band(List.of("minecraft:air"), empty());

        assertEquals(MIN_Y + 1, band.cellPosition(32)[1]);
    }

    /** A band's bottom layer is a cell of the band, and the cell just above its top is not. */
    @Test
    void keepsPositionsToTheBuildHeightOfTheBand() {
        var atBottom = List.of(factAtHeight(MIN_Y));
        assertEquals(1, summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2, List.of("minecraft:air"),
                atBottom, List.of(), List.of(), List.of()).facts().size());

        assertThrows(IllegalArgumentException.class, () -> summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y,
                -2, List.of("minecraft:air"), List.of(factAtHeight(MAX_Y)), List.of(), List.of(), List.of()));
    }

    private static BandSummary.Fact factAtHeight(int y) {
        return new BandSummary.Fact(BandSummary.Query.SIGNAL, BandSummary.Face.EAST,
                -18, y, -24, -17, y, -24, BandSummary.AnswerKind.FLAG, 0);
    }

    /** A shape at the band's own bottom is a shape of the band; the reader must hand it back, not refuse it. */
    @Test
    void roundTripsAShapeOnTheBottomLayer() {
        var shapes = List.of(new BandSummary.Shape(-18, MIN_Y, -24, "minecraft:chest", "single"));
        var summary = new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7, "26.3", "4f9c", 1,
                MIN_Y, MAX_Y, true, List.of("minecraft:air"), empty(), List.of(), shapes, List.of());

        assertEquals(shapes, BandSummary.fromBytes(summary.toBytes()).shapes());
    }

    @Test
    void refusesAFactWhoseAnswerIsUnknown() {
        assertThrows(IllegalArgumentException.class, () -> BandSummary.fromBytes(payload(out -> {
            out.writeInt(1);
            out.writeByte(BandSummary.Query.SIGNAL.ordinal());
            out.writeByte(BandSummary.Face.EAST.ordinal());
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(BandSummary.AnswerKind.values().length);
            out.writeInt(0);
        })));
    }

    /** A proposal row is one block step, so three steps at once is not a row however the steps are signed. */
    @Test
    void refusesAProposalMoveThatStepsInEveryDirection() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(new BandSummary.Move(-18, -48, -24, -17, -47, -23)), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalWhoseBaseIsOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, MIN_Y - 1, -24, -17, MIN_Y - 1, -24, List.of(), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalWhoseMoveStartsOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(new BandSummary.Move(-18, MAX_Y, -24, -18, MAX_Y - 1, -24)), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalWhoseMoveEndsOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(new BandSummary.Move(-18, MAX_Y - 1, -24, -18, MAX_Y, -24)), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalWhoseMoveIsNotOneStep() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24,
                List.of(new BandSummary.Move(-18, -48, -24, -18, -46, -24)), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalDestroyedCellOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, -48, -24, -17, -48, -24, List.of(),
                List.of(new BandSummary.Cell(-17, MAX_Y, -24)));

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    /** Every count a summary carries is refused one past its bound, so the bound itself has to be accepted. */
    @Test
    void acceptsEveryFactASummaryMayCarry() {
        var facts = new ArrayList<BandSummary.Fact>(BandSummary.MAX_FACTS);
        for (int i = 0; i < BandSummary.MAX_FACTS; i++) {
            facts.add(factAtHeight(MIN_Y));
        }

        assertEquals(BandSummary.MAX_FACTS, summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2,
                List.of("minecraft:air"), facts, List.of(), List.of(), List.of()).facts().size());
    }

    @Test
    void acceptsEveryShapeASummaryMayCarry() {
        var shapes = new ArrayList<BandSummary.Shape>(BandSummary.MAX_SHAPES);
        for (int i = 0; i < BandSummary.MAX_SHAPES; i++) {
            shapes.add(new BandSummary.Shape(-18, MIN_Y, -24, "minecraft:chest", "single"));
        }

        assertEquals(BandSummary.MAX_SHAPES, summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2,
                List.of("minecraft:air"), List.of(), shapes, List.of(), List.of()).shapes().size());
    }

    @Test
    void acceptsEveryProposedCellASummaryMayCarry() {
        var proposed = new ArrayList<BandSummary.Proposed>(BandSummary.MAX_PROPOSED_CELLS);
        for (int i = 0; i < BandSummary.MAX_PROPOSED_CELLS; i++) {
            proposed.add(new BandSummary.Proposed(-18, MIN_Y, -24, "minecraft:air", null, List.of()));
        }

        assertEquals(BandSummary.MAX_PROPOSED_CELLS, summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2,
                List.of("minecraft:air"), List.of(), List.of(), proposed, List.of()).proposed().size());
    }

    /** A fact asks its predicate at a position of its own, and that position is a cell of the band too. */
    @Test
    void refusesAFactWhoseQueryPositionIsBehindTheBoundary() {
        var facts = List.of(new BandSummary.Fact(BandSummary.Query.SIGNAL, BandSummary.Face.EAST,
                -18, -48, -24, -20, -48, -24, BandSummary.AnswerKind.FLAG, 0));

        assertThrows(IllegalArgumentException.class, () -> summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y,
                MAX_Y, -2, List.of("minecraft:air"), facts, List.of(), List.of(), List.of()));
    }

    @Test
    void refusesAShapeBehindTheBoundaryColumns() {
        var shapes = List.of(new BandSummary.Shape(-20, -48, -24, "minecraft:chest", "single"));

        assertThrows(IllegalArgumentException.class, () -> summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y,
                MAX_Y, -2, List.of("minecraft:air"), List.of(), shapes, List.of(), List.of()));
    }

    @Test
    void refusesAProposedCellBehindTheBoundaryColumns() {
        var proposed = List.of(new BandSummary.Proposed(-20, -48, -24, "minecraft:air", null, List.of()));

        assertThrows(IllegalArgumentException.class, () -> summary("test:world", "26.3", "4f9c", 3, 7, MIN_Y,
                MAX_Y, -2, List.of("minecraft:air"), List.of(), List.of(), proposed, List.of()));
    }

    /**
     * A cell's height is written as a varint of its offset from the band's bottom, so a band tall enough to put a
     * cell more than 127 blocks up is what makes that number take a second byte.
     */
    @Test
    void roundTripsACellMoreThanOneVarintByteUp() {
        var tallMinY = MIN_Y;
        var tallMaxY = MIN_Y + 256;
        var shapes = List.of(new BandSummary.Shape(-18, tallMinY + 200, -24, "minecraft:chest", "single"));
        var summary = new BandSummary("test:world", -2, -2, -1, -2, -2, -2, 3, 7, "26.3", "4f9c", 1,
                tallMinY, tallMaxY, true, List.of("minecraft:air"), new int[BandSummary.cells(tallMinY, tallMaxY)],
                List.of(), shapes, List.of());

        assertEquals(shapes, BandSummary.fromBytes(summary.toBytes()).shapes());
    }

    /** Every palette entry in every other cell is what makes a packing error anywhere in the band visible. */
    @Test
    void roundTripsABandWhoseCellsUseEveryPaletteEntry() {
        var palette = List.of("minecraft:air", "minecraft:stone", "minecraft:dirt");
        var indices = new int[BandSummary.cells(MIN_Y, MAX_Y)];
        for (int i = 0; i < indices.length; i++) {
            indices[i] = i % palette.size();
        }
        var band = band(palette, indices);

        assertArrayEquals(indices, BandSummary.fromBytes(band.toBytes()).indices());
    }

    /** The base is checked on its own: its cell can sit outside the height while the head stays inside it. */
    @Test
    void refusesAProposalWhoseBaseAloneIsOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, MIN_Y - 1, -24, -18, MIN_Y, -24, List.of(), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    @Test
    void refusesAProposalWhoseHeadAloneIsOutsideTheBuildHeight() {
        var proposal = new BandSummary.Proposal(-18, MIN_Y, -24, -18, MIN_Y - 1, -24, List.of(), List.of());

        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(proposal)));
    }

    /** The band's own bottom is inside it, and the cell one above its top is not. */
    @Test
    void keepsProposalCellsToTheBuildHeight() {
        var onTheFloor = new BandSummary.Proposal(-18, MIN_Y, -24, -18, MIN_Y + 1, -24, List.of(), List.of());
        assertEquals(List.of(onTheFloor), withProposals(List.of(onTheFloor)).proposals());

        var aboveTheTop = new BandSummary.Proposal(-18, MAX_Y, -24, -18, MAX_Y - 1, -24, List.of(), List.of());
        assertThrows(IllegalArgumentException.class, () -> withProposals(List.of(aboveTheTop)));
    }

    /** The identity strings travel with the summary, so each of them has to survive the wire at its full length. */
    @Test
    void roundTripsADimensionAtItsCharBound() {
        var dimension = "d".repeat(BandSummary.MAX_DIMENSION_CHARS);
        var summary = summary(dimension, "26.3", "4f9c", 3, 7, MIN_Y, MAX_Y, -2, List.of("minecraft:air"),
                List.of(), List.of(), List.of(), List.of());

        assertEquals(dimension, BandSummary.fromBytes(summary.toBytes()).dimension());
    }
}
