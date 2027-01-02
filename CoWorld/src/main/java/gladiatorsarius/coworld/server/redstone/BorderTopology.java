package gladiatorsarius.coworld.server.redstone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;

import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.redstone.capture.PistonProposalHold;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;

/**
 * The server's border topology as metadata: one index and one chunk graph per dimension, the revision each
 * tracked chunk is at, and the last accepted completed-state summary of each side of each boundary.
 *
 * <p>Ownership is not granted here. A boundary's status is a preview of whether its two bands could be read
 * consistently under the registry's rules, and an accepted summary is evidence, never permission.
 *
 * <p>Every chunk is tracked at a fresh revision when it starts being observed, so a summary captured before
 * a reload cannot be accepted afterwards: its revision no longer matches. A summary from an untracked chunk
 * is dropped rather than evaluated, because a band of a chunk this server does not hold cannot be proven
 * current. A boundary is evaluated only once both of its sides have a current summary.
 *
 * <p>A revision also carries the generation the ownership ledger holds its chunk at, so a band read under the
 * previous owner is refused by the same rule that refuses one from before a reload: a chunk that moved owner starts
 * a new generation, and every summary of it from before the move stops matching.
 *
 * <p>One instance is confined to the server thread that captures and evaluates bands.
 */
public final class BorderTopology {
    private final DependencyRuleRegistry registry;
    private final Map<String, DimensionStore> dimensions = new HashMap<>();
    /** The dimensions snapshot {@link #dimensions()} answers, rebuilt when a dimension starts being tracked. */
    private Set<String> dimensionSnapshot = Set.of();
    private long dimensionSnapshotVersion = -1;
    private long dimensionVersion;

    public BorderTopology(DependencyRuleRegistry registry) {
        this.registry = Objects.requireNonNull(registry);
    }

    /**
     * One boundary's connectivity changed, which is a set merging or splitting. The listener sees the two accepted
     * bands that decided it, so a caller can classify the resulting sets without re-reading the topology.
     */
    @FunctionalInterface
    public interface SetChange {
        void boundaryChanged(String dimension, Boundary boundary, Summary first, Summary second);
    }

    private volatile SetChange setChange;

    /** Installs the one listener a server has, or null to stop reporting. Server thread only. */
    public void setSetChange(SetChange listener) {
        this.setChange = listener;
    }

    /** The identity every summary this store evaluates must carry. */
    public DependencyRuleRegistry.Identity identity() {
        return registry.identity();
    }

    /** One band summary's place in the store: one side of one boundary. */
    private record Band(Boundary boundary, Chunk chunk) {
        private Band {
            Objects.requireNonNull(boundary);
            Objects.requireNonNull(chunk);
        }

        /**
         * A record's generated hash goes through the runtime's object-methods call site, which measured at 48 ns per
         * call on the capture thread against 2.5 ns for this one, and a revision bump removes four of these keys.
         * The explicit pair is the same value the generated one computes, only cheap.
         */
        @Override
        public int hashCode() {
            return 31 * boundary.hashCode() + chunk.hashCode();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Band band && band.boundary.equals(boundary) && band.chunk.equals(chunk);
        }
    }

    /**
     * One tracked chunk's four sides, built with the tracked set instead of per changed block: a block change
     * revises its chunk, and a revision allocates none of the boundary or key records the walk needs.
     */
    private record Sides(List<Boundary> boundaries, Band[] bands) {
        private static Sides of(Chunk chunk) {
            var boundaries = List.copyOf(Boundary.around(chunk));
            var bands = new Band[boundaries.size()];
            for (int index = 0; index < bands.length; index++) {
                bands[index] = new Band(boundaries.get(index), chunk);
            }
            return new Sides(boundaries, bands);
        }
    }

    /** Whether a chunk this server does not track is simulated by a unit of its own, asked per dimension. */
    private java.util.function.BiPredicate<String, Chunk> ownedElsewhere = (dimension, chunk) -> false;

