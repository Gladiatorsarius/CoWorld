package gladiatorsarius.coworld.server.deltasync;

/**
 * Marks the real server's thread while it handles one player action, so a write the action causes can be told apart
 * from every other write.
 *
 * <p>A chunk write does not say who caused it, and the real server must not start forwarding world generation, entity
 * behaviour or another player's redstone. The mark is set only around the two player entry points the input path
 * treats as external actions, on the thread that runs them, and is always cleared again: an action that throws must
 * not leave the next write looking like a player's.
 */
public final class PlayerInputAction {
	private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> Boolean.FALSE);

	private PlayerInputAction() {
	}

	/** Mark the current thread as handling one player action. */
	public static void begin() {
		ACTIVE.set(Boolean.TRUE);
	}

	/** Clear the mark; called on the way out of the action whether it succeeded or not. */
	public static void end() {
		ACTIVE.remove();
	}

	/** Whether the write being made right now is one a player action caused. */
	public static boolean active() {
		return ACTIVE.get();
	}
}
