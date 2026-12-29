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

import java.util.ArrayList;
import java.util.List;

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
		var blocks = new ListTag();
		blocks.add(section(-16, cells(4095), "minecraft:stone", new CompoundTag()));
		var lit = new CompoundTag();
		lit.putString("lit", "true");
		blocks.add(section(0, cells(0), "minecraft:redstone_lamp", lit));

		var staged = BlockSnapshotRestore.stage(blocks, HEIGHT);

		assertEquals(2, staged.size());
		assertSame(Blocks.STONE.defaultBlockState(), staged.get(0).get(15, 15, 15));
		assertSame(Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true),
			staged.get(1).get(0, 0, 0));
		assertSame(Blocks.AIR.defaultBlockState(), staged.get(1).get(15, 15, 15));
	}

	@Test
	void aSectionTheListDoesNotNameIsAllAir() {
		var blocks = new ListTag();
		blocks.add(section(-16, cells(0), "minecraft:stone", new CompoundTag()));

		var staged = BlockSnapshotRestore.stage(blocks, HEIGHT);

		assertSame(Blocks.AIR.defaultBlockState(), staged.get(1).get(0, 0, 0));
	}

	@Test
	void anEmptyListStagesEverySectionAsAir() {
		var staged = BlockSnapshotRestore.stage(new ListTag(), HEIGHT);

		assertEquals(2, staged.size());
		assertSame(Blocks.AIR.defaultBlockState(), staged.get(0).get(0, 0, 0));
	}

	@Test
	void rejectsAnUnalignedDestinationHeight() {
		assertThrows(IllegalArgumentException.class,
			() -> BlockSnapshotRestore.stage(new ListTag(), LevelHeightAccessor.create(-16, 15)));
	}

	@Test
	void rejectsUnknownBlockInsteadOfUsingTheRegistryDefault() {
		var blocks = new ListTag();
		blocks.add(section(-16, cells(0), "test:missing", new CompoundTag()));

		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsAnImplicitNamespace() {
		var blocks = new ListTag();
		blocks.add(section(-16, cells(0), "stone", new CompoundTag()));

		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsMissingPropertiesRatherThanUsingDefaults() {
		var blocks = new ListTag();
		blocks.add(section(-16, cells(0), "minecraft:redstone_lamp", new CompoundTag()));

		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsAPropertyTheStateDoesNotDeclare() {
		var blocks = new ListTag();
		var properties = new CompoundTag();
		properties.putString("facing", "north");
		blocks.add(section(-16, cells(0), "minecraft:stone", properties));

		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	@Test
	void rejectsASectionOutsideTheDestinationHeight() {
		var blocks = new ListTag();
		blocks.add(section(16, cells(0), "minecraft:stone", new CompoundTag()));

		assertThrows(IllegalArgumentException.class, () -> BlockSnapshotRestore.stage(blocks, HEIGHT));
	}

	private static int[] cells(int stoneAt) {
		int[] cells = new int[BlockSectionFormat.CELLS];
		cells[stoneAt] = 1;
		return cells;
	}

	private static CompoundTag section(int y, int[] cells, String state, CompoundTag properties) {
		var palette = new ArrayList<BlockSectionFormat.PaletteEntry>(2);
		palette.add(new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()));
		palette.add(new BlockSectionFormat.PaletteEntry(state, properties));
		return BlockSectionFormat.encode(y, List.copyOf(palette), cells);
	}
}
