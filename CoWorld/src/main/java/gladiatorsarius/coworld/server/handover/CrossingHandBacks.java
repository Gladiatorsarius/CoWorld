package gladiatorsarius.coworld.server.handover;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;
import gladiatorsarius.coworld.server.playerborder.PlayerBorderMoves;

/**
 * The units a player crossing leaves go back to the real server.
 *
 * <p>The crossing is the border authority's decision and the feed hands each one on once; this only pairs the session
 * behind the player with the units the player left and starts the attempt for each. A unit the player <em>enters</em> is
 * not touched here: it goes to the claim round, which already ranks every tracked seed, and starting a hand-back for it
 * would move a unit the player is standing in.
 *
 * <p>Server thread only, and one seam on purpose: the rule about which moves start an attempt lives here so it can be
 * exercised without a live player crossing a live border.
 */
public final class CrossingHandBacks {
	/** What one crossing started, and how many of its moves were left to the claim round. */
	public record Started(List<Long> attempts, int entered) {
		public Started {
			attempts = List.copyOf(attempts);
			if (entered < 0) throw new IllegalArgumentException("negative entered count");
		}

		public int begun() {
			return attempts.size();
		}
	}

	private CrossingHandBacks() {
	}

	/** Start one attempt per unit the player left, from the session that owns them. */
	public static Started start(HandoverCoordinator handovers, OwnershipLedger.SubServer session,
			PlayerBorderMoves.Crossing crossing, long tick) {
		Objects.requireNonNull(handovers, "handovers");
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(crossing, "crossing");
		var attempts = new ArrayList<Long>(crossing.moves().size());
		int entered = 0;
		for (var move : crossing.moves()) {
			if (move.direction() != PlayerBorderMoves.Direction.LEAVING) {
				// The claim round owns what the player walks into.
				entered++;
				continue;
			}
			var started = handovers.begin(move.unit(), session, OwnershipLedger.RealServer.INSTANCE, tick);
			started.ifPresent(offer -> attempts.add(offer.id()));
		}
		return new Started(attempts, entered);
	}
}
