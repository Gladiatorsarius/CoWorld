package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import gladiatorsarius.coworld.server.redstone.BorderBandIndex.Position;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Version-specific supply of band facts. The planner names the facts one band needs and the reader answers
 * them natively; both run inside the capture's verified completed-tick window, never at rule-evaluation time.
 *
 * <p>A plan may only name facts whose state, query and declared read positions are cells of the summary
 * being captured, so one band stays self-contained: a predicate is never asked about a position owned by
 * the other side of the boundary. A fact whose positions are all in one chunk cannot by itself create a
 * chunk edge, but the planner still names it, because a path can begin and end on the far side through it.
 *
 * <p>A predicate that needs more than a {@code BlockGetter} (a full {@code Level}), or that reads entities
 * rather than block cells, cannot be planned here: its reads cannot be proved to stay inside the paired
 * band columns, so the affected boundary keeps refusing instead of guessing.
 */
public interface BandFactSource {
    /** The one resident chunk this source reads. The capture refuses a source bound to another chunk. */
    Chunk chunk();

    /**
     * Facts to capture for this band column, in a deterministic order, or null when the startup canary has
     * not certified this artifact, so the band refuses instead of publishing guessed facts.
     */
    List<PlannedFact> plan(Map<Position, String> states, int minY, int maxYExclusive);

    /** The native answer for one planned fact, or {@link BandFacts.Answer.Unknown} when it cannot be read. */
    BandFacts.Answer read(BandFacts.Fact fact);

    /**
     * The block-entity shape at a cell, or null when the cell has no block entity. A source that finds a
     * block entity it cannot describe throws {@link UnreadableFacts}, so the band refuses instead of
     * recording "no block entity" for a cell that has one.
     */
    BandFacts.BlockEntityShape blockEntity(Position position);

    /** A source cannot describe a cell's block entity, so the whole band is refused. */
    final class UnreadableFacts extends RuntimeException {
        public UnreadableFacts(String reason) {
            super(reason);
        }
    }

    /**
     * One planned fact and every further position its predicate may read besides the state and query cells.
     * The capture refuses the whole band if any of them leaves the two band columns.
     */
    record PlannedFact(BandFacts.Fact fact, List<Position> reads) {
        public PlannedFact {
            Objects.requireNonNull(fact);
            reads = List.copyOf(reads);
            for (var position : reads) {
                Objects.requireNonNull(position);
            }
        }

        public static PlannedFact of(BandFacts.Fact fact) {
            return new PlannedFact(fact, List.of());
        }
    }
}
