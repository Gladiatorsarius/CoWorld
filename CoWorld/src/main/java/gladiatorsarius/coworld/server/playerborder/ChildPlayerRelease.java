package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerRelease;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Whether an arrived release is about the player this child is simulating.
 *
 * <p>The decision is here rather than inside the child's tick loop so it can be tested: the thing a release must never
 * do is stop the wrong simulation, and that is a rule about three ids, not about a level.
 *
 * <p>Three ids have to agree: the release names a session and a player, and this child is simulating a player for a
 * session of its own. All three are compared, so a release meant for a previous session, or for another player in the
 * same session, is refused rather than acted on.
 */
public final class ChildPlayerRelease {
	/** What an arrived release means for this child. */
	public enum Verdict {
		/** It names the player this child simulates, for the session it simulates them for: stop. */
		RELEASE,
		/** It names another player: this child's simulation is not the one it is about. */
		IGNORE_OTHER_PLAYER,
		/** It names another session: it was meant for a simulation this child no longer has. */
		IGNORE_OTHER_SESSION,
		/** This child simulates nobody, so there is nothing to release. */
		NOTHING_SIMULATED
	}

	private ChildPlayerRelease() {
	}

	/**
	 * Decide one release against what this child is simulating.
	 *
	 * @param simulated the session and player this child simulates, or empty when it simulates nobody
	 */
	public static Verdict decide(Optional<UUID> simulatedSession, Optional<UUID> simulatedPlayer,
			PlayerRelease release) {
		Objects.requireNonNull(simulatedSession, "simulatedSession");
		Objects.requireNonNull(simulatedPlayer, "simulatedPlayer");
		Objects.requireNonNull(release, "release");
		if (simulatedSession.isEmpty() || simulatedPlayer.isEmpty()) return Verdict.NOTHING_SIMULATED;
		if (!release.sessionId().equals(simulatedSession.get())) return Verdict.IGNORE_OTHER_SESSION;
		if (!release.playerId().equals(simulatedPlayer.get())) return Verdict.IGNORE_OTHER_PLAYER;
		return Verdict.RELEASE;
	}
}
