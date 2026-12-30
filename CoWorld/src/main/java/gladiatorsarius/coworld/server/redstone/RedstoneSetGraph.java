package gladiatorsarius.coworld.server.redstone;

import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;

/** Owner-thread metadata index. A component is proven complete only after every incident border resolves. */
public final class RedstoneSetGraph {
    private final BorderBandIndex index;
    /**
     * The registry's coverage cannot change after the graph is built, so its status is resolved once here instead
     * of on every component walk and every accepted boundary.
     */
    private final Status registryStatus;
    private final Map<Chunk, Revision> versions = new HashMap<>();
    /**
     * Each stamped chunk's four sides, built with its stamp: a revision bump invalidates and forgets around the
     * chunk on every changed block, and rebuilding the four boundary records per call was most of what a bump
     * allocated.
     */
    private final Map<Chunk, Boundary[]> sides = new HashMap<>();
    private final Map<Boundary, Edge> edges = new HashMap<>();
    /**
     * The component each chunk belongs to, as last walked. A claim round asks for the component of every seed and
     * the arbitration step asks again for the unit it is about to rank; the answer only changes when an edge
     * changes, so every mutation drops the components a change at that boundary could have moved.
     */
    private final Map<Chunk, Component> components = new HashMap<>();

    /**
     * Whether a chunk this server does not track is nevertheless simulated by a unit of its own. An untracked
     * neighbour that is owned elsewhere is a seam this graph cannot see, so it refuses the component beside it
     * exactly as a tracked neighbour without a verdict does.
     */
    private final java.util.function.Predicate<Chunk> ownedElsewhere;

    public RedstoneSetGraph(BorderBandIndex index) {
        this(index, chunk -> false);
    }

    public RedstoneSetGraph(BorderBandIndex index, java.util.function.Predicate<Chunk> ownedElsewhere) {
        this.index = Objects.requireNonNull(index);
        this.ownedElsewhere = Objects.requireNonNull(ownedElsewhere);
        this.registryStatus = index.registryStatus();
    }

    public record Component(Status status, Set<Chunk> chunks) {
        public Component {
            chunks = Set.copyOf(chunks);
        }
    }

    /** Refusals expose no candidate membership. A success is a preview, not an ownership grant. */
    public record Preview(Status status, Set<Component> before, Set<Component> after) {
        public Preview {
            before = Set.copyOf(before);
            after = Set.copyOf(after);
        }
    }

    /** Complete candidate bands, in boundary order, stamped with the current base revisions. */
    public record BorderProposal(Boundary boundary, Summary first, Summary second) {
        public BorderProposal {
            Objects.requireNonNull(boundary);
        }
    }

    private record Edge(Status status, boolean connected, Evidence first, Evidence second, Detection evaluation) {
        Edge invalidate(boolean firstSide, boolean retire) {
            return new Edge(retire ? Status.MISSING : worst(status, Status.STALE), !retire && connected,
                    firstSide ? null : first, firstSide ? second : null, null);
        }
    }

    private record Evidence(Summary summary, boolean conflict) {
        static Evidence accept(Evidence prior, Summary next) {
            if (prior == null) {
                return new Evidence(next, false);
            }
            return prior.conflict || sameBand(prior.summary, next) ? prior : new Evidence(prior.summary, true);
        }

        // Captured facts are not part of the conflict test: a same-revision retransmission is compared on
        // the band it publishes, so a differing fact plan cannot turn an identical band into a conflict.
        private static boolean sameBand(Summary prior, Summary next) {
            return prior.dimension().equals(next.dimension()) && prior.boundary().equals(next.boundary())
                && prior.chunk().equals(next.chunk()) && prior.revision().equals(next.revision())
                && prior.rules().equals(next.rules()) && prior.minY() == next.minY()
                && prior.maxYExclusive() == next.maxYExclusive() && prior.states().equals(next.states());
        }
    }

    /** Advance a chunk's authoritative stamp, dropping old band maps but retaining known links. */
    public void observe(Chunk chunk, Revision revision) {
        Objects.requireNonNull(chunk);
        Objects.requireNonNull(revision);
        var old = versions.get(chunk);
        if (old == null || old.compareTo(revision) < 0) {
            versions.put(chunk, revision);
            var around = sides.computeIfAbsent(chunk, key -> Boundary.around(key).toArray(new Boundary[0]));
            if (old != null) {
                invalidate(chunk, around, false);
            }
            forgetAround(chunk, around);
        }
    }

