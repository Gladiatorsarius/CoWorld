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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The block-entity data a live chest produces, after the adapter's canonical data hygiene.
 *
 * <p>adapter.md strips {@code keepPacked} and the duplicated {@code x}, {@code y} and {@code z} keys from
 * {@code block_entities.data}, so the same native block entity hashes the same whether it came from a live block
 * entity or from a pending NBT entry. Only a live chunk holds a real chest with a real save path, so this runs inside
 * the end-of-tick event.
 */
public final class BlockEntityDataHygieneGameTest {
	private static final CanonicalReader.Limits LIMITS =
		new CanonicalReader.Limits(16 * 1024 * 1024, 32, 4_000_000);
	private static final List<String> PLUMBING = List.of("x", "y", "z", "keepPacked");

	@GameTest
	public void capturedBlockEntityDataCarriesNoPlumbingKeys(GameTestHelper helper) {
		var pos = helper.absolutePos(new BlockPos(2, 1, 2));
		helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
		var placed = helper.getLevel().getBlockEntity(pos);
		if (!(placed instanceof ChestBlockEntity chest)) {
			throw new IllegalStateException("no chest block entity at " + pos + ": " + placed);
		}
		chest.setItem(0, new ItemStack(Items.DIAMOND, 3));

		var result = new AtomicReference<String>("not run");
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!"not run".equals(result.get())) return;
			try {
				var level = helper.getLevel();
				var position = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
				byte[] bytes = capture(level, position);
				var root = SnapshotAdapter.decodeRoot(bytes, LIMITS, level.dimension().identifier(), position);
				result.set(problem(root, pos));
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
		});

		helper.runAfterDelay(4, () -> {
			helper.assertTrue("ok".equals(result.get()), "block entity data: " + result.get());
			helper.succeed();
		});
	}

	private static String problem(CompoundTag root, BlockPos pos) {
		for (Tag tag : root.getList("block_entities").orElseThrow()) {
			var entry = (CompoundTag) tag;
			if (entry.getInt("x").orElse(Integer.MIN_VALUE) != pos.getX()
				|| entry.getInt("y").orElse(Integer.MIN_VALUE) != pos.getY()
				|| entry.getInt("z").orElse(Integer.MIN_VALUE) != pos.getZ()) {
				continue;
			}
			var data = entry.getCompound("data").orElseThrow();
			for (String key : PLUMBING) {
				if (data.contains(key)) return "the captured chest data still carries " + key;
			}
			if (!"minecraft:chest".equals(data.getString("id").orElse(""))) {
				return "the captured block entity id is " + data.getString("id").orElse("<none>");
			}
			return data.toString().contains("minecraft:diamond") ? "ok"
				: "the captured chest lost its items";
		}
		return "no block entity entry at " + pos;
	}

	private static byte[] capture(ServerLevel level, ChunkPos position) {
		var partitions = new RngCapture.Partitions();
		partitions.install(position, new ServerChunkSeeds(new LegacyRandomSource(0x5EEDL))
			.seedFor(new ChunkHashComparer.ChunkKey(level.dimension().identifier(), position)));
		LevelChunk chunk = level.getChunk(position.x(), position.z());
		return ChunkSnapshotCapture.captureAtTickTail(level, chunk, level.getGameTime(), List.of(), partitions);
	}
}
