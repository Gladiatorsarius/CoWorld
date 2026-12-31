package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.config.OffloadLevel;
import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.handshake.SessionManager;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * The claim facts a running server can answer: who is standing where, which session stands behind them, whether
 * that session is caught up, and whether an unmodded player occupies a member.
 *
 * <p>The caller samples the standing players once per tick and hands them over, so every unit in one round is
 * ranked against the same positions. A player with a bound session is a candidate; a player without one is
 * unmodded, and an unmodded player standing in a member pins the unit for routine handover.
 *
 * <p>Server thread only, like the ledger and the topology it reads.
 */
public final class LiveClaimFacts implements ClaimRounds.Facts {
    /** One standing player, as the caller sampled it for this tick. */
    public interface Standing {
        UUID playerId();

        Identifier dimension();

        double x();

        double z();

        /** Whether this player joined with the mod, so the ownership spine knows a session for it. */
        boolean modded();
    }

    /**
     * The reach one session's candidates get. It is sampled per session because the ownership radius it starts from
     * shrinks with the TPS guard's reduction, so a single number for the whole round would keep claiming the radius
     * the session was accepted with.
     */
    @FunctionalInterface
    public interface ClaimRadius {
        int radiusOf(UUID sessionId);

        /**
         * How far this session's sub-server has fallen below {@code min_subserver_tps}, in chunks of reduction. A
         * session with no reduction is at or above its floor, and {@code offload_level=maximum} takes nothing new away
         * from itself once a window failed.
         */
        default int reductionOf(UUID sessionId) {
            return 0;
        }
    }

    /**
     * The reach a running server uses: the session's effective ownership radius, capped by the redstone claim reach,
     * so a reduction really shrinks what the session may claim next and a reach of zero claims nothing. A player with
     * no accepted session is never a candidate, so the configured value only answers for a session this manager does
     * not know.
     */
    public static ClaimRadius effective(SessionManager sessions, int claimRadiusChunks) {
        Objects.requireNonNull(sessions, "sessions");
        if (claimRadiusChunks < 0) throw new IllegalArgumentException("negative claim radius");
        return new ClaimRadius() {
            @Override
            public int radiusOf(UUID sessionId) {
                var accepted = sessions.session(sessionId);
                return accepted == null ? claimRadiusChunks
                    : Math.max(0, Math.min(claimRadiusChunks, accepted.requestedRadius()));
            }

            @Override
            public int reductionOf(UUID sessionId) {
                var accepted = sessions.session(sessionId);
                return accepted == null ? 0 : accepted.reduction();
            }
        };
    }

    private final List<Standing> standing;
    private final OwnershipSessions sessions;
    private final SessionReadiness readiness;
    private final ClaimRadius radius;
    private final ChildLiveness liveness;
    private final OffloadLevel level;
    private final ClaimPing ping;

    /**
     * Whether a session's client has attested a running child. The real server cannot see the child, which links to the
     * client, so an unattested session is not a candidate: a claim that wins for a child that is not up would hand a
     * unit to nobody.
     */
    @FunctionalInterface
    public interface ChildLiveness {
        boolean running(UUID sessionId);
    }

    /**
     * Whether a session's latest completed post-Accept ping sample is at or below {@code max_ping}. A session with no
     * completed sample answers no: an unmeasured ping is not evidence of a clear one, and only a clear one may carry
     * chunks away from its own player (docs/configs.md {@code offload_level}).
     */
    @FunctionalInterface
    public interface ClaimPing {
        boolean atOrBelowCap(UUID sessionId);
    }

    /**
     * The chunk each unmodded player stands in, per dimension, built on the first member the round asks about.
     * A round asks this for every member of every unit, so scanning the standing players per member was the round
     * paying once per chunk for an answer that only the players decide.
     */
    private Map<Identifier, Set<Long>> unmoddedChunks;

    /**
     * One modded session's square, per dimension, built on the first unit the round asks about. A round asks whether
     * every unit of every dimension is away from every session, so scanning the standing players per unit was the
     * round paying once per unit for an answer that only the players decide.
     */
    private Map<Identifier, List<Square>> moddedSquares;

    /** One standing session's claim square: where its player is, and the reach it may claim with. */
    private record Square(Position position, int radius) {}

    /** The facts of a server at {@code offload_level=default}: nothing may claim a unit away from its own player. */
    public LiveClaimFacts(List<Standing> standing, OwnershipSessions sessions, SessionReadiness readiness,
                          ClaimRadius radius, ChildLiveness liveness) {
        this(standing, sessions, readiness, radius, liveness, OffloadLevel.DEFAULT, sessionId -> false);
    }