    /**
     * Installs the ownership answer the chunk graph needs: a chunk a unit of this server simulates is a seam this
     * server cannot read, so an untracked neighbour it owns must refuse the component beside it.
     */
    public void ownedElsewhere(java.util.function.BiPredicate<String, Chunk> oracle) {
        this.ownedElsewhere = Objects.requireNonNull(oracle);
    }

    /**
     * Whether a unit of this server simulates this chunk, as the graph's own seam rule asks it. Exposed so the
     * claim round can say, in the one line it writes for a refused seam, whether the untracked side is a chunk a
     * unit owns rather than a plain region edge.
     */
    public boolean ownedElsewhere(String dimension, Chunk chunk) {
        return ownedElsewhere.test(dimension, chunk);
    }

    /**
     * The committed ownership generation of a chunk this server tracks, asked per dimension. A generation is one
     * owner's own history of a chunk, so the generation a revision carries is the one every summary of it is read
     * under.
     */
    private java.util.function.ToLongBiFunction<String, Chunk> ownershipGeneration = (dimension, chunk) -> 0L;

    /**
     * Installs the generation answer every revision is stamped with: the generation the ownership ledger holds a chunk
     * at. Without one every chunk stays at generation zero, which is what a server that never hands a chunk over
     * holds. A chunk that moves owner starts a new generation here in the same step the ledger grants it, so a band
     * read under the previous owner is never evidence about the state the chunk's next owner would read.
     */
    public void generation(java.util.function.ToLongBiFunction<String, Chunk> oracle) {
        this.ownershipGeneration = Objects.requireNonNull(oracle);
    }

    /** The generation a new revision of this chunk is stamped with, as the installed oracle answers it. */
    private long generationOf(String dimension, Chunk chunk) {
        return ownershipGeneration.applyAsLong(dimension, chunk);
    }

    private static final class DimensionStore {
        private final BorderBandIndex index;
        private final RedstoneSetGraph graph;
        private final int minY;
        private final int height;
        private final Map<Chunk, Revision> revisions = new HashMap<>();
        /** Each tracked chunk's four sides, dropped with the chunk. */
        private final Map<Chunk, Sides> sides = new HashMap<>();
        private final Map<Band, Summary> accepted = new HashMap<>();
        private final Map<Boundary, Status> statuses = new HashMap<>();
        /** The last connectivity each resolved boundary reported, so a merge or a split is reported once. */
        private final Map<Boundary, Boolean> connected = new HashMap<>();
        /**
         * The chunks whose ownership answer was behind the stamp they carry and was reported, so one line is written
         * per chunk and episode instead of on every ask. Any re-stamp of the chunk clears it, whether the generation
         * moved forward or a block change revised the chunk, because that starts a new episode.
         */
        private final Set<Chunk> behind = new HashSet<>();
        /**
         * The generation this pass has already acted on, per chunk: the one the chunk was observed or last re-stamped
         * at. A revision alone cannot answer it, because a block change re-stamps at the generation the ledger already
         * holds, so a chunk that moved and then changed a block carries the new generation on a stamp this pass never
         * acted on - and the move it should report would look like a chunk that had not moved.
         */
        private final Map<Chunk, Long> acted = new HashMap<>();
        /** The last revision number handed out in this dimension; a block change moves it, the tracked set does not. */
        private long version;
        /** How often a chunk started or stopped being tracked, which is the only thing the boundary list depends on. */
        private long trackedSetVersion;
        /** The tracked boundaries of this dimension, rebuilt only when the tracked set changes. */
        private List<Boundary> trackedBoundaries = List.of();
        private long trackedVersion = -1;

        private DimensionStore(BorderTopology owner, String dimension, int minY, int height,
                               DependencyRuleRegistry registry) {
            this.index = new BorderBandIndex(dimension, minY, minY + height, registry);
            this.graph = new RedstoneSetGraph(index, chunk -> owner.ownedElsewhere.test(dimension, chunk));
            this.minY = minY;
            this.height = height;
        }
    }

