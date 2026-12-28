package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.ChunkSnapshotCapture;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.common.hash.SnapshotAdapter;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ServerChunkSeeds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The AI overlay a live mob carries, next to an entity that has none.
 *
 * <p>adapter.md splits every entity into persisted NBT and a declared transient overlay, and for a mob the overlay is
 * the part vanilla's save codec drops: navigation, brain and sensing state. Only a live mob has those objects, and the
 * capture refuses while the level is handling a tick, so both entities are captured at the end-of-tick event. The
 * armor stand is the control: it carries the generic overlay every entity gets and none of the AI one, so a run that
 * simply wrote the keys for everything would not pass.
 */
public final class EntityAiOverlayGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final List<String> AI_KEYS = List.of("navigation", "brain_overlay", "sensing");

	@GameTest
	public void aLiveMobCarriesItsAiOverlay(GameTestHelper helper) {
		var origin = helper.absolutePos(new BlockPos(1, 1, 1));
		var zombie = helper.spawn(EntityTypes.ZOMBIE, origin);
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, origin.offset(1, 0, 0));
		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
				byte[] bytes = capture(level, position, List.of(zombie, stand));
				var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
				result.set(problem(root));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "entity AI overlay: " + result.get());
			helper.succeed();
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

	private static byte[] capture(ServerLevel level, ChunkPos position, List<? extends Entity> entities) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), entities, partitions);
	}
}
