package gladiatorsarius.coworld.server.ownership;

import gladiatorsarius.coworld.server.arbitration.ClaimArbiter;
import gladiatorsarius.coworld.server.arbitration.LedgerBackedArbitration;
import gladiatorsarius.coworld.server.handover.HandoverCoordinator;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Facts;
import gladiatorsarius.coworld.server.ownership.ClaimRounds.Won;
import gladiatorsarius.coworld.server.ownership.OwnershipLedger.Offer;
import gladiatorsarius.coworld.server.redstone.BorderTopology;
import gladiatorsarius.coworld.server.redstone.RedstoneSetGraph;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Whether a won claim may still be handed over when the stop arrives.
 *
 * <p>A win is evidence from the tick it was ranked on, and time passes before a stop is requested. Eligibility is
 * therefore decided again, against the sample the offer won on and the facts the server holds now: every member
 * must still recheck for this exact destination, and no member may be occupied by an unmodded player. Anything
 * unproven answers no, because a handover that should have been refused is worse than one that never happened.
 *
 * <p>The distance-release exception for an occupied member is not implemented here; an occupied member refuses.
 * That is the conservative half of the rule in docs/redstone.md, and the exception is its own change.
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
        var unit = win.sample().unit();
        for (var member : unit.chunks()) {
            if (current.occupiedByVanillaPlayer(unit, member)) {
                return false;
            }
        }
        var view = view(unit.dimension());
        if (view == null) {
            return false;
        }
        for (var member : unit.chunks()) {
            if (!view.recheck(member, win.sample(), offer)) {
                return false;
            }
        }
        return true;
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
