package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.redstone.BandTokens;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.DependencyRuleRegistry.Identity;
import gladiatorsarius.coworld.server.redstone.VanillaRuleRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Boundary;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Chunk;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Revision;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Status;
import static gladiatorsarius.coworld.server.redstone.BorderBandIndex.Summary;

/**
 * Captures border bands at the completed tick tail and feeds {@link BorderTopology}.
 *
 * <p>A boundary is visited only when something made it interesting: a chunk it belongs to started being
 * tracked, or a change inside one of its bands marked it dirty. It is never captured on a schedule, because a
 * boundary whose bands nothing changed cannot have produced a new dependency. A visit captures each side
 * that has no summary at its current revision and stops there; the boundary's status is logged at debug only
 * when it changes, so a fast clock beside a border does not turn into a per-tick log stream.
 *
 * <p>The capture budget bounds the work one tick may spend on borders. The queue is drained nearest a player's
 * chunk first, in insertion order among equals, because the borders around where a player stands are the ones a
 * claim can use: a boundary still queued has no edge, so draining it first is what lets the components beside a
 * player resolve. A boundary whose capture is refused is dropped instead of retried: the next change in either
 * band or the next load marks it again, so a band that cannot be read cannot spin the server.
 *
 * <p>Owner-thread only: the queue, the topology and the token codec are confined to the thread that ticks the
 * server, and a capture is taken at the tail of that thread's tick with the tail verified again inside the
 * capture.
 */
public final class BorderBandCaptureDriver {
    /** Band captures one tick may spend. A starting budget, measured in game against a real contraption. */
    public static final int CAPTURES_PER_TICK = 4;

    /** One band capture for one side of one boundary, with the identity and codec the registry uses. */
    @FunctionalInterface
    public interface BandCapture {
        Optional<Summary> capture(MinecraftServer server, Request request, BandTokens tokens);
    }

    /** The band to read and the evidence it must be read under. */
    public record Request(String dimension, int minY, int height, Boundary boundary, Chunk chunk, Revision revision,
                          Identity rules) {
        public Request {
            Objects.requireNonNull(dimension);
            Objects.requireNonNull(boundary);
            Objects.requireNonNull(chunk);
            Objects.requireNonNull(revision);
            Objects.requireNonNull(rules);
            if (height <= 0) {
                throw new IllegalArgumentException("Invalid dimension build height");
            }
        }
    }

    /** Whether the other side of a boundary is resident, so a refused capture can be re-marked when it is. */
    @FunctionalInterface
    public interface ChunkReadiness {
        boolean resident(MinecraftServer server, String dimension, Chunk chunk);
    }

    /**
     * One boundary side, the exception class that refused it and where it threw: the throwing frame, plus the first
     * frame inside this mod when that is a different one. A repeat of the same failure stays quiet; a new failure of
     * the same class from anywhere else still logs once.
     */
    private record SideKey(Chunk chunk, Class<?> type, String frame) {
    }

    /** One boundary in one dimension. Package-private so the throw bookkeeping can be driven by a test. */
    static final class Tracked {
        private final String dimension;
        private final Boundary boundary;
        private final int hash;

        Tracked(String dimension, Boundary boundary) {
            this.dimension = Objects.requireNonNull(dimension);
            this.boundary = Objects.requireNonNull(boundary);
            this.hash = 31 * dimension.hashCode() + boundary.hashCode();
        }

        String dimension() {
            return dimension;
        }

        Boundary boundary() {
            return boundary;
        }