    public LiveClaimFacts(List<Standing> standing, OwnershipSessions sessions, SessionReadiness readiness,
                          ClaimRadius radius, ChildLiveness liveness, OffloadLevel level, ClaimPing ping) {
        this.standing = List.copyOf(standing);
        this.sessions = Objects.requireNonNull(sessions);
        this.readiness = Objects.requireNonNull(readiness);
        this.radius = Objects.requireNonNull(radius, "radius");
        this.liveness = Objects.requireNonNull(liveness, "liveness");
        this.level = Objects.requireNonNull(level, "level");
        this.ping = Objects.requireNonNull(ping, "ping");
    }

    @Override
    public List<Claimant> candidates() {
        var candidates = new ArrayList<Claimant>(standing.size());
        for (var player : standing) {
            if (!player.modded()) {
                continue;
            }
            var session = sessions.session(player.playerId());
            if (session == null) {
                continue;
            }
            if (!liveness.running(session)) {
                continue;
            }
            candidates.add(new Claimant(session, player.playerId(),
                    new Position(player.dimension(), player.x(), player.z()), radius.radiusOf(session), true, true));
        }
        return List.copyOf(candidates);
    }

    @Override
    public boolean caughtUp(UUID sessionId, TransferUnit unit) {
        return readiness.caughtUp(sessionId, unit);
    }

    @Override
    public boolean admitted(UUID sessionId) {
        return readiness.admitted(sessionId);
    }

    @Override
    public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
        var chunks = unmoddedChunks().get(unit.dimension());
        return chunks != null && chunks.contains(member.pack());
    }

    /**
     * Whether this unit lies outside every modded session's square. A player without the mod does not narrow it: the
     * chunks loaded around that player are exactly the far chunks {@code offload_level=maximum} may hand out, while the
     * one chunk the player stands in stays pinned by the occupied-chunk rule.
     *
     * <p>Only {@code maximum} asks this at all: at {@code default} no claim may leave a session's own square, so the
     * answer is no before any player is read. A player is modded exactly when the ownership spine knows a session for
     * it, which is the one lookup this makes per player.
     */
    @Override
    public boolean awayFromEverySession(TransferUnit unit) {
        Objects.requireNonNull(unit, "unit");
        if (level != OffloadLevel.MAXIMUM) return false;
        var squares = moddedSquares().get(unit.dimension());
        if (squares == null) return true;
        for (var square : squares) {
            if (ClaimArbiter.requests(unit, square.position(), square.radius())) return false;
        }
        return true;
    }

    /**
     * Whether this session may simulate chunks away from itself: the configured level has to be {@code maximum}, the
     * latest completed ping sample has to be at or below {@code max_ping}, and no TPS window may have failed. A child
     * that fell below {@code min_subserver_tps} takes nothing new, which is its own TPS floor.
     */
    @Override
    public boolean mayClaimAway(UUID sessionId) {
        if (level != OffloadLevel.MAXIMUM || sessionId == null || !ping.atOrBelowCap(sessionId)) return false;
        return sessions.player(sessionId) != null && radius.reductionOf(sessionId) == 0;
    }

    private Map<Identifier, List<Square>> moddedSquares() {
        var built = moddedSquares;
        if (built != null) {
            return built;
        }
        var byDimension = new HashMap<Identifier, List<Square>>();
        for (var player : standing) {
            var session = sessions.session(player.playerId());
            if (session == null) continue;
            byDimension.computeIfAbsent(player.dimension(), ignored -> new ArrayList<>())
                .add(new Square(new Position(player.dimension(), player.x(), player.z()), radius.radiusOf(session)));
        }
        moddedSquares = byDimension;
        return byDimension;
    }

    private Map<Identifier, Set<Long>> unmoddedChunks() {
        var built = unmoddedChunks;
        if (built != null) {
            return built;
        }
        var byDimension = new HashMap<Identifier, Set<Long>>();
        for (var player : standing) {
            if (player.modded()) {
                continue;
            }
            byDimension.computeIfAbsent(player.dimension(), ignored -> new HashSet<>())
                .add(ChunkPos.pack(((int) Math.floor(player.x())) >> 4, ((int) Math.floor(player.z())) >> 4));
        }
        unmoddedChunks = byDimension;
        return byDimension;
    }

    @Override
    public Position ownerPosition(UUID sessionId) {
        var playerId = sessions.player(sessionId);
        if (playerId == null) {
            return null;
        }
        for (var player : standing) {
            if (player.playerId().equals(playerId)) {
                return new Position(player.dimension(), player.x(), player.z());
            }
        }
        return null;
    }
}
