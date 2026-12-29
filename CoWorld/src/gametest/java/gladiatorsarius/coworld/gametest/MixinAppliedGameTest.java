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
	/** The marker every handler this mod injects carries, in the name the mixin declares it under. */
	private static final String MARKER = "coworld$";

	/**
	 * The mod's own handler names on a target class. Mixin does not keep a handler's name: it declares
	 * {@code handler$<hash>$coworld$<name>}, so the marker is what identifies the handler and the segment after it is
	 * the name the mixin wrote. Comparing whole declared names against a bare name therefore never matches.
	 */
	private static List<String> injectedHandlers(Class<?> target) {
		return Arrays.stream(target.getDeclaredMethods())
			.map(Method::getName)
			.filter(name -> name.contains(MARKER))
			.map(name -> name.substring(name.lastIndexOf(MARKER) + MARKER.length()))
			.sorted()
			.toList();
	}

	@GameTest
	public void theFreezeGuardsAreAppliedHere(GameTestHelper helper) {
		// Two guards, one on the player's own tick and one on the level's per-entity tick. A freeze that only one of
		// them stops is a freeze that sometimes does not happen, so both are checked to be present rather than assumed.
		List<String> onPlayer = injectedHandlers(net.minecraft.server.level.ServerPlayer.class);
		List<String> onLevel = injectedHandlers(net.minecraft.server.level.ServerLevel.class);
		// The whole list, not a count: when one handler of several is missing, which one it is is the whole diagnosis.
		CoWorldLog.info("[gametest] ServerPlayer handlers={} ServerLevel handlers={}", onPlayer, onLevel);

		// Whether the mixin class is in this runtime at all is a different question from whether its inject landed, and
		// the two have different fixes - a missing class is packaging, a missing handler is the inject. Ask both.
		boolean playerMixinPresent = classIsPresent("gladiatorsarius.coworld.server.mixin.ServerPlayerFreezeMixin");
		CoWorldLog.info("[gametest] ServerPlayerFreezeMixin on the classpath={}", playerMixinPresent);

		helper.assertTrue(playerMixinPresent,
			"the player freeze mixin is not in this runtime at all, so its inject could not have run");
		helper.assertTrue(onPlayer.stream().anyMatch(name -> name.endsWith("skipTickWhileFrozen")),
			"the player's own tick is not guarded against a freeze: handlers=" + onPlayer);
		helper.assertTrue(onLevel.stream().anyMatch(name -> name.endsWith("skipFrozenPlayer")),
			"the level's per-entity tick is not guarded against a freeze: handlers=" + onLevel);
		helper.succeed();
	}

	private static boolean classIsPresent(String name) {
		// The class file, not the class: loading a mixin class through Class.forName runs its transformation outside
		// the context that applies it, and the transform fails. Whether the jar carries it is a resource question.
		return MixinAppliedGameTest.class.getClassLoader().getResource(name.replace('.', '/') + ".class") != null;
	}

	@GameTest
	public void theMoveGuardIsAppliedHere(GameTestHelper helper) {
		// A frozen player's client must not move them, so the guard has to be injected in the runtime that runs it: a
		// mixin that never applied raises no error even with required: true.
		List<String> onListener = injectedHandlers(net.minecraft.server.network.ServerGamePacketListenerImpl.class);
		CoWorldLog.info("[gametest] ServerGamePacketListenerImpl handlers={}", onListener);

		helper.assertTrue(onListener.stream().anyMatch(name -> name.endsWith("ignorePlayerMoveWhileFrozen")),
			"the frozen player's move packet is not guarded here: handlers=" + onListener);
		helper.assertTrue(onListener.stream().anyMatch(name -> name.endsWith("ignoreVehicleMoveWhileFrozen")),
			"the frozen player's vehicle packet is not guarded here: handlers=" + onListener);
		// Every packet a frozen client can use to change the world, not only the two that move them: a guard that
		// covers movement and leaves block placement and container clicks open is a second authority with a hole.
		for (String handler : java.util.List.of("ignoreUseItemOnWhileFrozen", "ignoreUseItemWhileFrozen",
				"ignorePlayerActionWhileFrozen", "ignoreInteractWhileFrozen", "ignoreContainerClickWhileFrozen",
				"ignoreContainerButtonWhileFrozen", "ignoreCreativeSlotWhileFrozen", "ignoreSignUpdateWhileFrozen",
				"ignoreEditBookWhileFrozen", "ignoreRenameItemWhileFrozen", "ignorePlaceRecipeWhileFrozen",
				"ignorePickItemFromBlockWhileFrozen", "ignorePickItemFromEntityWhileFrozen",
				"ignoreClientCommandWhileFrozen")) {
			helper.assertTrue(onListener.stream().anyMatch(name -> name.endsWith(handler)),
				"the frozen player's " + handler + " is not guarded here: handlers=" + onListener);
		}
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