        /**
         * The queue is asked whether a changed block's boundary is already in it on every block write, so the key
         * carries its own hash: the record's generated one measured at 48 ns per lookup against 6 ns for this one.
         */
        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Tracked tracked && tracked.hash == hash && tracked.dimension.equals(dimension)
                    && tracked.boundary.equals(boundary);
        }
    }

    private record BuildHeight(int minY, int height) {
    }

    private final BorderTopology topology;
    private final VanillaRuleRegistry rules;
    private final BandCapture capture;
    private final LinkedHashSet<Tracked> queue = new LinkedHashSet<>();
    private final Map<String, BuildHeight> buildHeights = new HashMap<>();
    private final Map<Tracked, Status> logged = new HashMap<>();
    /**
     * Boundary sides that already logged a throw, so a band that throws on every change logs once per distinct
     * failure. A successful capture of that side clears its keys again.
     */
    private final Map<Tracked, Set<SideKey>> warnedThrows = new HashMap<>();
    /** Boundaries refused while the other side was not resident, waiting for that one readiness event. */
    private final Set<Tracked> waiting = new LinkedHashSet<>();
        /**
     * Chunks whose committed ownership moved and whose set has not been decided yet: when to ask again, and how often
     * it already was. The topology reports a connectivity change once, and a change that appears only because a
     * re-stamp dropped the evidence is reported by nobody, so the pass reports it here and keeps asking - from the
     * visit that reads the chunk's boundary and from this driver's own tick - until the set is decided.
     *
     * <p>Bounded by count, sized for a session coming home: that files one entry per chunk in a single sweep. An entry
     * ends when the set is decided, when the chunk stops being tracked, or when its attempts run out, and each of
     * those says so.
     */
    private final Map<Moved, MovedState> moved = new LinkedHashMap<>();
    private final ChunkReadiness readiness;
    /**
     * What this driver has seen since the server started: chunks it was told to track, boundaries it queued, and
     * bands it read or had refused. A server whose chain never gets an edge has to be able to say which of those
     * never happened, because a capture that is never attempted logs nothing at all.
     */
    private int observedTotal;
    private int queuedTotal;
    private int capturedTotal;
    private int refusedTotal;
    /** Visits whose boundary ended anything but RESOLVED, which is what leaves its component unresolved. */
    private int notResolvedTotal;
    /**
     * The statuses a boundary has ended with so far, so the first boundary of each kind is named at info. A server
     * whose sets never resolve has to say which refusal it is, and the per-boundary line is debug.
     */
    private final Set<Status> reportedStatuses = new HashSet<>();
    private long ticks;
    /** How many ticks apart the driver says it is alive and what it has seen. */
    static final int STATS_INTERVAL_TICKS = 100;

    public BorderBandCaptureDriver(BorderTopology topology, VanillaRuleRegistry rules) {
        this(topology, rules, BorderBandCaptureDriver::captureResident);
    }

    /**
     * The same driver with the capture supplied, which is the seam a measurement of the oracle path uses: the band
     * read is not what is being timed, so it is replaced. Package-private because the measurement lives beside this
     * class in the same package, so nothing wider has to be opened to reach it.
     */
    BorderBandCaptureDriver(BorderTopology topology, VanillaRuleRegistry rules, BandCapture capture) {
        this(topology, rules, capture, BorderBandCaptureDriver::resident);
    }

    BorderBandCaptureDriver(BorderTopology topology, VanillaRuleRegistry rules, BandCapture capture,
                            ChunkReadiness readiness) {
        this.readiness = Objects.requireNonNull(readiness);
        this.topology = Objects.requireNonNull(topology);
        this.rules = Objects.requireNonNull(rules);
        this.capture = Objects.requireNonNull(capture);
    }

    /** The one topology this driver captures into, so the claim path ranks against what was captured. */
    public BorderTopology topology() {
        return topology;
    }

    /** Starts tracking a chunk at a fresh revision and queues the boundaries that chunk takes part in. */
    public Revision observe(String dimension, int minY, int height, Chunk chunk) {
        observedTotal++;
        buildHeights.put(dimension, new BuildHeight(minY, height));
        var revision = topology.observe(dimension, minY, height, chunk);
        markDirty(dimension, chunk);
        return revision;
    }

    /** Stops tracking a chunk, so a boundary it was part of refuses again until both sides are re-observed. */
    public void retire(String dimension, Chunk chunk) {
        var sides = topology.boundaries(dimension, chunk);
        topology.retire(dimension, chunk);
        if (sides == null) {
            return;
        }
        for (var boundary : sides) {
            var tracked = new Tracked(dimension, boundary);
            queue.remove(tracked);
            logged.remove(tracked);
            moved.remove(new Moved(dimension, chunk));
            forgetBoundaryThrows(tracked);
        }
    }

    /**
     * Queues every boundary this chunk takes part in, for a change inside one of its bands or for a piston
     * proposal that touches it. Marking is idempotent: a boundary already queued is not queued twice.
     *
     * <p>This is the per-changed-block path, so the four boundaries come from the topology's tracked set rather than
     * from a fresh walk, and a chunk it does not track queues nothing: a boundary needs both sides tracked, and this
     * chunk is one of them.
     */
    public void markDirty(String dimension, Chunk chunk) {
        var sides = topology.boundaries(dimension, chunk);
        if (sides == null) {
            return;
        }
        for (var boundary : sides) {
            markDirty(dimension, boundary);
        }
    }

    /** Queues one boundary, when both of its sides are tracked. */
    public void markDirty(String dimension, Boundary boundary) {
        if (queued(dimension, boundary)) {
            queuedTotal++;
            topology.noteQueued(dimension, boundary);
        }
    }

    /** Whether this boundary is in the queue now, which needs both of its sides tracked. */
    private boolean queued(String dimension, Boundary boundary) {
        return topology.revision(dimension, boundary.first()) != null
                && topology.revision(dimension, boundary.second()) != null
                && queue.add(new Tracked(dimension, boundary));
    }

    /** Advances one tracked chunk's revision, so a capture of its bands is not skipped as already held. */
    public Revision revise(String dimension, Chunk chunk) {
        return topology.revise(dimension, chunk);
    }

    /**
     * Reads both sides of one boundary again after a refusal that changed nothing in the level. The capture skips a
     * side it already holds at the current revision, so a boundary refused by something other than the bands
     * themselves - a piston move that was still pending, and is not any more - is only read again when both sides
     * get a newer revision. Without this the refusal outlives its cause: the status stays {@code UNSUPPORTED} with
     * both bands holding summaries nobody will re-read.
     */
    public void recapture(String dimension, Boundary boundary) {
        for (var chunk : new Chunk[]{boundary.first(), boundary.second()}) {
            revise(dimension, chunk);
            // A re-stamp drops this chunk's side of all four of its boundaries, and a boundary left with a dropped side
            // and no mark never resolves again. Both chunks are marked, so every seam the re-read dropped is queued
            // again instead of waiting for a block change to notice it.
            markDirty(dimension, chunk);
        }
    }

    /** How many boundaries are waiting; a debug counter for the tick line. */
    public int queued() {
        return queue.size();
    }

    /** What this driver has seen since the server started, for a caller that has to say why nothing was captured. */
    public record Stats(int observed, int queued, int waiting, int captured, int refused, int notResolved,
                        long ticks) {
    }

    /** What this driver has seen since the server started. */
    public Stats stats() {
        return new Stats(observedTotal, queuedTotal, queue.size(), capturedTotal, refusedTotal, notResolvedTotal,
            ticks);
    }

    /**
     * Captures up to {@link #CAPTURES_PER_TICK} bands at the completed tick tail. Call from the server tick
     * end event, on the server thread, after the level's own work for this tick.
     */
    public void tick(MinecraftServer server) {
        ticks++;
        sweepOwnership();
        reaskMoved();
        retryWaiting(server);
        int budget = CAPTURES_PER_TICK;
        int captured = 0;
        int refused = 0;
        long started = System.nanoTime();
        var players = playerChunks(server);
        for (var next : nearestBatch(queue, Tracked::boundary, players, CAPTURES_PER_TICK)) {
            if (budget <= 0) {
                break;
            }
            queue.remove(next);
            var outcome = visit(server, next, budget);
            captured += outcome.captured;
            refused += outcome.refused;
            budget -= outcome.captured;
            // The budget ran out between a boundary's two sides: the entry is already out of the queue, and a side
            // that was never read leaves the boundary refused with nothing to mark it again. Put it back, at the
            // tail, so the next tick reads the side this one could not afford.
            if (!outcome.complete()) {
                queue.add(next);
                // The visit cleared this boundary's pending mark, and it is queued again: a round must not rank a
                // component whose seam this capture has only half read.
                topology.noteQueued(next.dimension(), next.boundary());
            }
        }
        capturedTotal += captured;
        refusedTotal += refused;
        if (captured > 0 || refused > 0) {
            CoWorldLog.debug("[redstone] bands captured count={} refused={} queued={} elapsed_us={}",
                    captured, refused, queue.size(), (System.nanoTime() - started) / 1_000L);
        }
        if (ticks % STATS_INTERVAL_TICKS == 0) {
            // Info, not debug: the jobs that need this line run the server at info, and a capture that is never
            // attempted writes nothing at all, so a chain that never resolves has to be able to tell "never ticked"
            // from "never queued" from "read and refused" from "read, accepted and still not resolved".
            CoWorldLog.info("[redstone] capture tick ticks={} observed={} queued_total={} queued={} waiting={}"
                    + " captured={} refused={} not_resolved={}",
                ticks, observedTotal, queuedTotal, queue.size(), waiting.size(), capturedTotal, refusedTotal,
                notResolvedTotal);
        }
    }

        /** One boundary's visit: what it spent, and whether both sides were considered rather than cut by the budget. */
    private record Outcome(int captured, int refused, boolean complete) {
    }

    /** The chunk each connected player stands in, which is what the drain order is measured from. */
    private static List<ChunkPos> playerChunks(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }
        var chunks = new ArrayList<ChunkPos>();
        for (var player : server.getPlayerList().getPlayers()) {
            chunks.add(player.chunkPosition());
        }
        return chunks;
    }

    /**
     * The next {@code count} entries to drain, nearest a player first, selected in one pass so the cost is one scan
     * per tick rather than one per capture. A 1000-entry queue at four captures a tick was four full scans a tick
     * before this; it is one now.
     */
    static <T> List<T> nearestBatch(Collection<T> entries, java.util.function.Function<T, Boundary> boundaryOf,
                                    List<ChunkPos> players, int count) {
        var batch = new ArrayList<T>(Math.min(count, entries.size()));
        var distances = new ArrayList<Long>(Math.min(count, entries.size()));
        for (var entry : entries) {
            if (players.isEmpty()) {
                if (batch.size() < count) {
                    batch.add(entry);
                }
                continue;
            }
            long distance = distance(boundaryOf.apply(entry), players);
            if (batch.size() == count && distance >= distances.get(distances.size() - 1)) {
                continue;
            }
            int at = batch.size();
            while (at > 0 && distances.get(at - 1) > distance) {
                at--;
            }
            if (batch.size() == count) {
                batch.remove(batch.size() - 1);
                distances.remove(distances.size() - 1);
            }
            batch.add(at, entry);
            distances.add(at, distance);
        }
        return batch;
    }

    private static long distance(Boundary boundary, List<ChunkPos> players) {
        long best = Long.MAX_VALUE;
        for (var player : players) {
            long dx = Math.abs((long) boundary.first().x() - player.x());
            long dz = Math.abs((long) boundary.first().z() - player.z());
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best;
    }

    static <T> T nearest(Collection<T> entries, java.util.function.Function<T, Boundary> boundaryOf,
                         List<ChunkPos> players) {
        var batch = nearestBatch(entries, boundaryOf, players, 1);
        return batch.isEmpty() ? null : batch.getFirst();
    }

    /**
     * Re-marks a refused boundary once, and only when the side that was missing is now resident. This is not a
     * retry loop: a boundary enters the waiting set once per refusal and leaves it on that readiness event or
     * when something else marks it, so a band the rules keep refusing cannot spin.
     */
    private void retryWaiting(MinecraftServer server) {
        if (waiting.isEmpty()) {
            return;
        }
        for (var iterator = waiting.iterator(); iterator.hasNext(); ) {
            var tracked = iterator.next();
            if (missingSide(server, tracked) == null) {
                iterator.remove();
                queue.add(tracked);
            }
        }
    }

    /** The side of this boundary that is not resident, or null when both are. */
    private Chunk missingSide(MinecraftServer server, Tracked tracked) {
        for (var chunk : new Chunk[]{tracked.boundary().first(), tracked.boundary().second()}) {
            if (!readiness.resident(server, tracked.dimension(), chunk)) {
                return chunk;
            }
        }
        return null;
    }

    static boolean resident(MinecraftServer server, String dimension, Chunk chunk) {
        if (server == null) {
            return true;
        }
        var level = level(server, dimension);
        return level != null && level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != null;
    }

    /**
     * Where the ledger's own count of committed ownership moves comes from. The number only changes when a commit does,
     * so a pass compares it instead of asking the ledger about every tracked chunk.
     */
    private java.util.function.LongSupplier commits = () -> 0L;
    /**
     * Where a boundary that was marked by an ownership move reports the set it belongs to, once it has been read at
     * the new generation. Without this the set a move left spanning owners is never decided, because nothing about the
     * boundary's connectivity changed for the topology to report.
     */
    private java.util.function.BiPredicate<String, Chunk> ownershipMoved = (dimension, chunk) -> true;

    /** Installs where a moved set is reported: the consolidation driver's own entry, wired at server start. */
    public void ownershipMoved(java.util.function.BiPredicate<String, Chunk> ownershipMoved) {
        this.ownershipMoved = Objects.requireNonNull(ownershipMoved);
    }

    /** One moved chunk: the entry is keyed by it and refreshed by a later move of the same chunk. */
    private record Moved(String dimension, Chunk chunk) {
        private Moved {
            Objects.requireNonNull(dimension);
            Objects.requireNonNull(chunk);
        }
    }

    /** When this moved chunk is reported again, and how often it already was. */
    private static final class MovedState {
        private long retryAt;
        private int attempts;

        private MovedState(long retryAt) {
            this.retryAt = retryAt;
        }
    }

    /** How many moved chunks may wait for a decision, and how long between reports, and how many reports. */
    /** Sized for a burst: a session coming home files one entry per chunk in a single sweep. */
    static final int MOVED_CAPACITY = 512;
    static final int MOVED_TICKS = 5;
    static final int MOVED_ATTEMPTS = 3;

    /**
     * Reports a moved chunk's set to whoever decides it, and answers whether it was decided. A driver that cannot
     * decide - the component not resolved, a member's generation not the ledger's, a member untracked - leaves the
     * entry in place, so the next visit or the next tick asks again.
     */
    private boolean reportMoved(String dimension, Chunk chunk) {
        try {
            return ownershipMoved.test(dimension, chunk);
        } catch (RuntimeException failure) {
            // The same answer the set-change listener gets: a throw is reported, not taken out of the tick.
            CoWorldLog.warn("[redstone] moved set listener failed dimension={} chunk={} error={}", dimension, chunk,
                failure.toString(), failure);
            return false;
        }
    }

    /** Asks again for every moved chunk that is due, and drops the ones that were decided or have run out of tries. */
    private void reaskMoved() {
        if (moved.isEmpty()) {
            return;
        }
        for (var entry : List.copyOf(moved.entrySet())) {
            var state = entry.getValue();
            if (ticks < state.retryAt) {
                continue;
            }
            if (reportMoved(entry.getKey().dimension(), entry.getKey().chunk())) {
                moved.remove(entry.getKey());
                continue;
            }
            // A component is usually unresolved because the pass has not read the boundary that dropped it yet, and
            // the capture queue is what settles that: the re-ask asks for the read rather than only waiting for the
            // queue, which is what the refusal path does on every retry.
            markDirty(entry.getKey().dimension(), entry.getKey().chunk());
            if (++state.attempts >= MOVED_ATTEMPTS) {
                moved.remove(entry.getKey());
                CoWorldLog.debug("[redstone] moved set undecided dimension={} chunk={} attempts={}",
                    entry.getKey().dimension(), entry.getKey().chunk(), state.attempts);
                continue;
            }
            state.retryAt = ticks + MOVED_TICKS;
        }
    }
    /** The count the last pass saw, so a commit since then is noticed once. */
    private long commitsSeen;

    /**
     * Installs the commit counter the pass watches: ownership can move with no block changing, so this is the one signal
     * that says a tracked chunk's committed generation may no longer be the one its bands were read under.
     */
    public void commits(java.util.function.LongSupplier commits) {
        this.commits = Objects.requireNonNull(commits);
        this.commitsSeen = commits.getAsLong();
    }

    /**
     * Re-stamps every tracked chunk whose committed generation moved since the last pass, and marks the boundaries that
     * re-stamp dropped.
     *
     * <p>Ownership moves without a block changing - a handover of a chunk nothing is building in, a session's chunks
     * coming home when it disconnects - and nothing in the level marks a boundary for that. Without this pass the
     * topology keeps the band the previous owner left and every decision about that chunk is refused as a stale sample,
     * and a chunk whose boundaries nothing else marks keeps that stale revision for the life of the server.
     *
     * <p>Bounded by the commits themselves: a pass over the tracked set runs once per committed ownership move, not once
     * per tick, and a chunk whose generation did not move pays two map lookups.
     */
    private void sweepOwnership() {
        long commits = this.commits.getAsLong();
        if (commits == commitsSeen) {
            return;
        }
        commitsSeen = commits;
        for (var dimension : topology.dimensions()) {
            for (var chunk : topology.trackedChunks(dimension)) {
                restamped(dimension, chunk);
            }
        }
    }

    /**
     * Re-stamps a side whose committed ownership moved, so both bands of a boundary are read under the generations the
     * ledger holds them at.
     *
     * <p>A revision is per chunk, so a re-stamp drops this chunk's side of all four of its boundaries, not only the
     * one this visit is reading. Every one of them is marked, exactly as a block change marks them: a boundary left
     * with a dropped side and no mark never resolves again, because nothing about it changed to mark it later. The
     * mark this visit takes for its own boundary is spent on the next pass, which finds both sides held and reads
     * nothing.
     */
    private Revision restamped(String dimension, Chunk chunk) {
        var before = topology.revision(dimension, chunk);
        var revision = topology.ownershipMoved(dimension, chunk);
        if (before != null && !before.equals(revision)) {
            var sides = topology.boundaries(dimension, chunk);
            if (sides != null) {
                for (var boundary : sides) {
                    markDirty(dimension, boundary);
                }
                // Filed per chunk, not per boundary, and whether or not a boundary was already queued: the report is
                // about the chunk, and a queued boundary is one more visit to report it from, not a reason to skip it.
                // A later move of the same chunk refreshes the entry rather than adding a second one.
                moved.put(new Moved(dimension, chunk), new MovedState(ticks + MOVED_TICKS));
                if (moved.size() > MOVED_CAPACITY) {
                    var oldest = moved.keySet().iterator().next();
                    moved.remove(oldest);
                    CoWorldLog.debug("[redstone] moved set not remembered dimension={} chunk={} capacity={}",
                        oldest.dimension(), oldest.chunk(), MOVED_CAPACITY);
                }
            }
        }
        return revision;
    }

    private Outcome visit(MinecraftServer server, Tracked tracked, int budget) {
        var dimension = tracked.dimension();
        var boundary = tracked.boundary();
        topology.noteVisited(dimension, boundary);
        var height = buildHeights.get(dimension);
        if (height == null) {
            return new Outcome(0, 0, true);
        }
        int captured = 0;
        int refused = 0;
        boolean complete = true;
        // Ownership moving is not a block change, so nothing in the level marked this boundary for it, and both sides
        // are re-stamped before either band is read. A side whose chunk moved owner still holds the band the previous
        // owner left here, and evaluating the fresh side beside it fires the connectivity change on a sample the
        // decision has to refuse: the side not yet re-stamped still carries its old generation, the change is spent on
        // that refusal, and the set the border joined is never held.
        for (var chunk : new Chunk[]{boundary.first(), boundary.second()}) {
            restamped(dimension, chunk);
        }
        for (var chunk : new Chunk[]{boundary.first(), boundary.second()}) {
            if (captured == budget) {
                complete = false;
                break;
            }
            var revision = topology.revision(dimension, chunk);
            if (revision == null) {
                // Not tracked yet, so this side cannot be read. The visit is not done: the boundary waits for
                // that side to be tracked instead of being dropped with no verdict at all.
                waiting.add(tracked);
                continue;
            }
            var held = topology.summary(dimension, boundary, chunk);
            if (held != null && held.revision().equals(revision)) {
                continue;
            }
            var summary = readCapture(server, new Request(dimension, height.minY(), height.height(), boundary,
                    chunk, revision, topology.identity()), tracked);
            captured++;
            if (summary.isEmpty()) {
                refused++;
                var reason = ResidentBorderBandCapture.lastRefusal();
                CoWorldLog.info("[redstone] band capture refused dimension={} boundary={} chunk={} reason={}",
                        dimension, boundary, chunk, reason);
                if (reason != null && reason.startsWith("resident:")) {
                    // This server cannot read the chunk's bands because the chunk is not loaded, and a chunk it
                    // cannot read must not stay tracked: every seam around it would keep no verdict and hold its
                    // whole component out of arbitration. Retiring it turns those seams into region edges, and
                    // the chunk is tracked again by its own load event.
                    retire(dimension, chunk);
                }
                if (missingSide(server, tracked) != null) {
                    waiting.add(tracked);
                }
                continue;
            }
            waiting.remove(tracked);
            // This side reads again, so its next throw has to report; the other side keeps its own record.
            forgetSideThrows(tracked, chunk);
            var accepted = topology.accept(summary.get());
            if (accepted == Status.STALE || accepted == Status.MISSING) {
                // The band was read at a revision that moved, or for a chunk that stopped being tracked, before
                // the accept. The side is dropped rather than stored, so this seam has no verdict and nothing
                // else marks it again: the component it cuts stays unresolved for the life of the server. Put
                // the entry back so the side is read again at the revision the topology now holds.
                var current = topology.revision(dimension, chunk);
                if (current != null && !current.equals(revision)) {
                    queue.add(tracked);
                    complete = false;
                }
            }
        }
        var status = topology.status(dimension, boundary);
        if (status == Status.RESOLVED) {
            // Either side can be the chunk that moved, so both are asked: the entry is filed per chunk, and a visit
            // that only looked at the first side reported nothing whenever the move was on the second.
            for (var side : new Chunk[]{boundary.first(), boundary.second()}) {
                if (moved.containsKey(new Moved(dimension, side)) && reportMoved(dimension, side)) {
                    moved.remove(new Moved(dimension, side));
                }
            }
        }
        if (status != Status.RESOLVED) {
            notResolvedTotal++;
            if (reportedStatuses.add(status)) {
                // Once per status for the life of this server: MISSING is a side that was never accepted, UNSUPPORTED
                // is a band or a seam the rules cannot read, STALE is a revision that moved. Info, because the jobs
                // that need it run at info and the per-boundary line below is debug.
                CoWorldLog.info("[redstone] band unresolved first status={} dimension={} boundary={}",
                        status, dimension, boundary);
            }
        }
        if (logged.put(tracked, status) != status) {
            CoWorldLog.debug("[redstone] band evaluated dimension={} boundary={} status={}", dimension, boundary, status);
        }
        return new Outcome(captured, refused, complete);
    }

    /**
     * One band read, with a capture that threw counted as a refusal. A band is read at the completed tick tail, so an
     * exception escaping it takes the whole server down; a cell whose facts cannot be read is a refusal of that
     * boundary, which is the same outcome the capture asks for with an empty answer. A throw also lands in the
     * captured and refused counters, so it spends capture budget like a refusal and a band that throws cannot starve
     * the rest of the queue. One warn line per boundary, side, exception class and mod frame with its line, because a
     * band that throws on every change would otherwise log on every tick.
     */
    private Optional<Summary> readCapture(MinecraftServer server, Request request, Tracked tracked) {
        // The refusal reason is per capture, not per thread: a capture that answers nothing of its own leaves the last
        // one behind, and a stale "resident:" would retire a chunk this refusal had nothing to do with.
        ResidentBorderBandCapture.clearRefusal();
        try {
            return capture.capture(server, request, rules.tokens());
        } catch (RuntimeException unreadable) {
            if (recordsFirstThrow(tracked, request.chunk(), unreadable)) {
                CoWorldLog.warn("[redstone] band capture threw dimension={} boundary={} chunk={} error={}",
                        request.dimension(), request.boundary(), request.chunk(), unreadable.toString(), unreadable);
            }
            return Optional.empty();
        }
    }

    /**
     * Whether this is the first throw of its kind for this boundary side, which is what decides the warn line. The key
     * carries the first mod frame as well as the exception class, so a new distinct failure of the same class still
     * reports once; without that a permanently loaded chunk could hide a second defect forever.
     */
    boolean recordsFirstThrow(Tracked tracked, Chunk chunk, RuntimeException thrown) {
        return warnedThrows.computeIfAbsent(tracked, ignored -> new HashSet<>())
                .add(new SideKey(chunk, thrown.getClass(), modFrame(thrown)));
    }

    /** How many distinct failures this boundary has on record, which is what decides the next warn line. */
    int distinctThrows(Tracked tracked) {
        var keys = warnedThrows.get(tracked);
        return keys == null ? 0 : keys.size();
    }

    /**
     * Drops one side's record, so a side that reads again reports its next throw. Only that side: the other side of
     * the same boundary can still be failing, and clearing it too would let a readable neighbour turn a permanent
     * failure into a warn line on every tick.
     */
    void forgetSideThrows(Tracked tracked, Chunk chunk) {
        var keys = warnedThrows.get(tracked);
        if (keys == null) {
            return;
        }
        keys.removeIf(key -> key.chunk().equals(chunk));
        if (keys.isEmpty()) {
            warnedThrows.remove(tracked);
        }
    }

    /** Drops a retired boundary's throw bookkeeping, so nothing is left behind for a chunk nobody tracks. */
    void forgetBoundaryThrows(Tracked tracked) {
        warnedThrows.remove(tracked);
    }

    /**
     * Where the throw came from: the frame that threw, plus the first frame inside this mod as the fallback identity.
     * Both matter, because a throw from a vanilla method reached through two different mod call sites is two faults.
     */
    private static String modFrame(RuntimeException thrown) {
        var frames = thrown.getStackTrace();
        var top = frames.length == 0 ? "" : frame(frames[0]);
        for (var frame : frames) {
            if (frame.getClassName().startsWith("gladiatorsarius.coworld")) {
                var mod = frame(frame);
                return mod.equals(top) ? mod : top + "|" + mod;
            }
        }
        return top;
    }

    private static String frame(StackTraceElement frame) {
        return frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber();
    }

    /** Whether a requested band is the band the resident capture can actually read. */
    static boolean bandMatchesLevel(int minY, int height, int levelMinY, int levelHeight) {
        return minY == levelMinY && height == levelHeight;
    }

    /**
     * The resident capture: the level of that dimension, its resident chunk, and the band with its facts,
     * under a tail proof that re-checks the thread, the game time, the chunk identity and the revision.
     */
    static Optional<Summary> captureResident(MinecraftServer server, Request request, BandTokens tokens) {
        var level = level(server, request.dimension());
        if (level == null) {
            ResidentBorderBandCapture.noteRefusal("level: the server has no level for this dimension");
            return Optional.empty();
        }
        if (!bandMatchesLevel(request.minY(), request.height(), level.getMinY(), level.getHeight())) {
            // The resident capture always reads the level's whole column, so a band of another height would
            // produce a summary the index rejects. Refuse it here rather than publish a summary nobody can use.
            CoWorldLog.warn("[redstone] band refused dimension={} min_y={} height={} level_min_y={} level_height={}",
                    request.dimension(), request.minY(), request.height(), level.getMinY(), level.getHeight());
            return Optional.empty();
        }
        var target = level.getChunkSource().getChunkNow(request.chunk().x(), request.chunk().z());
        if (target == null) {
            ResidentBorderBandCapture.noteRefusal("resident: the chunk is not loaded on this server");
            return Optional.empty();
        }
        var residentRequest = new ResidentBorderBandCapture.Request(request.dimension(), request.boundary(),
                request.chunk(), request.revision(), request.rules(), level.getGameTime());
        var facts = new VanillaBandFacts(target, tokens::resolve);
        // The proposal a pending piston move proved for this boundary rides with the capture, which is the only way
        // the evaluation of a held boundary gets the move beside both bands once the hold releases it.
        var proposals = PistonProposalHold.proposalsFor(request.dimension(), request.boundary());
        var verdict = PistonMoveDeferral.verdict(request.dimension(), request.boundary(), level.getGameTime());
        if (verdict != null) {
            CoWorldLog.debug("[redstone] piston move verdict boundary={} outcome={} proposals={}",
                request.boundary(), verdict, proposals.size());
        }
        return ResidentBorderBandCapture.captureAtTickTail(level, target, residentRequest,
                proof -> verifies(level, target, residentRequest, proof), tokens, facts, proposals);
    }

    private static boolean verifies(ServerLevel level, LevelChunk target, ResidentBorderBandCapture.Request request,
                                    ResidentBorderBandCapture.Request proof) {
        return proof == request && level.getServer().isSameThread() && level.getGameTime() == request.completedGameTime()
                && target.getLevel() == level
                && level.getChunkSource().getChunkNow(request.chunk().x(), request.chunk().z()) == target;
    }

    private static ServerLevel level(MinecraftServer server, String dimension) {
        var key = ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimension));
        return server.getLevel(key);
    }
}