    /**
     * Starts tracking a chunk at a fresh revision, or answers the revision it is already at. {@code height}
     * is the dimension's build height, as the index needs it; a later call for the same dimension must agree.
     */
    public Revision observe(String dimension, int minY, int height, Chunk chunk) {
        var store = store(dimension, minY, height);
        var tracked = store.revisions.get(chunk);
        if (tracked != null) {
            return tracked;
        }
        long generation = generationOf(dimension, chunk);
        var revision = new Revision(generation, ++store.version);
        store.revisions.put(chunk, revision);
        store.acted.put(chunk, generation);
        store.sides.put(chunk, Sides.of(chunk));
        store.graph.observe(chunk, revision);
        store.trackedSetVersion++;
        return revision;
    }

    /**
     * The tracked boundaries of one dimension, in chunk order, rebuilt only when a chunk starts or stops being
     * tracked. The claim round asks for this list every round, and walking every tracked chunk to rebuild a list
     * that cannot have changed is the one cost of the round that grows with the whole tracked world. The stamp is
     * the tracked set, not the revision counter: a block change revises a chunk and cannot add or remove a
     * boundary, so it must not throw this list away and make the next round walk the whole tracked world again.
     */
    private List<Boundary> trackedBoundaries(DimensionStore store) {
        if (store.trackedVersion == store.trackedSetVersion) {
            return store.trackedBoundaries;
        }
        var seen = new HashSet<Boundary>();
        var boundaries = new ArrayList<Boundary>(store.revisions.size() * 2);
        for (var chunk : store.revisions.keySet()) {
            for (var boundary : Boundary.around(chunk)) {
                if (store.revisions.containsKey(boundary.first()) && store.revisions.containsKey(boundary.second())
                        && seen.add(boundary)) {
                    boundaries.add(boundary);
                }
            }
        }
        store.trackedBoundaries = List.copyOf(boundaries);
        store.trackedVersion = store.trackedSetVersion;
        return store.trackedBoundaries;
    }

    /**
     * Starts a new revision for a tracked chunk, so the next capture of its bands is not skipped as already held.
     * Call when something inside one of its bands changed: a band is only ever re-read at a revision newer than the
     * summary the topology holds, which is what keeps a stale band from standing beside a current one. A revision
     * does not change the tracked set, so the cached boundary list of the claim round survives it.
     *
     * @return the new revision, or null when this dimension does not track the chunk
     */
    public Revision revise(String dimension, Chunk chunk) {
        var store = dimensions.get(dimension);
        var sides = store == null ? null : store.sides.get(chunk);
        if (sides == null) {
            return null;
        }
        return restamp(store, chunk, sides, generationOf(dimension, chunk));
    }

    /**
     * Re-stamps a tracked chunk at the generation the ownership ledger holds it at now, and drops the evidence that
     * was read under the previous one. Ownership moving is not a block change: nothing inside the level marks a
     * boundary for it, so a caller has to ask before it reads a band. A summary captured while another owner
     * simulated the chunk describes that owner's state, not the one this server would read now, so the summaries and
     * statuses of every boundary it takes part in go with the generation they were read at.
     *
     * <p>Idempotent against the generation this store has already acted on: a chunk whose ledger generation is the one
     * it was observed or last re-stamped at is answered unchanged, so a caller may ask before every capture without
     * paying a revision for it. The comparison is that remembered generation rather than the one the revision carries,
     * because a block change re-stamps a chunk at the generation the ledger already holds: after a move and a block
     * change in the same chunk the stamp is current and the move would look like one this pass had already answered,
     * leaving the set it split unreported. An answer that would move the stamp backwards is answered the same way,
     * because the graph keeps the newer stamp and a revision below it would leave the store and the graph disagreeing
     * about the same chunk. A revision does not change the tracked set, so the cached boundary list of the claim round
     * survives it, exactly as {@link #revise} leaves it.
     *
     * @return the revision the chunk is at now, or null when this dimension does not track it
     */
    public Revision ownershipMoved(String dimension, Chunk chunk) {
        var store = dimensions.get(dimension);
        var sides = store == null ? null : store.sides.get(chunk);
        if (sides == null) {
            return null;
        }
        var current = store.revisions.get(chunk);
        long generation = generationOf(dimension, chunk);
        long acted = store.acted.getOrDefault(chunk, 0L);
        if (current != null && generation <= acted) {
            if (generation < acted && store.behind.add(chunk)) {
                // The oracle answered a generation the graph already moved past. The stamp is kept, because a revision
                // below it would leave the store and the graph disagreeing about the same chunk, and the answer is said
                // once so a wrong oracle can be found instead of being silently ignored.
                CoWorldLog.debug("[redstone] ownership answer behind the stamp dimension={} chunk={},{} stamp={} answer={}",
                    dimension, chunk.x(), chunk.z(), acted, generation);
            }
            return current;
        }
        // Only the ownership answer moves what this pass has acted on. A block change re-stamps at the generation the
        // ledger already holds and must not answer the move for it.
        store.acted.put(chunk, generation);
        return restamp(store, chunk, sides, generation);
    }

