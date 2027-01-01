package gladiatorsarius.coworld;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;

/**
 * Boots the game's registries before the first test class is initialized.
 *
 * <p>A class initializes before any {@code @BeforeAll} runs, so a fixture that reads a block in a static field asks the
 * registries before the bootstrap its own {@code @BeforeAll} performs. That works only when another class that
 * bootstraps happened to run first, and which class runs first is the platform's discovery order: a run that selected
 * one package failed with "Not bootstrapped", and so did a whole-suite run whose first class read a block, on the same
 * tree that a run of a different order passed. Bootstrapping on the launcher session makes every run start
 * bootstrapped, whatever it selects, and costs the runs that already bootstrapped nothing.
 */
public final class GameBootstrap implements LauncherSessionListener {
	@Override
	public void launcherSessionOpened(LauncherSession session) {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}
}