    /** Call after authoritative unload. Remove its stamp and edges, keeping only live-neighbor evidence. */
    public void retire(Chunk chunk) {
        if (versions.remove(Objects.requireNonNull(chunk)) != null) {
            var around = sides.remove(chunk);
            if (around == null) {
                around = Boundary.around(chunk).toArray(new Boundary[0]);
            }
            invalidate(chunk, around, true);
            forgetAround(chunk, around);
        }
    }

    /**
     * Drops the cached component of this chunk and of every component that touches one of its sides. A change at
     * a boundary can merge, split or re-status exactly the components its two endpoints belong to, and no other.
     */
    private void forgetAround(Chunk chunk, Boundary[] around) {
        forgetComponent(chunk);
        for (var boundary : around) {
            forgetComponent(boundary.first());
            forgetComponent(boundary.second());
        }
    }

    private void forgetComponent(Chunk chunk) {
        var cached = components.remove(chunk);
        if (cached == null) {
            return;
        }
        for (var member : cached.chunks()) {
            components.remove(member);
        }
    }

    private void invalidate(Chunk chunk, Boundary[] around, boolean retire) {
        for (var boundary : around) {
            var edge = edges.get(boundary);
            if (edge == null) {
                continue;
            }
            var next = edge.invalidate(boundary.first().equals(chunk), retire);
            if (retire && next.first() == null && next.second() == null) {
                edges.remove(boundary);
            } else {
                edges.put(boundary, next);
            }
        }
    }

    /** Refresh each side independently. Unusable retransmissions cannot replace current evidence. */
    public Detection update(Boundary boundary, Summary first, Summary second) {
        var registryStatus = this.registryStatus;
        if (registryStatus != Status.RESOLVED) {
            return refuse(registryStatus);
        }
        var firstStamp = versions.get(boundary.first());
        var secondStamp = versions.get(boundary.second());
        var firstStatus = index.validate(boundary, boundary.first(), firstStamp, first);
        var secondStatus = index.validate(boundary, boundary.second(), secondStamp, second);
        var prior = edges.get(boundary);
        var firstBand = prior == null ? null : prior.first();
        var secondBand = prior == null ? null : prior.second();
        if (firstStatus == Status.RESOLVED) {
            firstBand = Evidence.accept(firstBand, first);
        }
        if (secondStatus == Status.RESOLVED) {
            secondBand = Evidence.accept(secondBand, second);
        }
        Detection result;
        Detection evaluation = null;
        if ((firstBand != null && firstBand.conflict()) || (secondBand != null && secondBand.conflict())) {
            result = refuse(Status.UNSUPPORTED);
        } else if (firstBand != null && secondBand != null) {
            if (prior != null && firstBand == prior.first() && secondBand == prior.second()
                    && prior.evaluation() != null) {
                return prior.evaluation();
            }
            evaluation = index.evaluateValidated(firstBand.summary(), secondBand.summary());
            if (evaluation.status() == Status.RESOLVED) {
                // A resolved evaluation bound the proposals the capture carried, so the hold stops handing them to new
                // captures. The stored summaries keep their own layer: this spends the hold's copy, not theirs.
                PistonProposalHold.consumed(firstBand.summary().dimension(), boundary);
            }
            result = evaluation;
        } else {
            result = refuse(worst(firstBand == null ? firstStatus : Status.RESOLVED,
                    secondBand == null ? secondStatus : Status.RESOLVED));
        }
        boolean connected = result.status() == Status.RESOLVED ? result.connected() : prior != null && prior.connected();
        if (firstStamp != null || secondStamp != null) {
            edges.put(boundary, new Edge(result.status(), connected, firstBand, secondBand, evaluation));
            forgetComponent(boundary.first());
            forgetComponent(boundary.second());
        }
        return result;
    }

    /** The revision this graph holds for one chunk, or null when it tracks none. */
    public Revision revision(String dimension, Chunk chunk) {
        return index.inDimension(dimension) ? versions.get(chunk) : null;
    }

    /** Check the graph's own dimension and exact observed stamp; a stamp alone does not prove
     * that the member's borders or component are resolved. Use under the same owner-thread sample. */
    public boolean matchesRevision(String dimension, Chunk chunk, Revision expected) {
        return index.inDimension(dimension) && expected != null && expected.equals(versions.get(chunk));
    }

