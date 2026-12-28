package gladiatorsarius.coworld.server.deltasync;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/**
 * Marks the real server's thread while it handles one player action, so a write the action causes can be told apart
 * from every other write, and names that action so its retries are the same action.
 *
 * <p>A chunk write does not say who caused it, and the real server must not start forwarding world generation, entity
 * behaviour or another player's redstone. The mark is set only around the two player entry points the input path
 * treats as external actions, on the thread that runs them, and is always cleared again: an action that throws must
 * not leave the next write looking like a player's.
 *
 * <p>The action's identity comes from what the action is, not from when it was delivered: the player, the tick it
 * started on, and the write it makes. Two writes of the same state at the same position in one action, or the same
 * interaction handled twice within its tick, name the same action, so the sequencer can refuse the second as one it
 * already holds. A later action that happens to look the same is a different action, because its tick differs.
 */
public final class PlayerInputAction {
	private static final ThreadLocal<Action> CURRENT = new ThreadLocal<>();

	/** One player action in progress: who started it and on which tick. */
	private record Action(UUID player, long tick) {
		private Action {
			Objects.requireNonNull(player, "player");
		}
	}

	private PlayerInputAction() {
	}

	/** Mark the current thread as handling one player action by this player on this tick. */
	public static void begin(UUID player, long tick) {
		CURRENT.set(new Action(player, tick));
	}

	/** Clear the mark; called on the way out of the action whether it succeeded or not. */
	public static void end() {
		CURRENT.remove();
	}

	/** The player whose action is in progress. Only meaningful while an action is in progress. */
	public static UUID player() {
		var action = CURRENT.get();
		if (action == null) throw new IllegalStateException("no player action in progress");
		return action.player();
	}

	/** Whether the write being made right now is one a player action caused. */
	public static boolean active() {
		return CURRENT.get() != null;
	}

	/**
	 * The identity of the write this action is making. Only meaningful while an action is in progress, and the same
	 * action making the same write twice gets the same identity both times.
	 */
	public static UUID cause(Identifier dimension, BlockPos position, String state) {
		var action = CURRENT.get();
		if (action == null) throw new IllegalStateException("no player action in progress");
		var canonical = action.player() + "|" + action.tick() + "|" + dimension + "|"
			+ position.getX() + "," + position.getY() + "," + position.getZ() + "|" + state;
		return UUID.nameUUIDFromBytes(canonical.getBytes(StandardCharsets.UTF_8));
	}
}
