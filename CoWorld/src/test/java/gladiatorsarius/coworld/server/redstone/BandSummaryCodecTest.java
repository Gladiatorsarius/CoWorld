package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.redstone.BandSummary;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BandSummaryCodecTest {
    private static final Boundary EAST = new Boundary(A, B);
    private static final Position SOURCE = new Position(-17, 3, -24);
    private static final Position QUERY = new Position(-18, 4, -24);
    private static final BandFacts.Fact CONDUCTOR = new BandFacts.Fact(BandFacts.Query.CONDUCTOR, QUERY, QUERY, null);
    private static final BandFacts.Fact SIGNAL = new BandFacts.Fact(BandFacts.Query.SIGNAL, SOURCE, SOURCE,
            BandFacts.Face.EAST);

    @Test
    void roundTripsOneCapturedSide() {
        var summary = captured();

        var decoded = BandSummaryCodec.unpack(BandSummary.fromBytes(BandSummaryCodec.pack(summary).toBytes()));

        assertEquals(summary, decoded);
    }

    @Test
    void keepsAnUncapturedSideUncaptured() {
        var summary = new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320,
                Map.of(SOURCE, "minecraft:stone"), BandFacts.NONE);

        var decoded = BandSummaryCodec.unpack(BandSummary.fromBytes(BandSummaryCodec.pack(summary).toBytes()));

        assertFalse(decoded.facts().captured());
        assertEquals(summary, decoded);
    }

    @Test
    void roundTripsTheProposalLayer() {
        var head = new Position(SOURCE.x() + 1, SOURCE.y(), SOURCE.z());
        var footprint = VanillaPistonMoveFootprint.restore(-64, 320, SOURCE, head,
                List.of(new VanillaPistonMoveFootprint.Move(head, new Position(head.x() + 1, head.y(), head.z()))),
                List.of(new Position(head.x(), head.y() - 1, head.z())));
        var summary = new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320, Map.of(SOURCE, "minecraft:stone"),
                BandFacts.NONE, List.of(footprint));

        var decoded = BandSummaryCodec.unpack(BandSummary.fromBytes(BandSummaryCodec.pack(summary).toBytes()));

        assertEquals(List.of(footprint), decoded.proposals());
        assertEquals(summary, decoded);
    }

    @Test
    void keepsEveryCapturedFactAndProposalCell() {
        var decoded = BandSummaryCodec.unpack(BandSummary.fromBytes(BandSummaryCodec.pack(captured()).toBytes()));

        assertEquals(2, decoded.facts().answers().size());
        assertEquals(1, decoded.facts().blockEntities().size());
        assertEquals(1, decoded.facts().proposed().size());
    }

    @Test
    void aProposalThatNamesSeveralBoundariesTravelsOnAnyOfThem() {
        // A piston in a chunk's corner names the boundary it pushes across and both boundaries of that corner column,
        // so a layer's cells are not all inside the two chunks of every summary that carries it.
        var base = new Position(A.x() * 16 + 15, 3, A.z() * 16 + 15);
        var head = new Position(base.x() + 1, base.y(), base.z());
        var footprint = VanillaPistonMoveFootprint.restore(-64, 320, base, head,
                List.of(new VanillaPistonMoveFootprint.Move(head, new Position(head.x() + 1, head.y(), head.z()))),
                List.of());
        var corner = new Boundary(A, new Chunk(A.x(), A.z() + 1));
        assertTrue(footprint.bands().containsKey(corner), "the corner column names this boundary too");
        var summary = new Summary(DIMENSION, corner, A, FIRST, ID, -64, 320, Map.of(), BandFacts.NONE,
                List.of(footprint));

        var decoded = BandSummaryCodec.unpack(BandSummary.fromBytes(BandSummaryCodec.pack(summary).toBytes()));

        assertEquals(List.of(footprint), decoded.proposals());
    }

    private static Summary captured() {
        var states = Map.of(SOURCE, "minecraft:redstone_wire[power=0]", QUERY, "minecraft:stone");
        var answers = Map.of(CONDUCTOR, BandFacts.Answer.flag(true), SIGNAL, BandFacts.Answer.level(15));
        var shapes = Map.of(SOURCE, new BandFacts.BlockEntityShape("minecraft:shulker_box", "box"));
        var proposed = Map.of(SOURCE, new BandFacts.ProposedCell("minecraft:redstone_wire[power=3]", null,
                Map.of(SIGNAL, BandFacts.Answer.level(3))));
        return new Summary(DIMENSION, EAST, A, FIRST, ID, -64, 320, states,
                new BandFacts(answers, shapes, proposed, true));
    }
}
