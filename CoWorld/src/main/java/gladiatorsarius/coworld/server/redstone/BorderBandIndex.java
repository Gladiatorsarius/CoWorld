package gladiatorsarius.coworld.server.redstone;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.*;

/** Resolves a single boundary from two completed-state summaries, with no live block reader. */
public final class BorderBandIndex {
    private final String dimension;
    private final DependencyRuleRegistry registry;
    private final int minY;
    private final int maxYExclusive;

    public BorderBandIndex(String dimension, int minY, int maxYExclusive, DependencyRuleRegistry registry) {
        this.dimension = Objects.requireNonNull(dimension);
        this.registry = Objects.requireNonNull(registry);
        if (minY >= maxYExclusive) {
            throw new IllegalArgumentException("Invalid dimension build height");
        }
        this.minY = minY;
        this.maxYExclusive = maxYExclusive;
    }

    private static final int MIN_CHUNK = Integer.MIN_VALUE >> 4;
    private static final int MAX_CHUNK = Integer.MAX_VALUE >> 4;

    public record Chunk(int x, int z) {
        public Chunk {
            // Horizontal band cells are represented by int block positions.
            if (x < MIN_CHUNK || x > MAX_CHUNK || z < MIN_CHUNK || z > MAX_CHUNK) {
                throw new IllegalArgumentException("Unrepresentable chunk");
            }
        }
    }

    public record Position(int x, int y, int z) {
        boolean isFaceAdjacent(Position other) {
            return Math.abs((long) x - other.x) + Math.abs((long) y - other.y)
                    + Math.abs((long) z - other.z) == 1;
        }
    }

    /** Canonical ordering is west-to-east or north-to-south. */
    public record Boundary(Chunk first, Chunk second) {
        public Boundary {
            int dx = second.x() - first.x();
            int dz = second.z() - first.z();
            if (Math.abs(dx) + Math.abs(dz) != 1) {
                throw new IllegalArgumentException("A boundary needs face-adjacent chunks");
            }
            if (dx < 0 || dz < 0) {
                var swap = first;
                first = second;
                second = swap;
            }
        }

        public static List<Boundary> around(Chunk chunk) {
            var result = new ArrayList<Boundary>(4);
            if (chunk.x() > MIN_CHUNK) result.add(new Boundary(chunk, new Chunk(chunk.x() - 1, chunk.z())));
            if (chunk.x() < MAX_CHUNK) result.add(new Boundary(chunk, new Chunk(chunk.x() + 1, chunk.z())));
            if (chunk.z() > MIN_CHUNK) result.add(new Boundary(chunk, new Chunk(chunk.x(), chunk.z() - 1)));
            if (chunk.z() < MAX_CHUNK) result.add(new Boundary(chunk, new Chunk(chunk.x(), chunk.z() + 1)));
            return result;
        }

        boolean includes(Chunk chunk, Position pos) {
            if ((pos.x() >> 4) != chunk.x() || (pos.z() >> 4) != chunk.z()) {
                return false;
            }
            int local = (first.x() != second.x() ? pos.x() : pos.z()) & 15;
            return chunk.equals(first) ? local >= 14 : chunk.equals(second) && local <= 1;
        }
    }

    /** Versions compare only within one chunk; a new owner generation takes precedence. */
    public record Revision(long generation, long version) implements Comparable<Revision> {
        public Revision {
            if (generation < 0 || version < 0) {
                throw new IllegalArgumentException("Negative topology revision");
            }
        }

        @Override
        public int compareTo(Revision other) {
            int owner = Long.compare(generation, other.generation);
            return owner == 0 ? Long.compare(version, other.version) : owner;
        }
    }

    /** A complete two-column slice. Omitted cells are known air, not unread or unknown. */
    public record Summary(String dimension, Boundary boundary, Chunk chunk, Revision revision, Identity rules,
                          int minY, int maxYExclusive, Map<Position, String> states) {
        public Summary {
            Objects.requireNonNull(dimension);
            Objects.requireNonNull(revision);
            Objects.requireNonNull(rules);
            if ((!chunk.equals(boundary.first()) && !chunk.equals(boundary.second())) || minY >= maxYExclusive) {
                throw new IllegalArgumentException("Invalid completed-state band");
            }
            states = Map.copyOf(states);
            for (var pos : states.keySet()) {
                if (pos.y() < minY || pos.y() >= maxYExclusive || !boundary.includes(chunk, pos)) {
                    throw new IllegalArgumentException("State outside summary band");
                }
            }
        }
    }

