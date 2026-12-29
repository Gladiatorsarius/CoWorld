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
 * cannot fail the way a real server does, which is exactly how a seed outside the legacy range survived in game.
 *
 * <p>The envelope check itself belongs to {@code SnapshotAdapter.decodeRoot}, which {@link GameTestCapture#rootAt}
 * runs, so the only thing left for this test to state is what the fixture put in the root: blocks from the structure
 * and one live entity, rather than keys that are merely present.
 */
public final class AdapterRootGameTest {
	@GameTest
	public void aCapturedRootPassesTheAdapterEnvelopeCheck(GameTestHelper helper) {
		var target = helper.absolutePos(new BlockPos(0, 1, 0));
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, target);
		GameTestCapture.onceAtServerTail(helper, "adapter root", level -> {
			CompoundTag root = GameTestCapture.rootAt(level, GameTestCapture.chunkOf(target), List.of(stand));
			if (root.getList("blocks").orElseThrow().isEmpty()) return "the root carries no blocks";
			if (root.getList("entities").orElseThrow().isEmpty()) return "the root carries no entities";
			return "ok";
		});
	}
}
