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
 * the part vanilla's save codec drops: navigation, brain and sensing state. The fixture is a villager because the
 * capture writes those three keys for every mob it sees, so a mob with an empty brain would satisfy a mere presence
 * check; a villager carries a real schedule, so the test requires live content: at least one active activity and at
 * least one sensor with a countdown. The armor stand is the control: it carries the generic overlay every entity gets
 * and none of the AI one, so a run that simply wrote the keys for everything would not pass.
 */
public final class EntityAiOverlayGameTest {
	private static final List<String> AI_KEYS = List.of("navigation", "brain_overlay", "sensing");

	@GameTest
	public void aLiveMobCarriesItsAiOverlay(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(1, 1, 1));
		var villager = helper.spawn(EntityTypes.VILLAGER, origin);
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, origin.offset(1, 0, 0));
		GameTestCapture.onceAtServerTail(helper, "entity AI overlay", level -> {
			CompoundTag root = GameTestCapture.rootAt(level, GameTestCapture.chunkOf(origin),
				List.of(villager, stand));
			return problem(root);
		});
	}

	private static String problem(CompoundTag root) {
		CompoundTag mob = dataOf(root, "minecraft:villager");
		CompoundTag plain = dataOf(root, "minecraft:armor_stand");
		if (mob == null) return "the capture carries no villager";
		if (plain == null) return "the capture carries no armor stand";
		for (String key : AI_KEYS) {
			if (!mob.contains(key)) return "the villager's data carries no " + key;
			if (plain.contains(key)) return "the armor stand's data carries " + key + ", so the key is not the AI overlay";
		}
		CompoundTag brain = mob.getCompound("brain_overlay").orElseThrow();
		var activities = brain.getList("active_activities").orElseThrow();
		if (activities.isEmpty()) return "the villager's brain overlay carries no active activity";
		CompoundTag sensors = brain.getCompound("sensors").orElseThrow();
		if (sensors.isEmpty()) return "the villager's brain overlay carries no sensor state";
		boolean counted = false;
		for (String key : sensors.keySet()) {
			if (sensors.getCompound(key).orElseThrow().getLong("time_to_tick").isPresent()) {
				counted = true;
				break;
			}
		}
		if (!counted) return "no sensor in the villager's brain overlay carries a time_to_tick";
		// The generic overlay is every entity's: the control has it too, so its presence on the mob means nothing.
		for (String key : List.of("tick_count", "random")) {
			if (!mob.contains(key)) return "the villager's data carries no " + key;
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
