package gladiatorsarius.coworld.server.redstone.capture;

import gladiatorsarius.coworld.common.config.CoWorldDefaults;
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

    /**
     * The claim square this driver tracks for, in chunks, from the server config. A band is only ever captured so a
     * claim round can rank the unit it belongs to, and a round samples the square around a standing player, so a chunk
     * outside that square is tracked by nobody and its two full-height band summaries are memory spent for nothing.
     */
    private int claimRadius = CoWorldDefaults.REDSTONE_CLAIM_RADIUS_CHUNKS;

    /** How many ticks apart the loaded chunks near a player are picked up, so a square entered late is still tracked. */
    static final int OBSERVE_INTERVAL_TICKS = 20;

    /** Sets the claim square this driver tracks for, from the same config the claim round ranks with. */
    public void claimRadius(int chunks) {
        this.claimRadius = Math.max(0, chunks);
    }

    /**
     * Whether this chunk is close enough to a standing player to be worth tracking: the claim square plus one ring,
     * which is the margin a boundary needs both of its sides tracked to be captured at all.
     */
    public boolean nearPlayer(ServerLevel level, Chunk chunk) {
        if (level == null || chunk == null) return false;
        int radius = claimRadius + 1;
        for (var player : level.players()) {
            if (withinSquare(player.chunkPosition(), chunk, radius)) return true;
        }
        return false;
    }

    /** Whether a chunk lies in the square of that radius around a player's chunk, measured per axis like a claim. */
    static boolean withinSquare(ChunkPos centre, Chunk chunk, int radius) {
        if (centre == null || chunk == null || radius < 0) return false;
        return Math.abs(centre.x() - chunk.x()) <= radius && Math.abs(centre.z() - chunk.z()) <= radius;
    }

    /**
     * Picks up the loaded chunks inside a standing player's square that nothing observed, on a cadence. A chunk is
     * observed by its own load event, but a chunk loaded before its player arrived, or a square a player walked into,
     * was loaded when this driver was tracking somewhere else: without this the square would stay untracked and its
     * units would never be ranked.
     */
    private void observeNearPlayers(MinecraftServer server) {
        if (server == null || claimRadius < 0) return;
        int radius = claimRadius + 1;
        for (var level : server.getAllLevels()) {
            String dimension = level.dimension().identifier().toString();
            for (var player : level.players()) {
                var centre = player.chunkPosition();
                for (int x = centre.x() - radius; x <= centre.x() + radius; x++) {
                    for (int z = centre.z() - radius; z <= centre.z() + radius; z++) {
                        if (topology.revision(dimension, new Chunk(x, z)) != null) continue;
                        if (level.getChunkSource().getChunkNow(x, z) == null) continue;
                        observe(dimension, level.getMinY(), level.getHeight(), new Chunk(x, z));
                    }
                }
            }
        }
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
        if (topology.revision(dimension, boundary.first()) != null
                && topology.revision(dimension, boundary.second()) != null) {
            if (queue.add(new Tracked(dimension, boundary))) {
                queuedTotal++;
                topology.noteQueued(dimension, boundary);
            }
        }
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
        revise(dimension, boundary.first());
        revise(dimension, boundary.second());
        markDirty(dimension, boundary);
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
        if (ticks % OBSERVE_INTERVAL_TICKS == 0) {
            observeNearPlayers(server);
        }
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
     * The queue entry to drain next: the one nearest a player's chunk, and the first inserted among equals. With no
     * player to measure from, the queue keeps its insertion order, so a server with nobody on it drains exactly as
     * it did before.
     */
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