    /**
     * Replaces one boundary for this calculation only. The proposed bands' revisions must equal
     * both live base revisions; they are not new published summaries. Refuses changes to cells
     * shared with an orthogonal band, and refuses incomplete affected old components. The caller
     * must account for all affected boundaries before using this preview for a pending operation.
     */
    public Preview preview(Boundary boundary, Summary first, Summary second) {
        var status = index.registryStatus();
        if (status == Status.RESOLVED) {
            status = validate(boundary, first, second);
        }
        if (status != Status.RESOLVED) {
            return refusedPreview(status);
        }
        var seeds = Set.of(boundary.first(), boundary.second());
        var before = partition(seeds, null);
        status = componentStatus(before);
        if (status != Status.RESOLVED) {
            return refusedPreview(status);
        }
        // A changed corner requires a multi-border preview; the cached orthogonal bands would be stale.
        var current = edges.get(boundary);
        if (changesCorner(current.first().summary(), first) || changesCorner(current.second().summary(), second)) {
            return refusedPreview(Status.UNSUPPORTED);
        }
        var proposed = index.evaluateValidated(first, second);
        if (proposed.status() != Status.RESOLVED) {
            return refusedPreview(proposed.status());
        }
        var after = current.connected() == proposed.connected() ? before
                : partition(seeds, Map.of(boundary, proposed.connected()));
        return new Preview(Status.RESOLVED, before, after);
    }

    /**
     * Previews an edit restricted to the overlap of two orthogonal bands in one chunk.
     * Both bands must describe the same old and proposed corner cells; every other cell must
     * keep its current state. This does not accept arbitrary edits or piston moves, publish
     * candidate bands, or grant ownership.
     */
    public Preview preview(BorderProposal first, BorderProposal second) {
        var status = index.registryStatus();
        if (status != Status.RESOLVED) {
            return refusedPreview(status);
        }
        if (first == null || second == null) {
            return refusedPreview(Status.MISSING);
        }
        var a = first.boundary();
        var b = second.boundary();
        var shared = contains(b, a.first()) ? a.first() : a.second();
        if (isXBoundary(a) == isXBoundary(b) || !contains(b, shared)) {
            return refusedPreview(Status.UNSUPPORTED);
        }
        status = worst(validate(a, first.first(), first.second()), validate(b, second.first(), second.second()));
        if (status != Status.RESOLVED) {
            return refusedPreview(status);
        }
        var seeds = Set.of(shared, neighbor(a, shared), neighbor(b, shared));
        var before = partition(seeds, null);
        status = componentStatus(before);
        if (status != Status.RESOLVED) {
            return refusedPreview(status);
        }
        var currentA = edges.get(a);
        var currentB = edges.get(b);
        if (changesOutsideCorner(first, currentA, b, shared) || changesOutsideCorner(second, currentB, a, shared)) {
            return refusedPreview(Status.UNSUPPORTED);
        }
        Predicate<Position> overlap = pos -> a.includes(shared, pos) && b.includes(shared, pos);
        if (statesDiffer(side(currentA.first().summary(), currentA.second().summary(), shared),
                side(currentB.first().summary(), currentB.second().summary(), shared), overlap)
                || statesDiffer(side(first.first(), first.second(), shared),
                side(second.first(), second.second(), shared), overlap)) {
            return refusedPreview(Status.UNSUPPORTED);
        }
        var proposedA = index.evaluateValidated(first.first(), first.second());
        var proposedB = index.evaluateValidated(second.first(), second.second());
        status = worst(proposedA.status(), proposedB.status());
        if (status != Status.RESOLVED) {
            return refusedPreview(status);
        }
        var after = currentA.connected() == proposedA.connected() && currentB.connected() == proposedB.connected()
                ? before : partition(seeds, Map.of(a, proposedA.connected(), b, proposedB.connected()));
        return new Preview(Status.RESOLVED, before, after);
    }

    private Status validate(Boundary boundary, Summary first, Summary second) {
        return worst(index.validate(boundary, boundary.first(), versions.get(boundary.first()), first),
                index.validate(boundary, boundary.second(), versions.get(boundary.second()), second));
    }

    private static Preview refusedPreview(Status status) {
        return new Preview(status, Set.of(), Set.of());
    }

    private static boolean isXBoundary(Boundary boundary) {
        return boundary.first().x() != boundary.second().x();
    }

    private static boolean contains(Boundary boundary, Chunk chunk) {
        return boundary.first().equals(chunk) || boundary.second().equals(chunk);
    }

    private static Chunk neighbor(Boundary boundary, Chunk chunk) {
        return boundary.first().equals(chunk) ? boundary.second() : boundary.first();
    }

