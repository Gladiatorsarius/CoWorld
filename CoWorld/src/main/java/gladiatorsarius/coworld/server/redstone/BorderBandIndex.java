package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;

import java.util.ArrayList;
import java.util.LinkedHashSet;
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
        // A partial or unbounded registry refuses every boundary of this dimension, so a server owner
        // learns at startup why no redstone set can be offloaded, instead of inferring it from silence.
        if (registry.coverage() != Coverage.COMPLETE) {
            CoWorldLog.warn("[redstone] band rules incomplete coverage={} missing={}",
                    registry.coverage(), registry.missingFamilies());
        }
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

        /** Whether the two cells belong to different chunks, so a dependency between them spans a boundary. */
        boolean crossesChunk(Position other) {
            return (x >> 4) != (other.x >> 4) || (z >> 4) != (other.z >> 4);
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

        public boolean includes(Chunk chunk, Position pos) {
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

    /**
     * A complete two-column slice. Omitted cells are known air, not unread or unknown. Facts are the
     * captured native answers for cells of this same chunk and band, with any proposal layer beside them.
     *
     * <p>{@code proposals} are the resolved piston moves this capture was taken beside, empty when no move was waiting
     * for it. The layer is data, so it is checked when it is read, not trusted because a capture produced it.
     */
    public record Summary(String dimension, Boundary boundary, Chunk chunk, Revision revision, Identity rules,
                          int minY, int maxYExclusive, Map<Position, String> states, BandFacts facts,
                          List<VanillaPistonMoveFootprint.Footprint> proposals) {
        public Summary {
            Objects.requireNonNull(dimension);
            Objects.requireNonNull(revision);
            Objects.requireNonNull(rules);
            Objects.requireNonNull(facts);
            Objects.requireNonNull(proposals);
            proposals = List.copyOf(proposals);
            if ((!chunk.equals(boundary.first()) && !chunk.equals(boundary.second())) || minY >= maxYExclusive) {
                throw new IllegalArgumentException("Invalid completed-state band");
            }
            states = Map.copyOf(states);
            for (var pos : states.keySet()) {
                if (pos.y() < minY || pos.y() >= maxYExclusive || !boundary.includes(chunk, pos)) {
                    throw new IllegalArgumentException("State outside summary band");
                }
            }
            for (var fact : facts.answers().keySet()) {
                inside(boundary, chunk, minY, maxYExclusive, fact.state());
                inside(boundary, chunk, minY, maxYExclusive, fact.queryPosition());
            }
            for (var pos : facts.blockEntities().keySet()) {
                inside(boundary, chunk, minY, maxYExclusive, pos);
            }
            for (var entry : facts.proposed().entrySet()) {
                inside(boundary, chunk, minY, maxYExclusive, entry.getKey());
                for (var fact : entry.getValue().answers().keySet()) {
                    inside(boundary, chunk, minY, maxYExclusive, fact.state());
                    inside(boundary, chunk, minY, maxYExclusive, fact.queryPosition());
                }
            }
        }

        /** A band with facts but no proposal layer: every capture no piston move is waiting for. */
        public Summary(String dimension, Boundary boundary, Chunk chunk, Revision revision, Identity rules,
                       int minY, int maxYExclusive, Map<Position, String> states, BandFacts facts) {
            this(dimension, boundary, chunk, revision, rules, minY, maxYExclusive, states, facts, List.of());
        }

        /** A completed-state band with no captured facts; every fact consult on it refuses. */
        public Summary(String dimension, Boundary boundary, Chunk chunk, Revision revision, Identity rules,
                       int minY, int maxYExclusive, Map<Position, String> states) {
            this(dimension, boundary, chunk, revision, rules, minY, maxYExclusive, states, BandFacts.NONE,
                    List.of());
        }

        private static void inside(Boundary boundary, Chunk chunk, int minY, int maxYExclusive, Position position) {
            if (position.y() < minY || position.y() >= maxYExclusive || !boundary.includes(chunk, position)) {
                throw new IllegalArgumentException("Fact outside summary band");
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

        /**
         * The completed native answer for one fact. A fact outside the two bands, a fact this band never
         * captured, and a captured {@code Unknown} all refuse; only a captured answer is returned.
         */
        public BandFacts.Answer fact(BandFacts.Fact fact) {
            return sideAt(fact.state()).facts().answers().getOrDefault(fact, BandFacts.Answer.unknown());
        }

        /** The completed boolean answer for a fact, or a refusal when it is absent or unknown. */
        public boolean flag(BandFacts.Fact fact) {
            if (fact(fact) instanceof BandFacts.Answer.Flag answer) return answer.value();
            throw unsupported("no " + fact.query() + " answer for " + fact.state());
        }

        /** The completed signal answer for a fact, or a refusal when it is absent or unknown. */
        public int level(BandFacts.Fact fact) {
            if (fact(fact) instanceof BandFacts.Answer.Level answer) return answer.value();
            throw unsupported("no " + fact.query() + " answer for " + fact.state());
        }

        /**
         * The post-change answer for one fact. The proposal may re-supply it under the fact's state cell or
         * under the cell its predicate is asked with, so a change to a query cell (removing the dust under a
         * state) answers the fact that reads it. A cell the proposal names nowhere is not unchanged; it is
         * unknown, because a proposal layer only ever covers the cells it re-supplies.
         */
        public BandFacts.Answer proposedFact(BandFacts.Fact fact) {
            var cell = sideAt(fact.state()).facts().proposed().get(fact.state());
            if (cell == null) cell = sideAt(fact.queryPosition()).facts().proposed().get(fact.queryPosition());
            if (cell == null) throw unsupported();
            return cell.answers().getOrDefault(fact, BandFacts.Answer.unknown());
        }

        public boolean proposedFlag(BandFacts.Fact fact) {
            if (proposedFact(fact) instanceof BandFacts.Answer.Flag answer) return answer.value();
            throw unsupported();
        }

        public int proposedLevel(BandFacts.Fact fact) {
            if (proposedFact(fact) instanceof BandFacts.Answer.Level answer) return answer.value();
            throw unsupported();
        }

        /** The post-change state token of a proposed cell, or a refusal when the cell is not proposed. */
        public String proposedStateAt(Position position) {
            var cell = sideAt(position).facts().proposed().get(position);
            if (cell == null) throw unsupported();
            return cell.state();
        }

        /** The post-change block-entity shape of a proposed cell, or a refusal when the cell is not proposed. */
        public BandFacts.BlockEntityShape proposedBlockEntityAt(Position position) {
            var cell = sideAt(position).facts().proposed().get(position);
            if (cell == null) throw unsupported();
            return cell.blockEntity();
        }

        /**
         * Whether both sides of this boundary were captured with facts, so a null shape below means "no
         * block entity" rather than "no facts were captured at all".
         */
        public boolean hasFacts() {
            return first.facts().captured() && second.facts().captured();
        }

        /**
         * The captured block-entity shape at a cell, or null when the cell has no block entity. An
         * uncaptured band refuses instead of letting a missing fact read as "no block entity".
         */
        public BandFacts.BlockEntityShape blockEntityAt(Position position) {
            var summary = sideAt(position);
            if (!summary.facts().captured()) throw unsupported();
            return summary.facts().blockEntities().get(position);
        }

        /** Whether the proposal layer re-supplies this cell. */
        public boolean proposed(Position position) {
            return sideAt(position).facts().proposed().containsKey(position);
        }

        /** The adapter cannot prove complete coverage for this boundary. */
        public UnsupportedDependency unsupported() {
            return new UnsupportedDependency(null);
        }

        /**
         * A refusal that names the cell it refused, so the one line a refusing rule writes says what the rule could
         * not prove instead of only which rule it was.
         */
        public UnsupportedDependency unsupported(String reason) {
            return new UnsupportedDependency(reason);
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
        private final String reason;

        private UnsupportedDependency(String reason) {
            super(reason);
            this.reason = reason;
        }

        /** The cell and token the rule could not prove, or null when the refusal names none. */
        public String reason() {
            return reason;
        }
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
        // A move whose proposal could not be kept is a connection this evaluation cannot see, so the boundary
        // refuses while that overflow is live rather than resolving short a move.
        if (PistonProposalHold.overflowed(dimension, bands.boundary())) {
            return refuse(Status.UNSUPPORTED);
        }
        var dependencies = new ArrayList<Dependency>();
        // Which rule published each dependency that crosses the boundary, built only once a path crosses: this is
        // what says which rule glues a run of chunks into one set, and a set larger than the arbiter's cap can never
        // be claimed, so a server whose components are too large has to be able to name the rule that made them.
        Map<String, Integer> crossing = null;
        boolean connected = false;
        for (var rule : registry.rules()) {
            try {
                for (var dependency : rule.dependencies(bands)) {
                    boolean crosses = accumulate(bands, dependency, dependencies);
                    connected |= crosses;
                    if (crosses) {
                        if (crossing == null) crossing = new java.util.LinkedHashMap<>();
                        crossing.merge(rule.getClass().getSimpleName(), 1, Integer::sum);
                    }
                }
            } catch (UnsupportedDependency e) {
                reportRefusal(rule.getClass().getSimpleName(), e, first, second);
                return refuse(Status.UNSUPPORTED);
            }
        }
        // A family bound to one pending operation publishes its dependencies only when this evaluation was handed
        // the proposals that produced the capture: the piston move rule needs the resolved proposal beside both
        // bands, and a boundary a proposal does not name is not its to resolve. Both sides are read because either
        // capture can be the one that carried a move, and a move carried by both is bound once.
        var proposals = new LinkedHashSet<VanillaPistonMoveFootprint.Footprint>(first.proposals());
        proposals.addAll(second.proposals());
        for (var footprint : proposals) {
            for (var bound : registry.boundRules()) {
                try {
                    for (var dependency : bound.dependencies(bands, footprint)) {
                        boolean crosses = accumulate(bands, dependency, dependencies);
                        connected |= crosses;
                        if (crosses) {
                            if (crossing == null) crossing = new java.util.LinkedHashMap<>();
                            crossing.merge("bound:" + bound.getClass().getSimpleName(), 1, Integer::sum);
                        }
                    }
                } catch (UnsupportedDependency e) {
                    reportRefusal("bound:" + bound.getClass().getSimpleName(), e, first, second);
                    return refuse(Status.UNSUPPORTED);
                }
            }
        }
        if (connected) {
            reportConnected(first, second, crossing);
        }
        return new Detection(Status.RESOLVED, dependencies, connected);
    }

    /** The boundaries whose crossing-edge attribution was already reported, so one seam writes one line. */
    private static final java.util.Set<String> reportedConnections = new java.util.HashSet<>();

    /**
     * Names the rule that published each crossing edge of one connected boundary, once per boundary and attribution
     * for the life of the process. A component larger than the arbiter's set cap can never be claimed, and the only
     * way to say which rule built it is to name the edges that joined it: this is the measurement, not a decision.
     */
    private static void reportConnected(Summary first, Summary second, Map<String, Integer> crossing) {
        if (crossing == null || crossing.isEmpty()) return;
        var attribution = new StringBuilder();
        int edges = 0;
        for (var entry : crossing.entrySet()) {
            if (attribution.length() > 0) attribution.append(',');
            attribution.append(entry.getKey()).append(':').append(entry.getValue());
            edges += entry.getValue();
        }
        if (!reportedConnections.add(first.boundary() + "|" + attribution)) return;
        CoWorldLog.debug("[redstone] band connected dimension={} boundary={} edges={} rules={} sample={}/{}",
            first.dimension(), first.boundary(), edges, attribution, sample(first.states()), sample(second.states()));
    }

    /** Adds one dependency and reports whether its path crosses the boundary. */
    private static boolean accumulate(Bands bands, Dependency dependency, List<Dependency> into) {
        var previous = bands.sideAt(dependency.path().getFirst().position());
        boolean crosses = false;
        for (int i = 1; i < dependency.path().size(); i++) {
            var current = bands.sideAt(dependency.path().get(i).position());
            crosses |= previous != current;
            previous = current;
        }
        into.add(dependency);
        return crosses;
    }

    /** The refusals already reported, so one broken seam writes one line, not one per round. */
    private static final java.util.Set<String> reportedRefusals = new java.util.HashSet<>();

    /** One line per distinct refusal for the life of the process, with what the two sides of that boundary held. */
    private static void reportRefusal(String rule, UnsupportedDependency refusal, Summary first, Summary second) {
        if (!reportedRefusals.add(rule + "|" + refusal.reason())) {
            return;
        }
        gladiatorsarius.coworld.server.log.CoWorldLog.info(
            "[redstone] band unsupported rule={} reason={} boundary={} facts={}/{} states={}/{} sample={}/{}",
            rule, refusal.reason(), first.boundary(), first.facts().answers().size(),
            second.facts().answers().size(), first.states().size(), second.states().size(),
            sample(first.states()), sample(second.states()));
    }

    /** Up to four distinct non-air tokens of one side, so a log line names what the seam actually holds. */
    private static java.util.List<String> sample(Map<Position, String> states) {
        var tokens = new java.util.LinkedHashSet<String>();
        for (var token : states.values()) {
            if (!"minecraft:air".equals(token) && tokens.add(token) && tokens.size() == 4) {
                break;
            }
        }
        return List.copyOf(tokens);
    }

    static Status worst(Status first, Status second) {
        return first.ordinal() >= second.ordinal() ? first : second;
    }

    static Detection refuse(Status status) {
        return new Detection(status, List.of(), false);
    }
}
