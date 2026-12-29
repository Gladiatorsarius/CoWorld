package gladiatorsarius.coworld.server.redstone;

import net.minecraft.core.Direction;

import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

/**
 * Captured native facts for one band column, keyed by the state position and the position the game's
 * predicate is called with. A fact is the game's own answer, so a block-state token never has to stand
 * in for a positional predicate, a block-entity-dependent shape or a signal toward one face.
 *
 * <p>An absent fact and {@link Answer.Unknown} both refuse; neither is {@code false}. Facts are captured
 * only for cells whose block is certified, so an uncertified block or block entity leaves its facts
 * absent instead of guessing. Omitted summary cells are known air, whose four predicates are provably
 * {@code false}, {@code false}, {@code 0} and {@code 0}, so known air never needs a captured fact.
 */
public record BandFacts(Map<Fact, Answer> answers, Map<Position, BlockEntityShape> blockEntities,
                        Map<Position, ProposedCell> proposed, boolean captured) {
    /**
     * No captured facts at all; every consult refuses. Its empty block-entity map is not evidence that a
     * cell has no block entity, which is why {@link #captured()} is part of the value.
     */
    public static final BandFacts NONE = new BandFacts(Map.of(), Map.of(), Map.of(), false);

    public BandFacts {
        answers = Map.copyOf(answers);
        blockEntities = Map.copyOf(blockEntities);
        proposed = Map.copyOf(proposed);
        for (var entry : proposed.entrySet()) {
            var cell = Objects.requireNonNull(entry.getValue());
            for (var fact : cell.answers().keySet()) {
                if (!fact.state().equals(entry.getKey()) && !fact.queryPosition().equals(entry.getKey())) {
                    throw new IllegalArgumentException("Proposed fact belongs to another cell");
                }
            }
            // A proposal re-supplies every completed fact that reads the cell it changes, whether as its
            // state position or as the position a predicate is asked with. Otherwise removing a dust cell
            // would leave the state above it holding a stale answer, and a block-entity-only change could
            // inherit an answer its new shape no longer supports.
            for (var fact : answers.keySet()) {
                if ((fact.state().equals(entry.getKey()) || fact.queryPosition().equals(entry.getKey()))
                        && !cell.answers().containsKey(fact)) {
                    throw new IllegalArgumentException("Proposed cell drops a completed fact");
                }
            }
        }
    }

    /** The completed facts with a proposal layer beside them; the completed answers stay untouched. */
    public static BandFacts withProposal(BandFacts completed, Map<Position, ProposedCell> proposed) {
        return new BandFacts(completed.answers(), completed.blockEntities(), proposed, completed.captured());
    }

    /** The four native predicates a band can carry. Only the conductor predicate has no face. */
    public enum Query {
        CONDUCTOR(false),
        SUPPORT(true),
        SIGNAL(true),
        DIRECT_SIGNAL(true);

        private final boolean faced;

        Query(boolean faced) {
            this.faced = faced;
        }

        public boolean faced() {
            return faced;
        }
    }

    /** The six faces a faced predicate can be asked about, mirroring the game's direction order. */
    public enum Face {
        DOWN, UP, NORTH, SOUTH, WEST, EAST;

        public Direction direction() {
            return Direction.valueOf(name());
        }

        public static Face of(Direction direction) {
            return valueOf(direction.name());
        }
    }

    /** One native predicate call: the state at {@code state}, asked with {@code query} and, if faced, {@code face}. */
    public record Fact(Query query, Position state, Position queryPosition, Face face) {
        public Fact {
            Objects.requireNonNull(query);
            Objects.requireNonNull(state);
            Objects.requireNonNull(queryPosition);
            if (query.faced() != (face != null)) {
                throw new IllegalArgumentException("Face does not match the predicate");
            }
        }
    }

    /** A captured answer. {@code Unknown} is a captured refusal, never {@code false}. */
    public sealed interface Answer {
        record Flag(boolean value) implements Answer {}

        record Level(int value) implements Answer {
            public Level {
                if (value < 0 || value > 15) {
                    throw new IllegalArgumentException("Signal outside the vanilla range");
                }
            }
        }

        record Unknown() implements Answer {}

        static Answer flag(boolean value) {
            return new Flag(value);
        }

        static Answer level(int value) {
            return new Level(value);
        }

        static Answer unknown() {
            return new Unknown();
        }
    }

    /**
     * The canonical shape of a cell whose shape comes from a block entity. The type and the collision
     * box change without any block-state change, so a cell can be a different fact input with the same token.
     * A block entity with no collision box carries the token {@link #EMPTY_TOKEN} instead of a box.
     */
    public record BlockEntityShape(String type, String shape) {
        /**
         * The shape token of a block entity whose collision shape is empty, which has no box to encode. A sign or a
         * banner is the everyday case: it has a block entity and no collision box at all.
         */
        public static final String EMPTY_TOKEN = "empty";

        public BlockEntityShape {
            if (type.isBlank() || shape.isBlank()) {
                throw new IllegalArgumentException("Incomplete block-entity shape");
            }
        }

        /** Whether the cell's collision shape is empty, which is a fact of its own rather than an absent one. */
        public boolean isEmpty() {
            return EMPTY_TOKEN.equals(shape);
        }
    }

    /**
     * Post-change facts for one cell, carried beside the completed facts it replaces. {@code blockEntity}
     * is null when the cell has no block entity, which is also how a removal is described.
     */
    public record ProposedCell(String state, BlockEntityShape blockEntity, Map<Fact, Answer> answers) {
        public ProposedCell {
            Objects.requireNonNull(state);
            answers = Map.copyOf(answers);
            for (var answer : answers.values()) {
                Objects.requireNonNull(answer);
            }
        }
    }
}
