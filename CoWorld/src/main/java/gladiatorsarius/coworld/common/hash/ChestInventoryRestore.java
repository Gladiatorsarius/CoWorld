package gladiatorsarius.coworld.common.hash;

import gladiatorsarius.coworld.common.hash.AdapterAccessor.FieldAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Restores only the persisted inventory of one closed, plain vanilla chest without replacing the live entity. */
public final class ChestInventoryRestore {
	private static final Set<String> SAVED_FIELDS = Set.of("id", "CustomName", "Items", "components");
	private static FieldAccessor items;

	private ChestInventoryRestore() {}

	private static synchronized FieldAccessor inventoryField() {
		if (items == null) {
			try {
				items = AdapterAccessor.field(BlockEntityCapture.SITE, ChestBlockEntity.class, "items", NonNullList.class);
			} catch (AdapterAccessor.Mismatch mismatch) {
				throw new IllegalStateException("native chest inventory access unavailable", mismatch);
			}
		}
		return items;
	}

	/**
	 * The owning caller supplies a real completed tail, current attempt, an independently paused resident chunk
	 * and independently verified source evidence that this was a normal, single chest with no viewers, including
	 * spectators, at capture. The saved block-entity ID alone proves neither chest shape nor viewers. Keep the pause
	 * through other snapshot components and
	 * through failures. This does not update clients, comparators, neighbors or non-inventory chest state.
	 */
	public static void replaceAtPausedTickTail(ServerLevel level, LevelChunk target, BlockPos selected,
			SnapshotEnvelopeBatch batch) {
		var pos = selected.immutable();
		var chunk = target.getPos();
		if (!level.getServer().isSameThread() || level.isHandlingTick() || target.getLevel() != level
			|| level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) != target) {
			throw new IllegalStateException("not the resident destination chunk at its paused chest boundary");
		}
		if (!batch.unit().dimension().equals(level.dimension().identifier()) || !batch.unit().chunks().equals(Set.of(chunk))
			|| !BlockEventCapture.inChunk(pos, chunk.x(), chunk.z()) || pos.getY() < level.getMinY()
			|| (long) pos.getY() >= (long) level.getMinY() + level.getHeight()) {
			throw new IllegalArgumentException("native chest inventory restore requires a selected position in the exact singleton unit");
		}
		var snapshot = batch.copySelectedBlockEntityRow(chunk, pos);
		if (snapshot.completedTick() != level.getGameTime()) throw new IllegalArgumentException("native chest inventory restore tick mismatch");
		if (SnapshotAdapter.load().isEmpty()) throw new IllegalStateException("snapshot adapter unavailable");
		var state = target.getBlockState(pos);
		var entity = target.getBlockEntities().get(pos);
		if (!state.is(Blocks.CHEST) || state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
			|| entity == null || entity.getClass() != ChestBlockEntity.class || entity.getLevel() != level
			|| entity.isRemoved() || entity.getBlockState() != state || !entity.getBlockPos().equals(pos)
			|| target.getBlockEntityNbt(pos) != null || ChestBlockEntity.getOpenCount(level, pos) != 0) {
			throw new IllegalStateException("destination is not a live closed single vanilla chest");
		}
		var live = (ChestBlockEntity) entity;
		if (hasMenuViewer(level, live)) throw new IllegalStateException("destination chest still has a menu viewer");
		if (!(snapshot.rows().getCompound(0).orElseThrow().get("data") instanceof CompoundTag expected)) {
			throw new IllegalArgumentException("invalid snapshot chest inventory row");
		}
		var registries = level.registryAccess();
		var original = savePlainChest(live, registries);
		requireSamePlainMetadata(original, expected);
		var staged = ChunkBlockEntityRestore.stage(snapshot.rows(), Arrays.asList(target.getSections()), chunk, level, registries).getFirst();
		if (staged.getClass() != ChestBlockEntity.class || !sameSavedRows(expected, savePlainChest((ChestBlockEntity) staged, registries))) {
			throw new IllegalArgumentException("snapshot is not an exact plain vanilla chest");
		}
		var field = inventoryField();
		var current = inventory(field, live);
		var restored = inventory(field, (ChestBlockEntity) staged);
		if (current.size() != 27 || restored.size() != 27) throw new IllegalStateException("unexpected native chest inventory size");
		if (sameSavedRows(original, expected)) return;
		var previous = List.copyOf(current);
		var replacement = restored.stream().map(ItemStack::copy).toList();
		try {
			writeSlots(current, replacement);
			requireInstalled(level, target, pos, live, expected);
			target.markUnsaved();
		} catch (RuntimeException failure) {
			try {
				writeSlots(current, previous);
				requireInstalled(level, target, pos, live, original);
			} catch (RuntimeException rollback) {
				failure.addSuppressed(rollback);
				throw new IllegalStateException("native chest inventory rollback failed; keep the destination paused", failure);
			}
			throw new IllegalStateException("native chest inventory replacement failed and was rolled back", failure);
		}
	}

	static void requireSamePlainMetadata(CompoundTag current, CompoundTag incoming) {
		if (!StringTag.valueOf("minecraft:chest").equals(current.get("id"))
			|| !StringTag.valueOf("minecraft:chest").equals(incoming.get("id"))
			|| !SAVED_FIELDS.containsAll(current.keySet()) || !SAVED_FIELDS.containsAll(incoming.keySet())
			|| !hasEmptyComponents(current) || !hasEmptyComponents(incoming)) {
			throw new IllegalArgumentException("not a plain vanilla chest inventory snapshot");
		}
		if (!Objects.equals(current.get("CustomName"), incoming.get("CustomName"))) {
			throw new IllegalArgumentException("snapshot changes non-inventory chest metadata");
		}
	}

	private static void requireInstalled(ServerLevel level, LevelChunk target, BlockPos pos,
			ChestBlockEntity live, CompoundTag expected) {
		if (target.getBlockEntities().get(pos) != live || live.isRemoved() || live.getLevel() != level
			|| target.getBlockEntityNbt(pos) != null || target.getBlockState(pos) != live.getBlockState()
			|| !sameSavedRows(expected, savePlainChest(live, level.registryAccess()))) {
			throw new IllegalStateException("native chest inventory did not match the saved rows");
		}
	}

	private static boolean hasEmptyComponents(CompoundTag data) {
		return data.get("components") instanceof CompoundTag components && components.isEmpty();
	}

	private static boolean hasMenuViewer(ServerLevel level, ChestBlockEntity chest) {
		for (var player : level.getServer().getPlayerList().getPlayers()) {
			if (!(player.containerMenu instanceof ChestMenu menu)) continue;
			var container = menu.getContainer();
			if (container == chest || container instanceof CompoundContainer pair && pair.contains(chest)) return true;
		}
		return false;
	}

	private static CompoundTag savePlainChest(ChestBlockEntity chest, HolderLookup.Provider registries) {
		var problems = new ProblemReporter.Collector();
		var output = TagValueOutput.createWithContext(problems, registries);
		chest.saveWithFullMetadata(output);
		var saved = output.buildResult();
		if (!problems.isEmpty()) throw new IllegalStateException("native chest save reported an encode problem");
		return BlockEntityCapture.normalize(saved);
	}

	private static boolean sameSavedRows(CompoundTag first, CompoundTag second) {
		return Arrays.equals(ChunkBlockEntityRestore.canonical(first), ChunkBlockEntityRestore.canonical(second));
	}

	private static void writeSlots(NonNullList<ItemStack> slots, List<ItemStack> rows) {
		for (int i = 0; i < slots.size(); i++) slots.set(i, rows.get(i));
	}

	@SuppressWarnings("unchecked")
	private static NonNullList<ItemStack> inventory(FieldAccessor field, ChestBlockEntity chest) {
		return (NonNullList<ItemStack>) field.get(chest);
	}
}
