package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityTypes;

import java.util.List;

/**
 * A format-1 root captured from a live chunk at the completed tick tail, checked by the adapter's own envelope
 * validation.
 *
 * <p>The capture reads a loaded chunk and refuses while the level is handling a tick, so the work runs at the
 * end-of-tick tail. The random partition comes from the production seed provider: a test that invents its own seed
 * cannot fail the way a real server does, which is exactly how a seed outside the legacy range survived in game. The
 * fixture carries one live entity, so the {@code entities} list has content the envelope check has to accept rather
 * than a key that is merely present.
 */
public final class AdapterRootGameTest {
	private static final List<String> ROOT_LISTS =
		List.of("blocks", "block_entities", "entities", "block_ticks", "fluid_ticks");

	@GameTest
	public void aCapturedRootPassesTheAdapterEnvelopeCheck(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, target);
		GameTestCapture.onceAtServerTail(helper, "adapter root", level -> {
			// decodeRoot runs the envelope check: the identity fields, every root list, the empty redstone and mod_data
			// compounds, the extra metadata envelope and the random state.
			CompoundTag root = GameTestCapture.rootAt(level, GameTestCapture.chunkOf(target), List.of(stand));
			return problem(root);
		});
	}

	private static String problem(CompoundTag root) {
		for (String section : ROOT_LISTS) {
			root.getList(section).orElseThrow(() -> new IllegalStateException("the root carries no " + section + " list"));
		}
		if (root.getList("blocks").orElseThrow().isEmpty()) return "the root carries no blocks";
		if (root.getList("entities").orElseThrow().isEmpty()) return "the root carries no entities";
		root.getCompound("random").orElseThrow(() -> new IllegalStateException("the root carries no random compound"));
		if (!root.getCompound("redstone").orElseThrow().isEmpty()) return "the redstone root is not empty";
		if (!root.getCompound("mod_data").orElseThrow().isEmpty()) return "the mod_data root is not empty";
		return "ok";
	}
}
