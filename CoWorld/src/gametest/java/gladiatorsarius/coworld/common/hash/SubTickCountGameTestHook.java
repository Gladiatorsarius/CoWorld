package gladiatorsarius.coworld.common.hash;

import net.minecraft.world.level.Level;

/**
 * The one mutation a game test needs on the level's shared sub-tick counter.
 *
 * <p>Restoring a unit only raises the counter, so a game test that raises it to prove the raise has to put the level
 * back the way it found it, or every later test in the same run shares the raised value. The setter stays
 * package-local to {@code common.hash} and this hook lives in the game-test source set, so the mutating accessor never
 * joins the public surface that adapter.md keeps free of mutation.
 */
public final class SubTickCountGameTestHook {
	private SubTickCountGameTestHook() {
	}

	public static void setSubTickCount(Level level, long value) {
		ExtraCapture.setSubTickCount(level, value);
	}
}
