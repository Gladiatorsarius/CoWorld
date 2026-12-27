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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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
 * <p>The capture budget bounds the work one tick may spend on borders. The queue is drained in insertion
 * order, and a boundary whose capture is refused is dropped instead of retried: the next change in either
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

    private record Tracked(String dimension, Boundary boundary) {
        private Tracked {
            Objects.requireNonNull(dimension);
            Objects.requireNonNull(boundary);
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

    public BorderBandCaptureDriver(BorderTopology topology, VanillaRuleRegistry rules) {
        this(topology, rules, BorderBandCaptureDriver::captureResident);
    }

    BorderBandCaptureDriver(BorderTopology topology, VanillaRuleRegistry rules, BandCapture capture) {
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
        buildHeights.put(dimension, new BuildHeight(minY, height));
        var revision = topology.observe(dimension, minY, height, chunk);
        markDirty(dimension, chunk);
        return revision;
    }

    /** Stops tracking a chunk, so a boundary it was part of refuses again until both sides are re-observed. */
    public void retire(String dimension, Chunk chunk) {
        topology.retire(dimension, chunk);
        for (var boundary : Boundary.around(chunk)) {
            var tracked = new Tracked(dimension, boundary);
            queue.remove(tracked);
            logged.remove(tracked);
        }
    }

    /**
     * Queues every boundary this chunk takes part in, for a change inside one of its bands or for a piston
     * proposal that touches it. Marking is idempotent: a boundary already queued is not queued twice.
     */
    public void markDirty(String dimension, Chunk chunk) {
        for (var boundary : Boundary.around(chunk)) {
            markDirty(dimension, boundary);
        }
    }

    /** Queues one boundary, when both of its sides are tracked. */
    public void markDirty(String dimension, Boundary boundary) {
        if (topology.revision(dimension, boundary.first()) != null
                && topology.revision(dimension, boundary.second()) != null) {
            queue.add(new Tracked(dimension, boundary));
        }
    }

    /** How many boundaries are waiting; a debug counter for the tick line. */
    public int queued() {
        return queue.size();
    }

    /**
     * Captures up to {@link #CAPTURES_PER_TICK} bands at the completed tick tail. Call from the server tick
     * end event, on the server thread, after the level's own work for this tick.
     */
    public void tick(MinecraftServer server) {
        int budget = CAPTURES_PER_TICK;
        int captured = 0;
        int refused = 0;
        long started = System.nanoTime();
        while (budget > 0 && !queue.isEmpty()) {
            var next = queue.iterator().next();
            queue.remove(next);
            var outcome = visit(server, next, budget);
            captured += outcome.captured;
            refused += outcome.refused;
            budget -= outcome.captured;
        }
        if (captured > 0 || refused > 0) {
            CoWorldLog.debug("[redstone] bands captured count={} refused={} queued={} elapsed_us={}",
                    captured, refused, queue.size(), (System.nanoTime() - started) / 1_000L);
        }
    }

    private record Outcome(int captured, int refused) {
    }

    private Outcome visit(MinecraftServer server, Tracked tracked, int budget) {
        var dimension = tracked.dimension();
        var boundary = tracked.boundary();
        var height = buildHeights.get(dimension);
        if (height == null) {
            return new Outcome(0, 0);
        }
        int captured = 0;
        int refused = 0;
        for (var chunk : new Chunk[]{boundary.first(), boundary.second()}) {
            if (captured == budget) {
                break;
            }
            var revision = topology.revision(dimension, chunk);
            if (revision == null) {
                continue;
            }
            var held = topology.summary(dimension, boundary, chunk);
            if (held != null && held.revision().equals(revision)) {
                continue;
            }
            var summary = capture.capture(server, new Request(dimension, height.minY(), height.height(), boundary,
                    chunk, revision, topology.identity()), rules.tokens());
            captured++;
            if (summary.isEmpty()) {
                refused++;
                CoWorldLog.debug("[redstone] band capture refused dimension={} boundary={} chunk={}",
                        dimension, boundary, chunk);
                continue;
            }
            topology.accept(summary.get());
        }
        var status = topology.status(dimension, boundary);
        if (logged.put(tracked, status) != status) {
            CoWorldLog.debug("[redstone] band evaluated dimension={} boundary={} status={}", dimension, boundary, status);
        }
        return new Outcome(captured, refused);
    }

    /**
     * The resident capture: the level of that dimension, its resident chunk, and the band with its facts,
     * under a tail proof that re-checks the thread, the game time, the chunk identity and the revision.
     */
    static Optional<Summary> captureResident(MinecraftServer server, Request request, BandTokens tokens) {
        var level = level(server, request.dimension());
        if (level == null) {
            return Optional.empty();
        }
        var target = level.getChunkSource().getChunkNow(request.chunk().x(), request.chunk().z());
        if (target == null) {
            return Optional.empty();
        }
        var residentRequest = new ResidentBorderBandCapture.Request(request.dimension(), request.boundary(),
                request.chunk(), request.revision(), request.rules(), level.getGameTime());
        var facts = new VanillaBandFacts(target, tokens::resolve);
        return ResidentBorderBandCapture.captureAtTickTail(level, target, residentRequest,
                proof -> verifies(level, target, residentRequest, proof), tokens, facts);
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
