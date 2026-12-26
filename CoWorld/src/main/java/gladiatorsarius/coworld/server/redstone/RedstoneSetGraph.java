package gladiatorsarius.coworld.server.redstone;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.*;

/** Owner-thread metadata index. A component is proven complete only after every incident border resolves. */
public final class RedstoneSetGraph {
    private final BorderBandIndex index;
    private final Map<Chunk, Revision> versions = new HashMap<>();
    private final Map<Boundary, Edge> edges = new HashMap<>();

    public RedstoneSetGraph(BorderBandIndex index) {
        this.index = Objects.requireNonNull(index);
    }

    public record Component(Status status, Set<Chunk> chunks) {
        public Component {
            chunks = Set.copyOf(chunks);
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
            return prior.conflict || prior.summary.equals(next) ? prior : new Evidence(prior.summary, true);
        }
    }

    /** Advance a chunk's authoritative stamp, dropping old band maps but retaining known links. */
    public void observe(Chunk chunk, Revision revision) {
        Objects.requireNonNull(chunk);
        Objects.requireNonNull(revision);
        var old = versions.get(chunk);
        if (old == null || old.compareTo(revision) < 0) {
            versions.put(chunk, revision);
            if (old != null) {
                invalidate(chunk, false);
            }
        }
    }

    /** Call after authoritative unload. Remove its stamp and edges, keeping only live-neighbor evidence. */
    public void retire(Chunk chunk) {
        if (versions.remove(Objects.requireNonNull(chunk)) != null) {
            invalidate(chunk, true);
        }
    }

    private void invalidate(Chunk chunk, boolean retire) {
        for (var boundary : Boundary.around(chunk)) {
            edges.computeIfPresent(boundary, (key, edge) -> {
                var next = edge.invalidate(key.first().equals(chunk), retire);
                return retire && next.first() == null && next.second() == null ? null : next;
            });
        }
    }

    /** Refresh each side independently. Unusable retransmissions cannot replace current evidence. */
    public Detection update(Boundary boundary, Summary first, Summary second) {
        var registryStatus = index.registryStatus();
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
            result = evaluation;
        } else {
            result = refuse(worst(firstBand == null ? firstStatus : Status.RESOLVED,
                    secondBand == null ? secondStatus : Status.RESOLVED));
        }
        boolean connected = result.status() == Status.RESOLVED ? result.connected() : prior != null && prior.connected();
        if (firstStamp != null || secondStamp != null) {
            edges.put(boundary, new Edge(result.status(), connected, firstBand, secondBand, evaluation));
        }
        return result;
    }

    /** Check the graph's own dimension and exact observed stamp; a stamp alone does not prove
     * that the member's borders or component are resolved. Use under the same owner-thread sample. */
    public boolean matchesRevision(String dimension, Chunk chunk, Revision expected) {
        return index.inDimension(dimension) && expected != null && expected.equals(versions.get(chunk));
    }

    /** Recompute through cached metadata only; stale links conservatively retain their known members. */
    public Component component(Chunk start) {
        var status = index.registryStatus();
        if (status != Status.RESOLVED || !versions.containsKey(start)) {
            return new Component(worst(status, Status.MISSING), Set.of(start));
        }
        var members = new HashSet<Chunk>();
        var pending = new ArrayDeque<Chunk>();
        members.add(start);
        pending.add(start);
        while (!pending.isEmpty()) {
            var chunk = pending.removeFirst();
            for (var boundary : Boundary.around(chunk)) {
                var edge = edges.get(boundary);
                status = worst(status, edge == null ? Status.MISSING : edge.status());
                if (edge != null && edge.connected()) {
                    var neighbor = chunk.equals(boundary.first()) ? boundary.second() : boundary.first();
                    if (members.add(neighbor)) {
                        pending.add(neighbor);
                    }
                }
            }
        }
        return new Component(status, members);
    }
}
