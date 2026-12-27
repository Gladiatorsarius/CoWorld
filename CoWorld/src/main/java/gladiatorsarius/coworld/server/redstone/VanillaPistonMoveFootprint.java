package gladiatorsarius.coworld.server.redstone;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;
import static java.util.stream.Collectors.toUnmodifiableMap;

/** Detached projection of a native piston proposal onto the current dimension's border bands. */
public final class VanillaPistonMoveFootprint {
    private VanillaPistonMoveFootprint() {}

    public record Move(Position source, Position destination) {}

    public sealed interface Result permits Footprint, Refused {}

    /** Native roles and order stay intact; each band lists its exact unique affected cells on both sides. */
    public record Footprint(Position base, Position head, List<Move> moves, List<Position> destroyed,
                            Map<Boundary, Set<Position>> bands) implements Result {
        public Footprint {
            moves = List.copyOf(moves);
            destroyed = List.copyOf(destroyed);
            bands = bands.entrySet().stream().collect(toUnmodifiableMap(Map.Entry::getKey,
                    entry -> Set.copyOf(entry.getValue())));
        }
    }

    /** No partial footprint. The position is null if the proposal did not identify the missing cell. */
    public record Refused(Status status, Position position) implements Result {}

    /**
     * The caller supplies one complete already-resolved native proposal and detached position coverage from
     * the same dimension and pending operation. Missing coverage is not known air. A resolved position only
     * proves coverage of that cell, not its signal or update dependencies or either band's current revision.
     * This does not read the world, solve movement, publish topology or authorize execution.
     */
    public static Result preflight(Position base, Position head, List<Move> moves, List<Position> destroyed,
                                   int minY, int maxYExclusive, Map<Position, Status> coverage) {
        if (minY >= maxYExclusive) throw new IllegalArgumentException("Invalid dimension build height");
        if (moves == null || destroyed == null || coverage == null) return new Refused(Status.MISSING, null);

        var bands = new HashMap<Boundary, Set<Position>>();
        var refusal = include(base, minY, maxYExclusive, coverage, bands);
        if (refusal != null) return refusal;
        refusal = include(head, minY, maxYExclusive, coverage, bands);
        if (refusal != null) return refusal;
        for (var move : moves) {
            if (move == null) return new Refused(Status.MISSING, null);
            refusal = include(move.source(), minY, maxYExclusive, coverage, bands);
            if (refusal != null) return refusal;
            refusal = include(move.destination(), minY, maxYExclusive, coverage, bands);
            if (refusal != null) return refusal;
        }
        for (var position : destroyed) {
            refusal = include(position, minY, maxYExclusive, coverage, bands);
            if (refusal != null) return refusal;
        }
        return new Footprint(base, head, moves, destroyed, bands);
    }

    private static Refused include(Position position, int minY, int maxYExclusive, Map<Position, Status> coverage,
                                   Map<Boundary, Set<Position>> bands) {
        if (position == null) return new Refused(Status.MISSING, null);
        if (position.y() < minY || position.y() >= maxYExclusive) return new Refused(Status.UNSUPPORTED, position);
        var status = coverage.get(position);
        if (status != Status.RESOLVED) return new Refused(status == null ? Status.MISSING : status, position);

        var chunk = new Chunk(position.x() >> 4, position.z() >> 4);
        for (var boundary : Boundary.around(chunk)) {
            if (boundary.includes(chunk, position)) {
                bands.computeIfAbsent(boundary, key -> new HashSet<>()).add(position);
            }
        }
        return null;
    }
}
