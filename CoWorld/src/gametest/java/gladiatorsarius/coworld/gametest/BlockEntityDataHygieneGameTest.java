package gladiatorsarius.coworld.gametest;

import gladiatorsarius.coworld.gametest.support.GameTestCapture;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;

/**
 * The block-entity data a live chest produces, after the adapter's canonical data hygiene.
 *
 * <p>adapter.md strips {@code keepPacked} and the duplicated {@code x}, {@code y} and {@code z} keys from
 * {@code block_entities.data}, so the same native block entity hashes the same whether it came from a live block
 * entity or from a pending NBT entry. Only a live chunk holds a real chest with a real save path, so this runs at the
 * end-of-tick tail.
 */
public final class BlockEntityDataHygieneGameTest {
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

		GameTestCapture.onceAtServerTail(helper, "block entity data", level -> {
			CompoundTag root = GameTestCapture.rootAt(level, GameTestCapture.chunkOf(pos));
			return problem(root, pos);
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
			return itemProblem(data);
		}
		return "no block entity entry at " + pos;
	}

	/** The chest's own contents, by item id and count rather than by a substring of the whole compound. */
	private static String itemProblem(CompoundTag data) {
		var items = data.getList("items").or(() -> data.getList("Items")).orElseThrow();
		if (items.isEmpty()) return "the captured chest carries no items";
		var entry = items.getCompound(0).orElseThrow();
		String id = entry.getString("id").orElse("");
		if (!"minecraft:diamond".equals(id)) {
			return "the captured chest holds " + id + " instead of minecraft:diamond";
		}
		int count = entry.getInt("count").or(() -> entry.getInt("Count")).orElse(-1);
		return count == 3 ? "ok" : "the captured chest holds " + count + " diamonds instead of 3";
	}
}