    /** One new revision for a tracked chunk, with every summary and status its four sides decided dropped with it. */
    private Revision restamp(DimensionStore store, Chunk chunk, Sides sides, long generation) {
        var revision = new Revision(generation, ++store.version);
        store.revisions.put(chunk, revision);
        // A block change re-stamps a chunk on every write, and the book is empty on a server whose ownership answer was
        // never behind a stamp, so the lookup is skipped there rather than paid per changed block.
        if (!store.behind.isEmpty()) {
            store.behind.remove(chunk);
        }
        store.graph.observe(chunk, revision);
        for (var band : sides.bands()) {
            store.accepted.remove(band);
        }
        for (var boundary : sides.boundaries()) {
            store.statuses.remove(boundary);
        }
        return revision;
    }

    /**
     * The four boundaries of one tracked chunk, in boundary order, as the tracked set built them. A changed block
     * marks its chunk's boundaries on every write, so the list is read rather than rebuilt per block. Null when this
     * dimension does not track the chunk, whose boundaries are then the caller's to build.
     */
    public List<Boundary> boundaries(String dimension, Chunk chunk) {
        var store = dimensions.get(dimension);
        var sides = store == null ? null : store.sides.get(chunk);
        return sides == null ? null : sides.boundaries();
    }

    /** Stops tracking a chunk and drops its summaries, so a boundary it was part of refuses again. */
    public void retire(String dimension, Chunk chunk) {
        var store = dimensions.get(dimension);
        if (store == null || store.revisions.remove(chunk) == null) {
            return;
        }
        store.acted.remove(chunk);
        store.trackedSetVersion++;
        store.behind.remove(chunk);
        store.graph.retire(chunk);
        var sides = store.sides.remove(chunk);
        if (sides == null) {
            return;
        }
        for (var band : sides.bands()) {
            store.accepted.remove(band);
        }
        for (var boundary : sides.boundaries()) {
            store.statuses.remove(boundary);
            clearPending(dimension, boundary);
        }
        var counts = pendingSeams.get(dimension);
        if (counts != null) {
            counts.remove(chunk);
        }
    }

    /** How often each boundary was queued for capture and how often it was visited, per dimension. */
    private final Map<String, Map<Boundary, int[]>> captureCounts = new HashMap<>();
    /**
     * The boundaries queued for capture and not visited since, per dimension. The queue itself is the capture
     * driver's; this is the one answer the claim round needs from it, because a boundary still queued is a join the
     * round has not seen and the unit beside it cannot be ranked yet. A boundary the driver drops without visiting -
     * a retired chunk, a band refused for a chunk that is not resident - leaves this set in {@link #retire(Chunk)},
     * so a seam that will never be read cannot hold its component out of the round for good.
     */
    private final Map<String, Set<Boundary>> pending = new HashMap<>();
    /**
     * How many queued seams each chunk takes part in, per dimension, so the claim round asks one integer per member
     * instead of walking four boundaries and allocating them. It is derived state: every write below is guarded by
     * the {@link #pending} set's own add or remove, so the two cannot disagree.
     */
    private final Map<String, Map<Chunk, Integer>> pendingSeams = new HashMap<>();

