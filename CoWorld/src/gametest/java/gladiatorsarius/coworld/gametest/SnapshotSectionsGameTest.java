package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.common.hash.CanonicalReader;
import gladiatorsarius.coworld.common.hash.RngCapture;
import gladiatorsarius.coworld.gametest.support.TickProbe;
import gladiatorsarius.coworld.server.rejoin.ChunkHashComparer;
import gladiatorsarius.coworld.server.sync.ChunkSnapshotSender;
import gladiatorsarius.coworld.server.sync.ServerChunkCaptures;
import gladiatorsarius.coworld.server.sync.ServerChunkRandoms;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The format-1 sections of the real server's capture, filled from live world state.
 *
 * <p>Unit tests exercise the same writers over synthetic chunks. These run the capture at the completed tick tail of a
 * live level, so a section that silently stopped reading the real runtime - a renamed field, a moved queue - fails here
 * instead of on a server. A unit test cannot reach that: the capture refuses while the level is handling a tick.
 */
public final class SnapshotSectionsGameTest {
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;

	/** Returns null when the root is right, or the reason it is not. */
	private interface Check {
		String problem(CompoundTag root);
	}

	private static RngCapture.PartitionState seed(long value) {
		var draws = new CompoundTag();
		draws.putString("kind", RngCapture.State.LEGACY);
		draws.putLong("seed", value);
		draws.putByte("have_next_next_gaussian", (byte) 0);
		draws.putDouble("next_next_gaussian", 0.0);
		draws.putInt("position_state", 0);
		return RngCapture.PartitionState.read(draws);
	}

	private static void captureAtTickTail(GameTestHelper helper, BlockPos target,
			ServerChunkCaptures.Entities entities, Check check) {
		var result = new AtomicReference<String>("not run");
		var probe = TickProbe.open(server -> {
			if (!"not run".equals(result.get())) return true;
			try {
				var level = helper.getLevel();
				var chunkPos = new ChunkPos(target.getX() >> 4, target.getZ() >> 4);
				var captures = new ServerChunkCaptures(dimension -> level, entities,
					new ServerChunkRandoms(ignored -> seed(11L)), LIMITS);
				byte[] bytes = captures.capture(
					new ChunkHashComparer.ChunkKey(level.dimension().identifier(), chunkPos),
					new ChunkSnapshotSender.Boundary(level.getGameTime(), 1L, 0L)).bytes().orElseThrow();
				String problem = check.problem(CanonicalReader.decodeRoot(bytes, LIMITS));
				result.set(problem == null ? "ok" : problem);
			} catch (RuntimeException failed) {
				result.set("failed: " + failed);
			}
			return true;
		});
		helper.succeedWhen(() -> {
			probe.assertNoFailure(helper);
			helper.assertTrue("ok".equals(result.get()), "snapshot section: " + result.get());
		});
	}

	@GameTest
	public void blockEntitiesCarryALiveChestWithItsItems(GameTestHelper helper) {
		var pos = helper.absolutePos(new BlockPos(2, 1, 2));
		helper.getLevel().setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
		var placed = helper.getLevel().getBlockEntity(pos);
		if (!(placed instanceof ChestBlockEntity chest)) {
			throw new IllegalStateException("no chest block entity at " + pos + ": " + placed);
		}
		chest.setItem(0, new ItemStack(Items.DIAMOND, 3));

		captureAtTickTail(helper, pos, (level, chunk) -> List.of(), root -> {
			var list = root.getList("block_entities").orElseThrow();
			for (Tag tag : list) {
				var entry = (CompoundTag) tag;
				if (entry.getInt("x").orElse(Integer.MIN_VALUE) != pos.getX()
					|| entry.getInt("y").orElse(Integer.MIN_VALUE) != pos.getY()
					|| entry.getInt("z").orElse(Integer.MIN_VALUE) != pos.getZ()) {
					continue;
				}
				var data = entry.getCompound("data").orElseThrow();
				if (!"minecraft:chest".equals(data.getString("id").orElse(""))) {
					return "block entity id is " + data.getString("id").orElse("<none>");
				}
				return data.toString().contains("minecraft:diamond")
					? null : "the chest's captured items lost the diamond";
			}
			return "no block entity entry at " + pos;
		});
	}

