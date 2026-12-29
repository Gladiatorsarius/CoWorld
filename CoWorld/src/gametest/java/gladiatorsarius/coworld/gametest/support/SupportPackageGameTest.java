package gladiatorsarius.coworld.gametest.support;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Proves the build's support-package rule: this class declares a test and the generated entrypoint list still leaves it
 * out, because a class under {@code support} is a helper. It never runs. {@code GameTestRegistrationTest} fails if it
 * ever appears in the entrypoint list, which is what would happen if the rule were dropped.
 */
public final class SupportPackageGameTest {
	@GameTest
	public void aSupportClassIsNeverRegistered(GameTestHelper helper) {
		helper.succeed();
	}
}
