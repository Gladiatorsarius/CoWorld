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
	public void theMoveGuardIsAppliedHere(GameTestHelper helper) {
		// A frozen player's client must not move them, so the guard has to be injected in the runtime that runs it: a
		// mixin that never applied raises no error even with required: true.
		List<String> onListener = injectedHandlers(net.minecraft.server.network.ServerGamePacketListenerImpl.class);
		CoWorldLog.info("[gametest] ServerGamePacketListenerImpl handlers={}", onListener);

		helper.assertTrue(onListener.contains("coworld$ignorePlayerMoveWhileFrozen"),
			"the frozen player's move packet is not guarded here: handlers=" + onListener);
		helper.assertTrue(onListener.contains("coworld$ignoreVehicleMoveWhileFrozen"),
			"the frozen player's vehicle packet is not guarded here: handlers=" + onListener);
		helper.succeed();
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