    /** Read-only rule input; even an unsuccessful lookup may not escape the two bands. */
    public static final class Bands {
        private final Summary first;
        private final Summary second;

        private Bands(Summary first, Summary second) {
            this.first = first;
            this.second = second;
        }

        public Boundary boundary() { return first.boundary(); }
        public int minY() { return first.minY(); }
        public int maxYExclusive() { return first.maxYExclusive(); }
        public Map<Position, String> firstStates() { return first.states(); }
        public Map<Position, String> secondStates() { return second.states(); }

        public String stateAt(Position position) {
            return sideAt(position).states().getOrDefault(position, "minecraft:air");
        }

        /** The adapter cannot prove complete coverage for this boundary. */
        public UnsupportedDependency unsupported() {
            return new UnsupportedDependency();
        }

        private Summary sideAt(Position position) {
            if (position.y() >= minY() && position.y() < maxYExclusive()) {
                if (boundary().includes(first.chunk(), position)) {
                    return first;
                }
                if (boundary().includes(second.chunk(), position)) {
                    return second;
                }
            }
            throw unsupported();
        }
    }

    public static final class UnsupportedDependency extends RuntimeException {
        private UnsupportedDependency() {}
    }

    // Increasing refusal priority for aggregating the status of a whole component.
    public enum Status { RESOLVED, MISSING, STALE, UNSUPPORTED, WORLD_UNSUPPORTED }

    public record Detection(Status status, List<Dependency> dependencies, boolean connected) {
        public Detection {
            dependencies = List.copyOf(dependencies);
        }
    }

    boolean inDimension(String expected) {
        return dimension.equals(expected);
    }

    Status registryStatus() {
        return switch (registry.coverage()) {
            case COMPLETE -> Status.RESOLVED;
            case PARTIAL -> Status.UNSUPPORTED;
            case UNBOUNDED -> Status.WORLD_UNSUPPORTED;
        };
    }

    public Detection evaluate(Boundary boundary, Revision expectedFirst, Revision expectedSecond,
                              Summary first, Summary second) {
        Status status = registryStatus();
        if (status != Status.RESOLVED) {
            return refuse(status);
        }
        status = worst(validate(boundary, boundary.first(), expectedFirst, first),
                validate(boundary, boundary.second(), expectedSecond, second));
        return status == Status.RESOLVED ? evaluateValidated(first, second) : refuse(status);
    }

    Status validate(Boundary boundary, Chunk chunk, Revision expected, Summary band) {
        if (band == null || expected == null) {
            return Status.MISSING;
        }
        if (!dimension.equals(band.dimension()) || !boundary.equals(band.boundary()) || !chunk.equals(band.chunk())
                || !registry.identity().equals(band.rules()) || band.minY() != minY
                || band.maxYExclusive() != maxYExclusive) {
            return Status.UNSUPPORTED;
        }
        return band.revision().equals(expected) ? Status.RESOLVED : Status.STALE;
    }

    Detection evaluateValidated(Summary first, Summary second) {
        var bands = new Bands(first, second);
        var dependencies = new ArrayList<Dependency>();
        boolean connected = false;
        try {
            for (var rule : registry.rules()) {
                for (var dependency : rule.dependencies(bands)) {
                    var previous = bands.sideAt(dependency.path().getFirst().position());
                    for (int i = 1; i < dependency.path().size(); i++) {
                        var current = bands.sideAt(dependency.path().get(i).position());
                        connected |= previous != current;
                        previous = current;
                    }
                    dependencies.add(dependency);
                }
            }
        } catch (UnsupportedDependency e) {
            return refuse(Status.UNSUPPORTED);
        }
        return new Detection(Status.RESOLVED, dependencies, connected);
    }

    static Status worst(Status first, Status second) {
        return first.ordinal() >= second.ordinal() ? first : second;
    }

    static Detection refuse(Status status) {
        return new Detection(status, List.of(), false);
    }
}
