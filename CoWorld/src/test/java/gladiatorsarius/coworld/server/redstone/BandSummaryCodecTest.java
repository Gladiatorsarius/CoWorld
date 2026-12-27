package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.redstone.BandSummary;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static gladiatorsarius.coworld.server.redstone.BorderRuleFixtures.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
    void keepsEveryCapturedFactAndProposalCell() {
        var decoded = BandSummaryCodec.unpack(BandSummary.fromBytes(BandSummaryCodec.pack(captured()).toBytes()));

        assertEquals(2, decoded.facts().answers().size());
        assertEquals(1, decoded.facts().blockEntities().size());
        assertEquals(1, decoded.facts().proposed().size());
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
