package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Claimant;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter.Position;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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

    private final List<Standing> standing;
    private final OwnershipSessions sessions;
    private final SessionReadiness readiness;
    private final int radius;

    public LiveClaimFacts(List<Standing> standing, OwnershipSessions sessions, SessionReadiness readiness,
                          int radius) {
        this.standing = List.copyOf(standing);
        this.sessions = Objects.requireNonNull(sessions);
        this.readiness = Objects.requireNonNull(readiness);
        this.radius = radius;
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
            candidates.add(new Claimant(session, player.playerId(),
                    new Position(player.dimension(), player.x(), player.z()), radius, true, true));
        }
        return List.copyOf(candidates);
    }

    @Override
    public boolean caughtUp(UUID sessionId, TransferUnit unit) {
        return readiness.caughtUp(sessionId, unit);
    }

    @Override
    public boolean occupiedByVanillaPlayer(TransferUnit unit, ChunkPos member) {
        for (var player : standing) {
            if (player.modded() || !player.dimension().equals(unit.dimension())) {
                continue;
            }
            if (((int) Math.floor(player.x())) >> 4 == member.x()
                    && ((int) Math.floor(player.z())) >> 4 == member.z()) {
                return true;
            }
        }
        return false;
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
