package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;

/**
 * The one mutation a game test needs on a moving piston's transient state.
 *
 * <p>A game test's structure chunk does not run block-entity tickers, so a moving piston built by a fixture never
 * advances on its own and its transient state stays at the constants a fresh block entity starts with. This hook writes
 * a known state through the mod's own restore, so the capture can be required to read the live fields rather than
 * reproduce constants. It stays package-local to {@code common.hash} and lives in the game-test source set, so no
 * mutating accessor joins the public surface.
 */
public final class PistonOverlayGameTestHook {
	private PistonOverlayGameTestHook() {
	}

	public static void set(PistonMovingBlockEntity piston, float progress, float progressO, long lastTicked,
			int deathTicks) {
		var data = new CompoundTag();
		data.putFloat("progress", progress);
		data.putFloat("progress_o", progressO);
		data.putLong("last_ticked", lastTicked);
		data.putInt("death_ticks", deathTicks);
		BlockEntityCapture.restorePistonOverlay(data, piston);
	}
}
