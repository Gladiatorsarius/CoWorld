package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;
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

	/**
	 * Where the state a child needs goes: the whole player state, and the way it reaches that child.
	 *
	 * <p>The freeze and the state are the same decision, so they leave together: a child told to simulate a player
	 * without their state has nothing to simulate, and a player frozen with no state on its way to the child is a player
	 * nobody is publishing.
	 */
	public interface Transfers {
		/** The state to hand this child for this player, or empty when the player is not here to read. */
		Optional<PlayerStatePackets.Transfer> stateFor(UUID playerId,
			UUID sessionId, long destinationGeneration);

		/** Send that state to the child through the player's own connection. */
		void send(UUID playerId, PlayerStatePackets.Transfer transfer);

		/**
		 * Ask the child to hand this player back: it sends their state home and stops simulating them.
		 *
		 * <p>This is what a crossing home does, and it is deliberately not the freeze being lifted. If the lift came
		 * first the returning state would arrive for a player nobody is frozen for any more and be refused, and the
		 * child's copy - everything the player did there - would be dropped. The freeze ends when the state installs;
		 * the crossing's deadline is the fallback when it never does.
		 */
		default void release(UUID playerId, UUID sessionId) {
		}
	}

	/** What a crossing did to the freeze. */
	public enum Outcome {
		/** The player entered a child's unit and this server stopped publishing them. */
		FROZE,
		/** The player came back onto this server and the freeze was lifted. */
		LIFTED,
		/** The player came back and the child was asked to hand their state home; the freeze ends when it installs. */
		RELEASING,
		/** The destination is the same authority as before, so nothing changed. */
		UNCHANGED,
		/** Freezing is switched off, so the crossing changed nothing. */
		DISABLED
	}

	private final PlayerFreeze freeze;
	private final Crossings crossings;
	private final Transfers transfers;

	public PlayerBorderFreezes(PlayerFreeze freeze, Crossings crossings) {
		this(freeze, crossings, null);
	}

	/**
	 * @param transfers where the state goes, or null for a caller that only decides the freeze - the state is then
	 * 	not sent and the child is told nothing, which is what a test of the freeze alone wants
	 */
	public PlayerBorderFreezes(PlayerFreeze freeze, Crossings crossings, Transfers transfers) {
		this.freeze = Objects.requireNonNull(freeze, "freeze");
		this.crossings = Objects.requireNonNull(crossings, "crossings");
		this.transfers = transfers;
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
			UUID session = destination.get();
			// The state is built first, because a freeze without one is a player nobody publishes: this server has
			// stopped, the child has nothing to simulate, and no deadline ends it. A crossing whose state cannot be
			// read therefore changes nothing and the player keeps publishing from here, which is the state they were
			// in before the crossing.
			// One player per child, asked before the state is read: a child simulates one player, so a second freeze
			// for the same session would take a second player out of publication with nowhere for their state to
			// live - and the arrivals drain keeps only the newest, so the first would be destroyed while still frozen.
			// Asking first also means a refused crossing costs no state read at all.
			// A player already frozen for another child is refused before their state is read: reading it would be
			// wasted, and freezing them for the new child would take them away from the child that holds the only
			// copy. The crossing changes nothing and the player stays with the child that has them.
			Optional<UUID> held = freeze.sessionOf(moved.playerId());
			if (held.isPresent()) {
				if (held.get().equals(session)) {
					// This player is frozen for this very child, so the crossing is a second decision about a
					// handover that has already happened. It must change nothing: freezing again would re-read the
					// state and send it again, and the child's arrival handler stops the publisher it already had -
					// which frames the copy it holds back home, and the install lifts the freeze while the player
					// stands in a chunk the child owns. Neither side would then be simulating them.
					return Outcome.UNCHANGED;
				}
				CoWorldLog.debug("[playerborder] crossing refused, player frozen for another child player={} held_by={}"
					+ " asked_for={}", moved.playerId(), held.get(), session);
				return Outcome.UNCHANGED;
			}
			// No player is frozen for this child, so one crossing into it is a handover: the child simulates one
			// player, and a second freeze for the same session would take a second player out of publication with
			// nowhere for their state to live - the arrivals drain keeps only the newest.
			if (freeze.ownsFrozenPlayer(session)) {
				// Refused, and said so: a crossing that changes nothing for a reason nobody can see is how a player
				// ends up published by neither side while every log line says the crossing was handled.
				CoWorldLog.debug("[playerborder] crossing refused, child already holds a player player={} session={}",
					moved.playerId(), session);
				return Outcome.UNCHANGED;
			}
			PlayerStatePackets.Transfer state = null;
			if (transfers != null) {
				state = transfers.stateFor(moved.playerId(), session, decided.destinationGeneration()).orElse(null);
				if (state == null) return Outcome.UNCHANGED;
			}
			boolean froze = freeze.freeze(moved.playerId(), session, decided.id());
			if (!froze) return Outcome.UNCHANGED;
			if (state == null) return Outcome.FROZE;
			try {
				transfers.send(moved.playerId(), state);
			} catch (RuntimeException unsendable) {
				// The child never got the state, so it is not simulating this player and this server must keep doing
				// it: the freeze is lifted, because a frozen player with no owner is the one state nothing recovers
				// from. The reason says what happened - the child is gone, not the player home.
				freeze.unfreeze(moved.playerId(), PlayerFreeze.Reason.CHILD_GONE);
				// And it is logged rather than thrown: this runs inside the server tick, where a throw is "Exception
				// in server tick loop" - the server stops, and every crossing after this one in the same tick is
				// never handled. One player's failed send must not be every player's.
				CoWorldLog.debug("[playerborder] state did not reach the child player={} session={} why={}",
					moved.playerId(), session, unsendable.getMessage());
				return Outcome.UNCHANGED;
			}
			return Outcome.FROZE;
		}
		// Home. The state comes first: the child is asked to hand the player back, and the freeze ends when that state
		// installs - never here. Lifting here would leave the returning transfer refused as a state nobody is frozen
		// for, and the child would still remove its copy, so the player would come home as they were before the
		// crossing and everything they did in the child would be gone.
		Optional<UUID> held = freeze.sessionOf(moved.playerId());
		if (held.isPresent() && transfers != null) {
			transfers.release(moved.playerId(), held.get());
			return Outcome.RELEASING;
		}
		boolean lifted = freeze.unfreeze(moved.playerId(), PlayerFreeze.Reason.CHILD_GONE);
		return lifted ? Outcome.LIFTED : Outcome.UNCHANGED;
	}

	private static Optional<UUID> sessionOf(OwnershipLedger.Owner owner) {
		return owner instanceof OwnershipLedger.SubServer subserver ? Optional.of(subserver.sessionId())
			: Optional.empty();
	}
}
