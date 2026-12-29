package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.server.log.CoWorldLog;

import java.util.Objects;
import java.util.UUID;

/**
 * Tells a child to stop publishing a player when that player's freeze ends.
 *
 * <p>{@code docs/player-border-handover.md}: a child stops simulating a player when the real server tells it to. Every
 * way a freeze ends has to say so, because a child left simulating a player nobody owns is a second authority over the
 * same inventory.
 *
 * <p>One end is different. When a state comes home, the child has already stopped - but only if this server asked it
 * to. A frozen client can replay the transfer it was sent, which installs and lifts the freeze with no child having
 * said anything, and skipping the release because the reason says "returned" would then leave the child publishing a
 * player this server has taken back. So the reason is a hint and {@link Asked} decides: the release is skipped only
 * when this server really did ask.
 *
 * <p>Server thread only. It reaches no connection itself: the caller says how the message leaves.
 */
public final class PlayerReleaseOnLift {
	/** Where the release goes. A write to a dead connection may throw, which this class survives. */
	public interface Sink {
		void release(UUID playerId, UUID sessionId);
	}

	/** What this server has asked, and how to forget it when the freeze it belonged to ends. */
	public interface Asked {
		boolean released(UUID playerId, UUID sessionId);

		/**
		 * Forget the ask for this player.
		 *
		 * <p>The record belongs to one freeze. Left behind by a lift that was not a return, it would make a later
		 * replayed return for the same session skip the release - the two authorities this class exists to prevent.
		 */
		void forget(UUID playerId);
	}

	private final Sink sink;
	private final Asked asked;

	public PlayerReleaseOnLift(Sink sink, Asked asked) {
		this.sink = Objects.requireNonNull(sink, "sink");
		this.asked = Objects.requireNonNull(asked, "asked");
	}

	/**
	 * One freeze ended: tell the child unless it has already been told.
	 *
	 * @return whether a release was sent
	 */
	public boolean lifted(UUID playerId, UUID sessionId, PlayerFreeze.Reason reason) {
		Objects.requireNonNull(playerId, "playerId");
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(reason, "reason");
		boolean sent = false;
		try {
			if (reason != PlayerFreeze.Reason.RETURNED || !asked.released(playerId, sessionId)) {
				sink.release(playerId, sessionId);
				sent = true;
			}
		} catch (RuntimeException unsendable) {
			// A write during a disconnect or a shutdown can throw, and this runs inside the freeze table's own lift:
			// letting it out would take the caller down with it, on the one path that has no second chance to tell
			// the other children anything.
			CoWorldLog.debug("[playerborder] release did not reach the child player={} session={} why={}", playerId,
				sessionId, unsendable.getMessage());
			sent = false;
		}
		// The ask belongs to this freeze and dies with it, whether or not it was sent: a record left behind would let
		// a later replay of the same session skip the release.
		asked.forget(playerId);
		return sent;
	}
}
