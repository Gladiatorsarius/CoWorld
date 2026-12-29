package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityTypes;

import java.util.List;

/**
 * The AI overlay a live mob carries, next to an entity that has none.
 *
 * <p>adapter.md splits every entity into persisted NBT and a declared transient overlay, and for a mob the overlay is
 * the part vanilla's save codec drops: navigation, brain and sensing state. Only a live mob has those objects, and the
 * capture refuses while the level is handling a tick, so both entities are captured at the end-of-tick tail. The
 * armor stand is the control: it carries the generic overlay every entity gets and none of the AI one, so a run that
 * simply wrote the keys for everything would not pass.
 */
public final class EntityAiOverlayGameTest {
	private static final List<String> AI_KEYS = List.of("navigation", "brain_overlay", "sensing");

	@GameTest
	public void aLiveMobCarriesItsAiOverlay(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(1, 1, 1));
		var zombie = helper.spawn(EntityTypes.ZOMBIE, origin);
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, origin.offset(1, 0, 0));
		GameTestCapture.onceAtServerTail(helper, "entity AI overlay", level -> {
			CompoundTag root = GameTestCapture.rootAt(level, GameTestCapture.chunkOf(origin),
				List.of(zombie, stand));
			return problem(root);
		});
	}

	private static String problem(CompoundTag root) {
		CompoundTag mob = dataOf(root, "minecraft:zombie");
		CompoundTag plain = dataOf(root, "minecraft:armor_stand");
		if (mob == null) return "the capture carries no zombie";
		if (plain == null) return "the capture carries no armor stand";
		for (String key : AI_KEYS) {
			if (!mob.contains(key)) return "the zombie's data carries no " + key;
			if (plain.contains(key)) return "the armor stand's data carries " + key + ", so the key is not the AI overlay";
		}
		// The generic overlay is every entity's: the control has it too, so its presence on the mob means nothing.
		for (String key : List.of("tick_count", "random")) {
			if (!mob.contains(key)) return "the zombie's data carries no " + key;
			if (!plain.contains(key)) return "the armor stand's data carries no " + key;
		}
		return "ok";
	}

	private static CompoundTag dataOf(CompoundTag root, String id) {
		for (Tag tag : root.getList("entities").orElseThrow()) {
			var entry = (CompoundTag) tag;
			var data = entry.getCompound("data").orElseThrow();
			if (id.equals(data.getString("id").orElse(""))) return data;
		}
		return null;
	}
}