    /** Records that a boundary was queued for capture, which is the only way its band is ever read. */
    public void noteQueued(String dimension, Boundary boundary) {
        counts(dimension, boundary)[0]++;
        if (pending.computeIfAbsent(dimension, ignored -> new HashSet<>()).add(boundary)) {
            countPending(dimension, boundary.first(), 1);
            countPending(dimension, boundary.second(), 1);
        }
    }

    /** Records that a boundary was visited, whether or not a side was read. */
    public void noteVisited(String dimension, Boundary boundary) {
        counts(dimension, boundary)[1]++;
        clearPending(dimension, boundary);
    }

    /** Whether any seam around these chunks is queued for capture, so their unit cannot be ranked yet. */
    public boolean pendingSeam(String dimension, Collection<Chunk> chunks) {
        var counts = pendingSeams.get(dimension);
        if (counts == null) {
            return false;
        }
        for (var chunk : chunks) {
            if (counts.getOrDefault(chunk, 0) > 0) {
                return true;
            }
        }
        return false;
    }

    private void clearPending(String dimension, Boundary boundary) {
        var queued = pending.get(dimension);
        if (queued == null || !queued.remove(boundary)) {
            return;
        }
        countPending(dimension, boundary.first(), -1);
        countPending(dimension, boundary.second(), -1);
    }

    private void countPending(String dimension, Chunk chunk, int delta) {
        var counts = pendingSeams.computeIfAbsent(dimension, ignored -> new HashMap<>());
        int now = counts.getOrDefault(chunk, 0) + delta;
        if (now <= 0) {
            counts.remove(chunk);
        } else {
            counts.put(chunk, now);
        }
    }

    /** How many times a boundary was queued for capture. Zero means nothing ever marked it dirty. */
    public int queuedEver(String dimension, Boundary boundary) {
        var counts = captureCounts.getOrDefault(dimension, Map.of()).get(boundary);
        return counts == null ? 0 : counts[0];
    }

    /** How many times a boundary was visited by the capture driver. */
    public int visits(String dimension, Boundary boundary) {
        var counts = captureCounts.getOrDefault(dimension, Map.of()).get(boundary);
        return counts == null ? 0 : counts[1];
    }

    private int[] counts(String dimension, Boundary boundary) {
        return captureCounts.computeIfAbsent(dimension, ignored -> new HashMap<>())
            .computeIfAbsent(boundary, ignored -> new int[2]);
    }

    /** The dimensions this server tracks at least one chunk in, as a snapshot the caller may iterate. */
    public Set<String> dimensions() {
        if (dimensionSnapshotVersion != dimensionVersion) {
            dimensionSnapshot = Set.copyOf(dimensions.keySet());
            dimensionSnapshotVersion = dimensionVersion;
        }
        return dimensionSnapshot;
    }

    /** The chunks one dimension tracks, as a snapshot the caller may iterate. A pass that has to ask every tracked
     * chunk a question reads this instead of the revision map it is kept in. */
    public Set<Chunk> trackedChunks(String dimension) {
        var store = dimensions.get(dimension);
        return store == null ? Set.of() : Set.copyOf(store.revisions.keySet());
    }

    /** The revision a tracked chunk is at, or null when this server does not track it. */
    public Revision revision(String dimension, Chunk chunk) {
        var store = dimensions.get(dimension);
        return store == null ? null : store.revisions.get(chunk);
    }

