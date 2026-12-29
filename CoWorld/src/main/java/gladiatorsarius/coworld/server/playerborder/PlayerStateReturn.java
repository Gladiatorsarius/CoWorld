package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerStatePackets;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A player's state coming back from the child that was publishing it.
 *
 * <p>{@code docs/player-border-handover.md} line 17: the state moves whole or the transfer is refused, and only then
 * does authority come home. So this is the last step of the round trip and the only place a freeze ends because the
 * child returned something: the transfer is applied to the real player, and only an applied transfer lifts the freeze.
 *
 * <p>A refused transfer changes nothing and lifts nothing. The player stays frozen and the ways a freeze ends without
 * a return - the session ending, a shutdown, the crossing's deadline - are what recover them, which is why a refusal
 * here is safe rather than fatal.
 *
 * <p>Server thread only. It reaches no level, connection or player itself: the player comes from {@link Targets}.
 */
public final class PlayerStateReturn {
	/** Which player an arrived transfer is for, or empty when that player is not here to receive it. */
	public interface Targets {
		Optional<PlayerStateInstall.Target> targetFor(UUID playerId);
	}

	/** What one arrived transfer did, and whether it lifted the freeze. */
	public record Outcome(PlayerStateInstall.Result result, boolean unfrozen) {
	}

	private final PlayerStateInstall install = new PlayerStateInstall();
	private final PlayerFreeze freeze;

	public PlayerStateReturn(PlayerFreeze freeze) {
		this.freeze = Objects.requireNonNull(freeze, "freeze");
	}

	/**
	 * Apply one arrived transfer and, when it landed, lift the freeze it belonged to.
	 *
	 * @return what happened; empty when the transfer names a player this server does not have
	 */
	public Optional<Outcome> returned(PlayerStatePackets.Transfer transfer, Targets targets) {
		Objects.requireNonNull(transfer, "transfer");
		Objects.requireNonNull(targets, "targets");
		Optional<PlayerStateInstall.Target> target = targets.targetFor(transfer.playerId());
		if (target.isEmpty()) return Optional.empty();
		PlayerStateInstall.Result result = install.install(transfer, target.get());
		boolean unfrozen = result == PlayerStateInstall.Result.INSTALLED
			&& freeze.unfreeze(transfer.playerId(), PlayerFreeze.Reason.RETURNED);
		return Optional.of(new Outcome(result, unfrozen));
	}
}
