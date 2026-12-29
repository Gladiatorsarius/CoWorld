package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.common.types.TransferUnit;
import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.log.CoWorldLog;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Facts;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Won;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Whether a won claim may still be handed over when the stop arrives.
 *
 * <p>A win is evidence from the tick it was ranked on, and time passes before a stop is requested. Eligibility is
 * therefore decided again, against the sample the offer won on and the facts the server holds now: every member
 * must still recheck for this exact destination, and no member may be occupied by an unmodded player unless the
 * distance exception releases it. Anything unproven answers no, because a handover that should have been refused
 * is worse than one that never happened.
 *
 * <p>The distance exception is the documented one in docs/handover.md: an occupied member stops pinning the unit
 * once the old owner's player has moved strictly farther than the configured release distance from it, measured in
 * chunks from that old owner and never the incoming one. Every occupied member has to qualify. No committed owner,
 * the real server as owner, an owner without a position in this dimension, or one member inside the distance all
 * keep the unit pinned.
 *
 * <p>Server thread only, like the ledger and the topology it reads.
 */
public final class ClaimEligibility implements HandoverCoordinator.StopEligibility {
    /** How many recent wins are kept. A stop is requested within a handover attempt's lifetime, not indefinitely. */
    private static final int RETAINED_WINS = 64;

    private final BorderTopology topology;
    private final OwnershipLedger ledger;
    private final ClaimArbiter arbiter;
    private final Supplier<Facts> facts;
    private final Map<Long, Won> won = new LinkedHashMap<>();
    private final Map<Identifier, LedgerBackedArbitration> views = new HashMap<>();

    public ClaimEligibility(BorderTopology topology, OwnershipLedger ledger, ClaimArbiter arbiter,
                            Supplier<Facts> facts) {
        this.topology = Objects.requireNonNull(topology);
        this.ledger = Objects.requireNonNull(ledger);
        this.arbiter = Objects.requireNonNull(arbiter);
        this.facts = Objects.requireNonNull(facts);
    }

    /** Remembers this round's wins, keeping only the most recent ones. */
    public void remember(List<Won> wins) {
        for (var win : wins) {
            won.put(win.offer().id(), win);
        }
        while (won.size() > RETAINED_WINS) {
            var oldest = won.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    @Override
    public boolean stillEligible(Offer offer) {
        if (offer == null) {
            return false;
        }
        var win = won.get(offer.id());
        if (win == null) {
            return false;
        }
        var current = facts.get();
        if (current == null) {
            return false;
        }
        // A destination whose child stopped after the round is not a destination any more, so the attempt aborts
        // instead of handing a unit to a child that cannot install it.
        if (offer.destination() instanceof OwnershipLedger.SubServer destination
                && current.candidates().stream().noneMatch(candidate -> destination.sessionId().equals(candidate.sessionId()))) {
            return false;
        }
        var unit = win.sample().unit();
        var view = view(unit.dimension());
        if (view == null) {
            return false;
        }
        if (!occupiedMembersReleased(unit, current)) {
            return false;
        }
        for (var member : unit.chunks()) {
            if (!view.recheck(member, win.sample(), offer)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The occupied-chunk rule and its one routine exception, decided against the facts the server holds now.
     *
     * <p>The old owner is read from the ledger, not from the sample: it is the committed owner the exception
     * measures from, and it has to be the one sub-server owning every member.
     */
    boolean occupiedMembersReleased(TransferUnit unit, Facts current) {
        var occupied = new ArrayList<ChunkPos>();
        for (var member : unit.chunks()) {
            if (current.occupiedByVanillaPlayer(unit, member)) {
                occupied.add(member);
            }
        }
        if (occupied.isEmpty()) {
            return true;
        }
        var owner = committedOwner(unit);
        if (owner == null) {
            return false;
        }
        var position = current.ownerPosition(owner);
        int threshold = arbiter.occupiedReleaseDistance();
        if (!releasedByDistance(unit, occupied, owner, position, threshold)) {
            return false;
        }
        CoWorldLog.debug("[ownership] occupied release distance={} threshold={} members={}",
            farthest(occupied, position), threshold, occupied.size());
        return true;
    }

    /**
     * Whether the old owner's player has moved strictly beyond the release distance from every occupied member.
     * Unproven answers do not release: no owner, no position, another dimension, or one member inside the
     * distance keeps the unit pinned.
     */
    static boolean releasedByDistance(TransferUnit unit, List<ChunkPos> occupied, UUID ownerSession,
                                      ClaimArbiter.Position ownerPosition, int distance) {
        if (unit == null || occupied == null || occupied.isEmpty() || ownerSession == null || ownerPosition == null
                || distance <= 0) {
            return false;
        }
        if (!unit.dimension().equals(ownerPosition.dimension())) {
            return false;
        }
        for (var member : occupied) {
            if (member == null || !unit.chunks().contains(member)
                    || !ClaimArbiter.movedBeyond(member, ownerPosition, distance)) {
                return false;
            }
        }
        return true;
    }

    private static long farthest(List<ChunkPos> occupied, ClaimArbiter.Position ownerPosition) {
        long farthest = 0;
        for (var member : occupied) {
            farthest = Math.max(farthest, ClaimArbiter.chunkDistance(member, ownerPosition));
        }
        return farthest;
    }

    /**
     * The one committed sub-server owner of the whole unit, or null when any member is server-owned or the members
     * disagree. The real server has no owner-player position, so it cannot qualify through this exception.
     */
    private UUID committedOwner(TransferUnit unit) {
        UUID owner = null;
        for (var member : unit.chunks()) {
            if (!(ledger.ownership(unit.dimension(), member).owner() instanceof OwnershipLedger.SubServer subServer)) {
                return null;
            }
            if (owner == null) {
                owner = subServer.sessionId();
            } else if (!owner.equals(subServer.sessionId())) {
                return null;
            }
        }
        return owner;
    }

    /** Forgets a win once its attempt ended, so a later offer id cannot be answered from stale evidence. */
    public void forget(long offerId) {
        won.remove(offerId);
    }

    private LedgerBackedArbitration view(Identifier dimension) {
        if (views.containsKey(dimension)) {
            return views.get(dimension);
        }
        RedstoneSetGraph graph = topology.graph(dimension.toString());
        if (graph == null) {
            return null;
        }
        var view = new LedgerBackedArbitration(dimension, graph, ledger, arbiter);
        views.put(dimension, view);
        return view;
    }

    /** The members of a won unit, for a caller that wants to report what it checked. */
    public static List<ChunkPos> members(Won win) {
        return List.copyOf(win.sample().unit().chunks());
    }
}