    /**
     * Accepts one side's completed summary and evaluates its boundary once both sides are current. A summary
     * of an untracked chunk is {@code MISSING} and a summary of an older revision is {@code STALE}; neither is
     * stored, so a stale band can never stand beside a current one.
     */
    public Status accept(Summary summary) {
        Objects.requireNonNull(summary);
        var store = dimensions.get(summary.dimension());
        if (store == null) {
            return Status.MISSING;
        }
        var tracked = store.revisions.get(summary.chunk());
        if (tracked == null) {
            return Status.MISSING;
        }
        if (!tracked.equals(summary.revision())) {
            return Status.STALE;
        }
        store.accepted.put(new Band(summary.boundary(), summary.chunk()), summary);
        // A piston move that is still pending makes this pair a state that is about to change, so the boundary is
        // held unresolved instead of published as a completed summary. The hold expires on its own.
        var proposalHold = PistonProposalHold.installed();
        if (proposalHold != null && proposalHold.pending(summary.dimension(), summary.boundary())) {
            // The stored status is dropped rather than set to UNSUPPORTED: a verdict recorded here would outlive the
            // hold and read as a refusal the bands themselves never gave, which is the one thing this must not leave
            // behind. The boundary reads unresolved until the release path reads it again.
            store.statuses.remove(summary.boundary());
            return Status.MISSING;
        }
        return evaluate(store, summary.boundary());
    }

    /**
     * The chunk graph of one dimension, or null while this server tracks no chunk in it. The claim path needs the
     * same graph the capture filled, so a claim is ranked against the topology the server actually holds instead
     * of a second copy that could disagree with it.
     */
    public RedstoneSetGraph graph(String dimension) {
        var store = dimensions.get(dimension);
        return store == null ? null : store.graph;
    }

    /** The accepted summary of one side of a boundary, or null when that side has none. */
    public Summary summary(String dimension, Boundary boundary, Chunk chunk) {
        var store = dimensions.get(dimension);
        return store == null ? null : store.accepted.get(new Band(boundary, chunk));
    }

    /** The last evaluated status of a boundary, or {@code MISSING} when one of its sides is not held. */
    public Status status(String dimension, Boundary boundary) {
        var store = dimensions.get(dimension);
        if (store == null) {
            return Status.MISSING;
        }
        var status = store.statuses.get(boundary);
        return status == null ? Status.MISSING : status;
    }

    /**
     * The boundaries of one dimension whose two chunks are both tracked, in chunk order. The list is rebuilt only
     * when the tracked set changes, so a claim round over an unchanged world reads one cached list.
     */
    public List<Boundary> tracked(String dimension) {
        var store = dimensions.get(dimension);
        return store == null ? List.of() : trackedBoundaries(store);
    }

    private Status evaluate(DimensionStore store, Boundary boundary) {
        var first = store.accepted.get(new Band(boundary, boundary.first()));
        var second = store.accepted.get(new Band(boundary, boundary.second()));
        if (first == null || second == null) {
            store.statuses.put(boundary, Status.MISSING);
            return Status.MISSING;
        }
        var detection = store.graph.update(boundary, first, second);
        store.statuses.put(boundary, detection.status());
        if (detection.status() == Status.RESOLVED) {
            var previous = store.connected.put(boundary, detection.connected());
            var listener = setChange;
            if (listener != null && previous != null && previous != detection.connected()) {
                try {
                    listener.boundaryChanged(first.dimension(), boundary, first, second);
                } catch (RuntimeException failure) {
                    // The verdict is already stored, and a listener that throws must not take the capture pass down
                    // with it: a lost merge report costs one late reaction, a throw out of the tick costs the server.
                    CoWorldLog.warn("[redstone] set change listener failed boundary={} error={}", boundary,
                        failure.toString(), failure);
                }
            }
        }
        return detection.status();
    }

    private DimensionStore store(String dimension, int minY, int height) {
        Objects.requireNonNull(dimension);
        var store = dimensions.get(dimension);
        if (store == null) {
            store = new DimensionStore(this, dimension, minY, height, registry);
            dimensions.put(dimension, store);
            dimensionVersion++;
            return store;
        }
        if (store.minY != minY || store.height != height) {
            throw new IllegalArgumentException("Dimension build height changed while tracked");
        }
        return store;
    }
}
