package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.ownership.OwnershipLedger;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The freeze, taken on the way into a child-owned unit and lifted on the way back.
 *
 * <p>{@code docs/player-border-handover.md}: a player's authoritative simulator is the owner of the chunk containing
 * their position, and only the current owner publishes authoritative results. So the moment a crossing decides that the
 * unit a player entered belongs to a child, that child simulates them and this server stops publishing them; the moment
 * a crossing takes them back onto this server, the freeze is lifted.
 *
 * <p>The ticket is the crossing's own id, so a later crossing for the same player is a new freeze rather than a
 * re-freeze of the old one, and the session it names is the destination's - the child that has to publish them.
 *
 * <p>While freezing is switched off nothing here freezes anyone: this is the production caller the flag was put in
 * front of, and it stays inert until the whole round trip is proven.
 *
 * <p>Server thread only.
 */
public final class PlayerBorderFreezes implements PlayerBorderCrossingFeed.Sends {
	/** Where the decision behind a handed-on crossing comes from, which is where the destination owner is named. */
	public interface Crossings {
		PlayerBorderCoordinator.Crossing crossing(UUID playerId);
	}

	/** What a crossing did to the freeze. */
	public enum Outcome {
		/** The player entered a child's unit and this server stopped publishing them. */
		FROZE,
		/** The player came back onto this server and the freeze was lifted. */
		LIFTED,
		/** The destination is the same authority as before, so nothing changed. */
		UNCHANGED,
		/** Freezing is switched off, so the crossing changed nothing. */
		DISABLED
	}

	private final PlayerFreeze freeze;
	private final Crossings crossings;

	public PlayerBorderFreezes(PlayerFreeze freeze, Crossings crossings) {
		this.freeze = Objects.requireNonNull(freeze, "freeze");
		this.crossings = Objects.requireNonNull(crossings, "crossings");
	}

	/** One handed-on crossing: freeze for the child it enters, or lift for this server it returns to. */
	@Override
	public void crossing(PlayerBorderMoves.Crossing moved) {
		Objects.requireNonNull(moved, "moved");
		accept(moved);
	}

	/** The same decision, with its outcome, for a caller that has to report or test it. */
	public Outcome accept(PlayerBorderMoves.Crossing moved) {
		Objects.requireNonNull(moved, "moved");
		if (!freeze.enabled()) return Outcome.DISABLED;
		PlayerBorderCoordinator.Crossing decided = crossings.crossing(moved.playerId());
		if (decided == null) return Outcome.UNCHANGED;
		Optional<UUID> destination = sessionOf(decided.destination());
		if (destination.isPresent()) {
			boolean froze = freeze.freeze(moved.playerId(), destination.get(), decided.id());
			return froze ? Outcome.FROZE : Outcome.UNCHANGED;
		}
		boolean lifted = freeze.unfreeze(moved.playerId(), PlayerFreeze.Reason.RETURNED);
		return lifted ? Outcome.LIFTED : Outcome.UNCHANGED;
	}

	private static Optional<UUID> sessionOf(OwnershipLedger.Owner owner) {
		return owner instanceof OwnershipLedger.SubServer subserver ? Optional.of(subserver.sessionId())
			: Optional.empty();
	}
}
