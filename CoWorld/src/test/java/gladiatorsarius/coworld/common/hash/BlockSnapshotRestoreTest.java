package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BlockSnapshotRestoreTest {
	private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-16, 32);

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void stagesNativePalettesAcrossTheSectionBoundary() {
		var blocks = airChunk();
		at(blocks, 4095).putString("state", "minecraft:stone");
		at(blocks, 4096).putString("state", "minecraft:redstone_lamp");
		at(blocks, 4096).getCompound("properties").orElseThrow().putString("lit", "true");
		var staged = BlockSnapshotRestore.stage(blocks, HEIGHT);
		assertEquals(2, staged.size());
		assertSame(Blocks.STONE.defaultBlockState(), staged.get(0).get(15, 15, 15));
		assertSame(Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true),
			staged.get(1).get(0, 0, 0));
		assertSame(Blocks.AIR.defaultBlockState(), staged.get(1).get(15, 15, 15));
	}

	@Test
	void rejectsAnIncompleteBlockList() {
		var blocks = airChunk();
		blocks.removeLast();
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsDuplicateCoordinatesEvenAtTheExpectedCount() {
		var blocks = airChunk();
		at(blocks, 1).putInt("x", 0);
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsWrongCoordinateTagWithoutCoercion() {
		var blocks = airChunk();
		at(blocks, 0).putLong("y", -16);
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsUnknownBlockInsteadOfUsingTheRegistryDefault() {
		var blocks = airChunk();
		at(blocks, blocks.size() - 1).putString("state", "test:missing");
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsAnImplicitNamespace() {
		var blocks = airChunk();
		at(blocks, 0).putString("state", "air");
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsMissingPropertiesRatherThanUsingDefaults() {
		var blocks = airChunk();
		at(blocks, 0).putString("state", "minecraft:redstone_lamp");
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsUnknownPropertiesEvenAtTheExpectedCount() {
		var blocks = airChunk();
		at(blocks, 0).putString("state", "minecraft:redstone_lamp");
		at(blocks, 0).getCompound("properties").orElseThrow().putString("power", "true");
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsUnknownPropertyValues() {
		var blocks = airChunk();
		at(blocks, 0).putString("state", "minecraft:redstone_lamp");
		at(blocks, 0).getCompound("properties").orElseThrow().putString("lit", "yes");
		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	private static CompoundTag at(ListTag rows, int index) {
		return (CompoundTag) rows.get(index);
	}

	private static ListTag airChunk() {
		var list = new ListTag();
		for (int i = 0; i < 32 * 256; i++) {
			var row = new CompoundTag();
			row.putInt("x", i & 15);
			row.putInt("z", i >>> 4 & 15);
			row.putInt("y", -16 + (i >>> 8));
			row.putString("state", "minecraft:air");
			row.put("properties", new CompoundTag());
			list.add(row);
		}
		return list;
	}
}
