package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.client.log.CoWorldLog;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

/**
 * Whether the mod's mixin config is applied in this runtime.
 *
 * <p>An injected handler shows up as a declared method on the target class, so reflection answers the question
 * directly. A game test that asserts a mark after a vanilla call proves nothing if the config was never applied, and
 * a config that is never loaded raises no error even with {@code required: true}.
 */
public final class MixinAppliedGameTest {
	private static List<String> injectedHandlers(Class<?> target) {
		return Arrays.stream(target.getDeclaredMethods())
			.map(Method::getName)
			.filter(name -> name.contains("coworld$"))
			.sorted()
			.toList();
	}

	@GameTest
	public void theMixinConfigIsAppliedHere(GameTestHelper helper) {
		EnvType environment = FabricLoader.getInstance().getEnvironmentType();
		List<String> onChunks = injectedHandlers(LevelChunk.class);
		List<String> onBlockEntities = injectedHandlers(BlockEntity.class);
		CoWorldLog.info("[gametest] environment={} LevelChunk handlers={} BlockEntity handlers={}", environment,
			onChunks, onBlockEntities);

		helper.assertTrue(!onChunks.isEmpty(),
			"no coworld handler on LevelChunk, so the mixin config is not applied here: environment=" + environment);
		helper.assertTrue(!onBlockEntities.isEmpty(),
			"no coworld handler on BlockEntity: environment=" + environment);
		helper.succeed();
	}
}
