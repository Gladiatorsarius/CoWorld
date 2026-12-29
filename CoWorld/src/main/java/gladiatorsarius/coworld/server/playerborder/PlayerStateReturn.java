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
	private final java.util.function.Predicate<PlayerStatePackets.Transfer> sent;

	public PlayerStateReturn(PlayerFreeze freeze, java.util.function.Predicate<PlayerStatePackets.Transfer> sent) {
		this.freeze = Objects.requireNonNull(freeze, "freeze");
		this.sent = Objects.requireNonNull(sent, "sent");
	}

	/**
	 * Whether this transfer is one this server is waiting for.
	 *
	 * <p>Three things have to hold before a byte of it is read: freezing is on at all, this player is frozen for the
	 * session the transfer names, and this server sent this transfer. Without them, a client can send a Transfer of
	 * its own at any moment - no freeze needed, no crossing needed - and install whatever inventory, experience,
	 * effects and attributes it likes onto its own player.
	 */
	private boolean isOurs(PlayerStatePackets.Transfer transfer) {
		if (!freeze.enabled()) return false;
		if (!freeze.sessionOf(transfer.playerId()).filter(transfer.sessionId()::equals).isPresent()) return false;
		return sent.test(transfer);
	}

	/**
	 * Forget what was applied for this player, because the freeze it belonged to has ended.
	 *
	 * <p>Staleness is about one freeze, not about a player for ever: a player who crosses into the same child twice
	 * gets the same destination generation both times - it does not move while the chunk is not reclaimed - so the
	 * second return would be refused as stale against the first one's record. Clearing it when the freeze ends makes
	 * each freeze its own chain.
	 */
	public void forget(UUID playerId) {
		install.clear(Objects.requireNonNull(playerId, "playerId"));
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
		if (!isOurs(transfer)) return Optional.of(new Outcome(PlayerStateInstall.Result.REFUSED_NOT_OWNER, false));
		// A player who went from one child to another comes home on a new session. The record of what was applied is
		// about the old chain, so it is dropped rather than used to refuse the new one: the freeze is for this session
		// (checked above), and holding the new session to the old generation would refuse a legitimate hand-back and
		// leave the player frozen for good.
		if (install.sessionOf(transfer.playerId()).filter(session -> !session.equals(transfer.sessionId())).isPresent()) {
			install.clear(transfer.playerId());
		}
		PlayerStateInstall.Result result = install.install(transfer, target.get());
		boolean unfrozen = result == PlayerStateInstall.Result.INSTALLED
			&& freeze.unfreeze(transfer.playerId(), PlayerFreeze.Reason.RETURNED);
		return Optional.of(new Outcome(result, unfrozen));
	}
}
