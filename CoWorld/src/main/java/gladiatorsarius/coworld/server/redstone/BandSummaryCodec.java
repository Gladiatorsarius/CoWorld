package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.common.redstone.BandSummary;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;

/**
 * Packs a completed band summary into its wire form and back, so a summary one side captured can be evaluated
 * by the other side's index without a second description of the same band.
 *
 * <p>The packed form keeps the band's own cell order and its captured facts, block-entity shapes and proposal
 * layer; nothing is normalised, reordered or repaired on the way through. A band that does not fit the packed
 * bounds is refused by {@link BandSummary} rather than fragmented, because a boundary whose band cannot be
 * carried whole cannot be proven, and a partial band would read as known air.
 */
public final class BandSummaryCodec {
    /** The reserved palette entry for an omitted cell, which the rule side reads as known air. */
    private static final String OMITTED = "minecraft:air";

    private BandSummaryCodec() {}

    /** The wire form of one captured side. */
    public static BandSummary pack(Summary summary) {
        var palette = new ArrayList<String>();
        palette.add(OMITTED);
        var indexes = new HashMap<String, Integer>();
        int[] indices = new int[BandSummary.cells(summary.minY(), summary.maxYExclusive())];
        var packed = new BandSummary(summary.dimension(),
                summary.boundary().first().x(), summary.boundary().first().z(),
                summary.boundary().second().x(), summary.boundary().second().z(),
                summary.chunk().x(), summary.chunk().z(),
                summary.revision().generation(), summary.revision().version(),
                summary.rules().gameVersion(), summary.rules().modSetIdentity(), summary.rules().ruleVersion(),
                summary.minY(), summary.maxYExclusive(), summary.facts().captured(), palette, indices, List.of(),
                List.of(), List.of(), List.of());
        for (int i = 0; i < indices.length; i++) {
            int[] cell = packed.cellPosition(i);
            String token = summary.states().get(new Position(cell[0], cell[1], cell[2]));
            if (token == null) {
                continue;
            }
            var index = indexes.get(token);
            if (index == null) {
                index = palette.size();
                palette.add(token);
                indexes.put(token, index);
            }
            indices[i] = index;
        }
        var facts = new ArrayList<BandSummary.Fact>(summary.facts().answers().size());
        summary.facts().answers().forEach((fact, answer) -> facts.add(packFact(fact, answer)));
        var shapes = new ArrayList<BandSummary.Shape>(summary.facts().blockEntities().size());
        summary.facts().blockEntities().forEach((position, shape) -> shapes.add(
                new BandSummary.Shape(position.x(), position.y(), position.z(), shape.type(), shape.shape())));
        var proposed = new ArrayList<BandSummary.Proposed>(summary.facts().proposed().size());
        summary.facts().proposed().forEach((position, cell) -> {
            var answers = new ArrayList<BandSummary.Fact>(cell.answers().size());
            cell.answers().forEach((fact, answer) -> answers.add(packFact(fact, answer)));
            var entity = cell.blockEntity() == null ? null : new BandSummary.Shape(position.x(), position.y(),
                    position.z(), cell.blockEntity().type(), cell.blockEntity().shape());
            proposed.add(new BandSummary.Proposed(position.x(), position.y(), position.z(), cell.state(), entity,
                    answers));
        });
        return new BandSummary(summary.dimension(),
                summary.boundary().first().x(), summary.boundary().first().z(),
                summary.boundary().second().x(), summary.boundary().second().z(),
                summary.chunk().x(), summary.chunk().z(),
                summary.revision().generation(), summary.revision().version(),
                summary.rules().gameVersion(), summary.rules().modSetIdentity(), summary.rules().ruleVersion(),
                summary.minY(), summary.maxYExclusive(), summary.facts().captured(), palette, indices, facts,
                shapes, proposed, packProposals(summary.proposals()));
    }

    /** The proposal layer as its own rows: the boundaries it touches are recomputed by the reader. */
    private static List<BandSummary.Proposal> packProposals(
            List<VanillaPistonMoveFootprint.Footprint> proposals) {
        var packed = new ArrayList<BandSummary.Proposal>(proposals.size());
        for (var footprint : proposals) {
            packed.add(packProposal(footprint));
        }
        return packed;
    }

    private static BandSummary.Proposal packProposal(VanillaPistonMoveFootprint.Footprint footprint) {
        var moves = new ArrayList<BandSummary.Move>(footprint.moves().size());
        for (var move : footprint.moves()) {
            moves.add(new BandSummary.Move(move.source().x(), move.source().y(), move.source().z(),
                    move.destination().x(), move.destination().y(), move.destination().z()));
        }
        var destroyed = new ArrayList<BandSummary.Cell>(footprint.destroyed().size());
        for (var position : footprint.destroyed()) {
            destroyed.add(new BandSummary.Cell(position.x(), position.y(), position.z()));
        }
        return new BandSummary.Proposal(footprint.base().x(), footprint.base().y(), footprint.base().z(),
                footprint.head().x(), footprint.head().y(), footprint.head().z(), moves, destroyed);
    }

    /** The proposal layer back as footprints, with their bands recomputed from the cells they name. */
    private static List<VanillaPistonMoveFootprint.Footprint> unpackProposals(BandSummary packed) {
        var unpacked = new ArrayList<VanillaPistonMoveFootprint.Footprint>(packed.proposals().size());
        for (var proposal : packed.proposals()) {
            unpacked.add(unpackProposal(packed, proposal));
        }
        return unpacked;
    }