    private static Summary side(Summary first, Summary second, Chunk chunk) {
        return first.chunk().equals(chunk) ? first : second;
    }

    private static boolean changesOutsideCorner(BorderProposal proposed, Edge current, Boundary other, Chunk shared) {
        // includes checks chunk identity too, so no changes are allowed on the unshared side.
        Predicate<Position> outside = pos -> !other.includes(shared, pos);
        return statesDiffer(current.first().summary(), proposed.first(), outside)
                || statesDiffer(current.second().summary(), proposed.second(), outside);
    }

    private static boolean changesCorner(Summary current, Summary proposed) {
        boolean xBoundary = isXBoundary(current.boundary());
        return statesDiffer(current, proposed, pos -> {
            int local = (xBoundary ? pos.z() : pos.x()) & 15;
            return local < 2 || local >= 14;
        });
    }

    private static boolean statesDiffer(Summary first, Summary second, Predicate<Position> included) {
        var a = first.states();
        var b = second.states();
        return a != b && (statesDiffer(a, b, included) || statesDiffer(b, a, included));
    }

    private static boolean statesDiffer(Map<Position, String> first, Map<Position, String> second,
                                        Predicate<Position> included) {
        for (var entry : first.entrySet()) {
            var pos = entry.getKey();
            if (included.test(pos) && !entry.getValue().equals(second.getOrDefault(pos, "minecraft:air"))) {
                return true;
            }
        }
        return false;
    }

    private static Status componentStatus(Set<Component> components) {
        var status = Status.RESOLVED;
        for (var component : components) {
            status = worst(status, component.status());
        }
        return status;
    }

    // Every changed edge has both endpoints seeded. New edges only join old components containing
    // a seed, and every piece split by a removed edge contains at least one of its endpoints.
    private Set<Component> partition(Set<Chunk> seeds, Map<Boundary, Boolean> replacements) {
        var components = new HashSet<Component>();
        for (var seed : seeds) {
            if (components.stream().noneMatch(component -> component.chunks().contains(seed))) {
                components.add(walk(seed, replacements));
            }
        }
        return components;
    }

    /** Recompute through cached metadata only; stale links conservatively retain their known members. */
    public Component component(Chunk start) {
        var cached = components.get(start);
        if (cached != null) {
            return cached;
        }
        var status = registryStatus;
        if (status != Status.RESOLVED || !versions.containsKey(start)) {
            var refused = new Component(worst(status, Status.MISSING), Set.of(start));
            components.put(start, refused);
            return refused;
        }
        var component = walk(start, null);
        for (var member : component.chunks()) {
            components.put(member, component);
        }
        return component;
    }

    private Component walk(Chunk start, Map<Boundary, Boolean> replacements) {
        var status = Status.RESOLVED;
        var members = new HashSet<Chunk>();
        var pending = new ArrayDeque<Chunk>();
        members.add(start);
        pending.add(start);
        while (!pending.isEmpty()) {
            var chunk = pending.removeFirst();
            for (var boundary : Boundary.around(chunk)) {
                boolean connected;
                var neighbor = neighbor(boundary, chunk);
                var proposed = replacements == null ? null : replacements.get(boundary);
                if (proposed != null) {
                    connected = proposed;
                } else {
                    var edge = edges.get(boundary);
                    // Tracking decides before any verdict does. A neighbour this server does not track is the edge
                    // of the tracked region and does not refuse the component, whatever edge an earlier capture
                    // left behind: retiring a chunk stamps its boundaries MISSING, and reading that stamp as an
                    // unproven seam kept the whole component out of arbitration for a neighbour this server is not
                    // simulating. A unit of this server that owns the chunk is the exception - it simulates the
                    // chunk and this server cannot read its band - so that seam refuses rather than passing as a
                    // region edge, which would hand one seam to two authorities.
                    if (!versions.containsKey(neighbor)) {
                        if (ownedElsewhere.test(neighbor)) {
                            status = worst(status, Status.MISSING);
                        }
                        connected = false;
                    } else if (edge != null) {
                        status = worst(status, edge.status());
                        connected = edge.connected();
                    } else {
                        // Two tracked chunks with no verdict: an unproven seam, and an unproven seam can hide a
                        // dependency, so it refuses the component until a capture settles it.
                        status = worst(status, Status.MISSING);
                        connected = false;
                    }
                }
                if (connected) {
                    if (members.add(neighbor)) {
                        pending.add(neighbor);
                    }
                }
            }
        }
        return new Component(status, members);
    }
}