	@GameTest
	public void entitiesCarryALiveEntity(GameTestHelper helper) {
		var pos = helper.absolutePos(new BlockPos(1, 1, 1));
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, pos);

		captureAtTickTail(helper, pos, (level, chunk) -> List.of(stand), root -> {
			var list = root.getList("entities").orElseThrow();
			for (Tag tag : list) {
				var entry = (CompoundTag) tag;
				var data = entry.getCompound("data").orElseThrow();
				if (!"minecraft:armor_stand".equals(data.getString("id").orElse(""))) continue;
				if (!entry.contains("uuid")) return "the entity entry carries no uuid";
				var recordedPos = data.getList("Pos").orElseThrow();
				double x = ((DoubleTag) recordedPos.get(0)).doubleValue();
				double z = ((DoubleTag) recordedPos.get(2)).doubleValue();
				if (Math.abs(x - stand.getX()) > 1.0 || Math.abs(z - stand.getZ()) > 1.0) {
					return "the captured entity is at " + x + "," + z + " but was spawned at "
						+ stand.getX() + "," + stand.getZ();
				}
				return null;
			}
			return "the captured entities list has no armor stand";
		});
	}

	@GameTest
	public void scheduledBlockTicksCarryAQueuedTick(GameTestHelper helper) {
		var pos = helper.absolutePos(new BlockPos(3, 1, 3));
		var level = helper.getLevel();
		level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
		level.scheduleTick(pos, Blocks.STONE, 20);
		long due = level.getGameTime() + 20;

		captureAtTickTail(helper, pos, (at, chunk) -> List.of(),
			root -> tickProblem(root, "block_ticks", pos, due));
	}

	@GameTest
	public void scheduledFluidTicksCarryAQueuedTick(GameTestHelper helper) {
		var pos = helper.absolutePos(new BlockPos(4, 1, 4));
		var level = helper.getLevel();
		level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
		level.scheduleTick(pos, Fluids.WATER, 20);

		// Water schedules its own spread tick and the queue keeps one entry per position and type, so the due
		// tick is the level's rather than the one asked for. The entry and its target are what matter here.
		captureAtTickTail(helper, pos, (at, chunk) -> List.of(),
			root -> tickTargetProblem(root, "fluid_ticks", pos, "minecraft:water"));
	}

	/**
	 * One capture of one live chunk carries every section from that chunk at once.
	 *
	 * <p>The per-section tests each prove one writer reads live state. This proves the root they all land in stays
	 * coherent when the chunk holds a block, a block entity, an entity, a queued tick and chunk metadata together, which
	 * is the shape a real offloaded chunk has: a writer that stopped contributing once another section was present, or a
	 * section dropped from the root, fails here and not in the field.
	 */
	@GameTest
	public void oneRootCarriesEverySectionOfTheLiveChunk(GameTestHelper helper) {
		var level = helper.getLevel();
		// One column, four heights. Every position is in the same chunk by construction, so a plot whose corner sits
		// near a chunk edge cannot split the sections this test asks one root to carry; side by side, the queued tick
		// and the stand fell into the next chunk whenever the origin was within four blocks of the edge.
		var column = helper.absolutePos(new BlockPos(1, 1, 1));
		var chestPos = column.above(2);
		var tickPos = column.above(4);
		var standPos = column.above(6);
		level.setBlockAndUpdate(column, Blocks.GOLD_BLOCK.defaultBlockState());
		level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
		if (!(level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest)) {
			throw new IllegalStateException("no chest block entity at " + chestPos);
		}
		chest.setItem(0, new ItemStack(Items.DIAMOND, 2));
		level.setBlockAndUpdate(tickPos, Blocks.STONE.defaultBlockState());
		level.scheduleTick(tickPos, Blocks.STONE, 20);
		var stand = helper.spawn(EntityTypes.ARMOR_STAND, standPos);

		captureAtTickTail(helper, column, (at, chunk) -> List.of(stand), root -> {
			var blocks = root.getList("blocks").orElseThrow();
			if (!blocks.toString().contains("minecraft:gold_block")) {
				return "the blocks section does not carry the gold block that was placed: " + blocks;
			}
			var blockEntities = root.getList("block_entities").orElseThrow();
			if (!blockEntities.toString().contains("minecraft:diamond")) {
				return "the block_entities section does not carry the chest's diamond: " + blockEntities;
			}
			var entities = root.getList("entities").orElseThrow();
			if (!entities.toString().contains("minecraft:armor_stand")) {
				return "the entities section does not carry the spawned armor stand: " + entities;
			}
			var ticks = root.getList("block_ticks").orElseThrow();
			if (!ticks.toString().contains("minecraft:stone")) {
				return "the block_ticks section does not carry the queued stone tick: " + ticks;
			}
			var extra = root.getCompound("extra").orElseThrow();
			if (!extra.contains("biomes") || !extra.contains("heightmaps")) {
				return "the extra section does not carry the chunk's biomes and heightmaps: " + extra.keySet();
			}
			if (!root.getCompound("redstone").orElseThrow().isEmpty()
				|| !root.getCompound("mod_data").orElseThrow().isEmpty()) {
				return "format 1 must carry empty redstone and mod_data roots";
			}
			return null;
		});
	}

	@GameTest
	public void formatOneCarriesNoRedstoneOrModData(GameTestHelper helper) {
		captureAtTickTail(helper, helper.absolutePos(new BlockPos(0, 1, 0)), (level, chunk) -> List.of(), root -> {
			if (!root.getCompound("redstone").orElseThrow().isEmpty()) return "the redstone root is not empty";
			if (!root.getCompound("mod_data").orElseThrow().isEmpty()) return "the mod_data root is not empty";
			return null;
		});
	}

	private static String tickTargetProblem(CompoundTag root, String section, BlockPos pos, String target) {
		var list = root.getList(section).orElseThrow();
		for (Tag tag : list) {
			var entry = (CompoundTag) tag;
			if (entry.getInt("x").orElse(Integer.MIN_VALUE) != pos.getX()
				|| entry.getInt("y").orElse(Integer.MIN_VALUE) != pos.getY()
				|| entry.getInt("z").orElse(Integer.MIN_VALUE) != pos.getZ()) {
				continue;
			}
			if (!target.equals(entry.getString("target").orElse(""))) {
				return section + " recorded target " + entry.getString("target").orElse("<none>");
			}
			if (entry.getLong("due_tick").orElse(Long.MIN_VALUE) < 0) return section + " recorded no due tick";
			return null;
		}
		return section + " has no entry at " + pos;
	}

	private static String tickProblem(CompoundTag root, String section, BlockPos pos, long due) {
		var list = root.getList(section).orElseThrow();
		boolean found = false;
		long first = Long.MIN_VALUE;
		for (Tag tag : list) {
			var entry = (CompoundTag) tag;
			if (entry.getInt("x").orElse(Integer.MIN_VALUE) != pos.getX()
				|| entry.getInt("y").orElse(Integer.MIN_VALUE) != pos.getY()
				|| entry.getInt("z").orElse(Integer.MIN_VALUE) != pos.getZ()) {
				continue;
			}
			found = true;
			long recorded = entry.getLong("due_tick").orElse(Long.MIN_VALUE);
			if (recorded == due) return null;
			if (first == Long.MIN_VALUE) first = recorded;
		}
		if (!found) return section + " has no entry at " + pos;
		return section + " recorded due_tick " + first + " at that position, expected " + due;
	}
}
