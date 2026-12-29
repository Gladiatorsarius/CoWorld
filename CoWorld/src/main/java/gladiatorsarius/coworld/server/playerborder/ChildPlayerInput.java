package gladiatorsarius.coworld.server.playerborder;

import gladiatorsarius.coworld.common.protocol.PlayerInput;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.UUID;

/**
 * Puts one tick's input onto the player a child simulates.
 *
 * <p>This is the half of {@code docs/player-border-handover.md} that says "Both sides receive the same player inputs":
 * the real server sends what the client reported, and the child applies it to its own player so that player moves the
 * way the player did. Nothing here decides where the player goes - the game's own movement does, from the input - and
 * nothing here sends anything back.
 *
 * <p>Only the session's own player is ever written. A message that belongs to another session or another player is
 * refused rather than applied, because applying it would move a player on the strength of somebody else's input.
 *
 * <p>The keys become exactly what a server sets when it receives a move packet: the two movement axes, jumping,
 * sneaking and sprinting, with the facing the input was taken in. Anything beyond that - a teleport, a correction - is
 * not input and does not belong here.
 *
 * <p>Server thread only.
 */
public final class ChildPlayerInput {
	private ChildPlayerInput() {
	}

	/**
	 * Apply one tick of input.
	 *
	 * @return whether it was applied: false when the message is not for this player
	 */
	public static boolean apply(ServerPlayer player, UUID session, PlayerInput input) {
		Objects.requireNonNull(player, "player");
		Objects.requireNonNull(session, "session");
		Objects.requireNonNull(input, "input");
		if (!input.forPlayer(session, player.getUUID())) return false;
		var keys = input.keys();
		// The same mapping a server applies to a move packet: forward/back on one axis, left/right on the other, and
		// the three state keys as they are.
		// Both forms of the same thing: the recorded input, which is what a server keeps from a move packet, and the
		// two axes the movement code reads while it ticks. Setting only the axes leaves the recorded input empty, so
		// anything that reads it back - a correction, a replay, a state transfer - sees a player who pressed nothing.
		player.setLastClientInput(new net.minecraft.world.entity.player.Input(keys.forward(), keys.backward(),
			keys.left(), keys.right(), keys.jump(), keys.shift(), keys.sprint()));
		player.zza = (keys.forward() ? 1.0f : 0.0f) - (keys.backward() ? 1.0f : 0.0f);
		player.xxa = (keys.left() ? 1.0f : 0.0f) - (keys.right() ? 1.0f : 0.0f);
		player.setYRot(input.yaw());
		player.setXRot(input.pitch());
		player.setJumping(keys.jump());
		player.setShiftKeyDown(keys.shift());
		player.setSprinting(keys.sprint());
		return true;
	}
}