    private static VanillaPistonMoveFootprint.Footprint unpackProposal(BandSummary packed,
                                                                      BandSummary.Proposal proposal) {
        var moves = new ArrayList<VanillaPistonMoveFootprint.Move>(proposal.moves().size());
        for (var move : proposal.moves()) {
            moves.add(new VanillaPistonMoveFootprint.Move(
                    new Position(move.sourceX(), move.sourceY(), move.sourceZ()),
                    new Position(move.destinationX(), move.destinationY(), move.destinationZ())));
        }
        var destroyed = new ArrayList<Position>(proposal.destroyed().size());
        for (var cell : proposal.destroyed()) {
            destroyed.add(new Position(cell.x(), cell.y(), cell.z()));
        }
        return VanillaPistonMoveFootprint.restore(packed.minY(), packed.maxYExclusive(),
                new Position(proposal.baseX(), proposal.baseY(), proposal.baseZ()),
                new Position(proposal.headX(), proposal.headY(), proposal.headZ()), moves, destroyed);
    }

    /** The captured side a packed summary describes. */
    public static Summary unpack(BandSummary packed) {
        var boundary = new Boundary(new Chunk(packed.boundaryFirstX(), packed.boundaryFirstZ()),
                new Chunk(packed.boundarySecondX(), packed.boundarySecondZ()));
        var chunk = new Chunk(packed.chunkX(), packed.chunkZ());
        var states = new HashMap<Position, String>();
        int[] indices = packed.indices();
        for (int i = 0; i < indices.length; i++) {
            if (indices[i] == 0) {
                continue;
            }
            int[] cell = packed.cellPosition(i);
            states.put(new Position(cell[0], cell[1], cell[2]), packed.palette().get(indices[i]));
        }
        var answers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
        for (var fact : packed.facts()) {
            answers.put(unpackFact(fact), unpackAnswer(fact));
        }
        var blockEntities = new LinkedHashMap<Position, BandFacts.BlockEntityShape>();
        for (var shape : packed.shapes()) {
            blockEntities.put(new Position(shape.x(), shape.y(), shape.z()),
                    new BandFacts.BlockEntityShape(shape.type(), shape.shape()));
        }
        var proposed = new LinkedHashMap<Position, BandFacts.ProposedCell>();
        for (var cell : packed.proposed()) {
            var cellAnswers = new HashMap<BandFacts.Fact, BandFacts.Answer>();
            for (var fact : cell.answers()) {
                cellAnswers.put(unpackFact(fact), unpackAnswer(fact));
            }
            var entity = cell.blockEntity() == null ? null
                    : new BandFacts.BlockEntityShape(cell.blockEntity().type(), cell.blockEntity().shape());
            proposed.put(new Position(cell.x(), cell.y(), cell.z()),
                    new BandFacts.ProposedCell(cell.state(), entity, cellAnswers));
        }
        return new Summary(packed.dimension(), boundary, chunk,
                new Revision(packed.generation(), packed.version()),
                new DependencyRuleRegistry.Identity(packed.gameVersion(), packed.modSetIdentity(),
                        packed.ruleVersion()),
                packed.minY(), packed.maxYExclusive(), states,
                new BandFacts(answers, blockEntities, proposed, packed.factsCaptured()), unpackProposals(packed));
    }

    private static BandSummary.Fact packFact(BandFacts.Fact fact, BandFacts.Answer answer) {
        return new BandSummary.Fact(BandSummary.Query.valueOf(fact.query().name()),
                fact.face() == null ? null : BandSummary.Face.valueOf(fact.face().name()),
                fact.state().x(), fact.state().y(), fact.state().z(),
                fact.queryPosition().x(), fact.queryPosition().y(), fact.queryPosition().z(),
                kind(answer), value(answer));
    }

    private static BandFacts.Fact unpackFact(BandSummary.Fact fact) {
        BandFacts.Face face = fact.face() == null ? null : BandFacts.Face.valueOf(fact.face().name());
        return new BandFacts.Fact(BandFacts.Query.valueOf(fact.query().name()),
                new Position(fact.stateX(), fact.stateY(), fact.stateZ()),
                new Position(fact.queryX(), fact.queryY(), fact.queryZ()), face);
    }

    private static BandFacts.Answer unpackAnswer(BandSummary.Fact fact) {
        return switch (fact.answer()) {
            case FLAG -> BandFacts.Answer.flag(fact.value() != 0);
            case LEVEL -> BandFacts.Answer.level(fact.value());
            case UNKNOWN -> BandFacts.Answer.unknown();
        };
    }

    private static BandSummary.AnswerKind kind(BandFacts.Answer answer) {
        return switch (answer) {
            case BandFacts.Answer.Flag ignored -> BandSummary.AnswerKind.FLAG;
            case BandFacts.Answer.Level ignored -> BandSummary.AnswerKind.LEVEL;
            case BandFacts.Answer.Unknown ignored -> BandSummary.AnswerKind.UNKNOWN;
        };
    }

    private static int value(BandFacts.Answer answer) {
        return switch (answer) {
            case BandFacts.Answer.Flag flag -> flag.value() ? 1 : 0;
            case BandFacts.Answer.Level level -> level.value();
            case BandFacts.Answer.Unknown ignored -> 0;
        };
    }
}
