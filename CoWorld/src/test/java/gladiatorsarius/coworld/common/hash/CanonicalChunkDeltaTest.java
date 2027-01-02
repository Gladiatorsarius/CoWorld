package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanonicalChunkDeltaTest {
	/** The overworld: lowest section at -64, so a negative Y is ordinary here. */
	private static final LevelHeightAccessor LEVEL = LevelHeightAccessor.create(-64, 384);
	private static final ChunkPos CHUNK = new ChunkPos(-2, 3);
	private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
	private static final CanonicalReader.Limits LIMITS = CanonicalReader.SNAPSHOT_LIMITS;
	/** In canonical key order, which the format validates: air, andesite, stone. */
	private static final int AIR = 0;
	private static final int ANDESITE = 1;
	private static final int STONE = 2;
	private static final List<BlockSectionFormat.PaletteEntry> AIR_ANDESITE_STONE = List.of(
		new BlockSectionFormat.PaletteEntry("minecraft:air", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:andesite", new CompoundTag()),
		new BlockSectionFormat.PaletteEntry("minecraft:stone", new CompoundTag()));

	@Test
	void refusesARowAboveTheLevelsOwnSections() {
		// The section count comes from the level's height and not from the rows: 384 blocks are 24 sections, so a row
		// for section 24 sits above the top of the level and cannot be a row of this chunk.
		var above = root(section(24, STONE));
		assertThrows(IllegalArgumentException.class, () -> CanonicalChunkDelta.between(LEVEL, CHUNK, above, above));
	}

	@Test
	void identicalRootsDifferNowhere() {
		assertEquals(List.of(), CanonicalChunkDelta.between(LEVEL, CHUNK, root(section(5, STONE)), root(section(5, STONE))));
	}

	@Test
	void everyDifferingSlotIsNamedWithBothStates() {
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, root(section(5, STONE, STONE)), root(section(5, STONE, ANDESITE)));

		// No cap: the install's own diff stops at two, this one describes the whole chunk.
		assertEquals(1, slots.size());
		var slot = slots.getFirst();
		assertEquals(slot(1, 5 * 16, 0), slot.position());
		assertEquals("minecraft:stone", slot.before().id());
		assertEquals("minecraft:andesite", slot.after().id());
	}

	@Test
	void theWalkIsSectionBySectionThenCanonicalCellOrder() {
		// The first root is air everywhere; the second carries two sections, so the answer can only be in the format's
		// own order: sections ascending by Y, then cells in (y, z, x) order.
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, root(), root(section(6, STONE), section(7, STONE, ANDESITE)));

		assertEquals(List.of(slot(0, 6 * 16, 0), slot(0, 7 * 16, 0), slot(1, 7 * 16, 0)),
			slots.stream().map(CanonicalChunkDelta.Slot::position).toList());
	}

	@Test
	void aSectionOnlyOneSideCarriesIsAirOnTheOther() {
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, root(), root(section(0, STONE)));

		assertEquals(1, slots.size());
		assertEquals("minecraft:air", slots.getFirst().before().id());
		assertEquals("minecraft:stone", slots.getFirst().after().id());
	}

	@Test
	void aPropertyDifferenceIsNotTheSameBlock() {
		var snowyFalse = new CompoundTag();
		snowyFalse.putString("snowy", "false");
		var snowyTrue = new CompoundTag();
		snowyTrue.putString("snowy", "true");
		var beforePalette = List.of(new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowyFalse));
		var afterPalette = List.of(new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowyFalse),
			new BlockSectionFormat.PaletteEntry("minecraft:grass_block", snowyTrue));

		int[] beforeCells = new int[BlockSectionFormat.CELLS];
		int[] afterCells = new int[BlockSectionFormat.CELLS];
		afterCells[BlockSectionFormat.cellIndex(2, 3, 4)] = 1;
		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK,
			root(sectionAt(0, beforePalette, beforeCells)), root(sectionAt(0, afterPalette, afterCells)));

		assertEquals(1, slots.size());
		assertEquals(slot(2, 3, 4), slots.getFirst().position());
		assertEquals("minecraft:grass_block[snowy=false]", slots.getFirst().before().id());
		assertEquals("minecraft:grass_block[snowy=true]", slots.getFirst().after().id());
	}

	@Test
	void aRootWithoutABlockListIsRefusedRatherThanCompared() {
		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, new CompoundTag(), root(section(0, 1))));
	}

	@Test
	void anUnchangedChunkThatBreaksARuleIsStillRefused() {
		// The unchanged path builds no cell; the rules are still every one the decoded path checks.
		var unordered = root(section(5, STONE), section(5, STONE));

		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, unordered, unordered));
	}

	@Test
	void anUnchangedChunkWithAnUnusedPaletteEntryIsStillRefused() {
		var unused = root(sectionAt(0, AIR_ANDESITE_STONE, new int[BlockSectionFormat.CELLS]));

		assertThrows(IllegalArgumentException.class,
			() -> CanonicalChunkDelta.between(LEVEL, CHUNK, unused, unused));
	}

	private static BlockPos slot(int x, int yOffset, int z) {
		return new BlockPos(CHUNK.getMinBlockX() + x, LEVEL.getMinY() + yOffset, CHUNK.getMinBlockZ() + z);
	}

	private static CompoundTag root(CompoundTag... sections) {
		var list = new ListTag();
		for (var section : sections) {
			list.add(section);
		}
		var root = new CompoundTag();
		root.put("blocks", list);
		return root;
	}

	/**
	 * One section whose cells hold the state each code names, and air elsewhere. The palette is built from the states
	 * the section actually uses, in canonical key order: the format refuses an entry no cell holds, and it refuses a
	 * palette that is not in key order.
	 */
	private static CompoundTag section(int sectionIndex, int... stateCodes) {
		int[] cells = new int[BlockSectionFormat.CELLS];
		var used = new java.util.TreeSet<Integer>();
		used.add(AIR);
		for (int cell = 0; cell < stateCodes.length; cell++) {
			cells[cell] = stateCodes[cell];
			used.add(stateCodes[cell]);
		}
		var palette = new ArrayList<BlockSectionFormat.PaletteEntry>();
		int[] remap = new int[AIR_ANDESITE_STONE.size()];
		for (int code : used) {
			remap[code] = palette.size();
			palette.add(AIR_ANDESITE_STONE.get(code));
		}
		for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) {
			cells[cell] = remap[cells[cell]];
		}
		return sectionAt(sectionIndex, palette, cells);
	}

	private static CompoundTag sectionAt(int sectionIndex, List<BlockSectionFormat.PaletteEntry> palette, int[] cells) {
		return BlockSectionFormat.encode(LEVEL.getMinY() + sectionIndex * 16, palette, cells);
	}

	@Test
	void twoIdenticalRootsInBytesDifferNowhereWithoutBeingDecoded() {
		// The row's palette entry is unused, so the decoder would refuse it: the answer is empty only because the two
		// roots carry the same blocks member and neither one is decoded.
		byte[] bytes = encode(blocks(sectionAt(0, AIR_ANDESITE_STONE, new int[BlockSectionFormat.CELLS])));

		assertEquals(List.of(), CanonicalChunkDelta.between(LEVEL, CHUNK, bytes, bytes, DIMENSION, LIMITS));
	}

	@Test
	void differingRootsInBytesNameTheirDifferingSlot() {
		byte[] before = encode(blocks(section(5, STONE, STONE)));
		byte[] after = encode(blocks(section(5, STONE, ANDESITE)));

		var slots = CanonicalChunkDelta.between(LEVEL, CHUNK, before, after, DIMENSION, LIMITS);

		assertEquals(1, slots.size());
		assertEquals(slot(1, 5 * 16, 0), slots.getFirst().position());
		assertEquals("minecraft:stone", slots.getFirst().before().id());
		assertEquals("minecraft:andesite", slots.getFirst().after().id());
	}

	/** A canonical snapshot root carrying these blocks, in the envelope the snapshot adapter decodes. */
	private static byte[] encode(ListTag blocks) {
		var root = new CompoundTag();
		root.putInt("hash_format", ChunkSnapshotCapture.HASH_FORMAT);
		root.putString("dimension", DIMENSION.toString());
		root.putInt("chunk_x", CHUNK.x());
		root.putInt("chunk_z", CHUNK.z());
		root.put("blocks", blocks);
		root.put("block_entities", new ListTag());
		root.put("entities", new ListTag());
		root.put("block_ticks", new ListTag());
		root.put("fluid_ticks", new ListTag());
		root.put("redstone", new CompoundTag());
		root.put("mod_data", new CompoundTag());
		var random = new CompoundTag();
		random.putString("kind", RngCapture.State.LEGACY);
		random.putLong("seed", 42L);
		random.putByte("have_next_next_gaussian", (byte) 0);
		random.putDouble("next_next_gaussian", 0.0);
		random.putInt("position_state", 0);
		root.put("random", random);
		var extra = new CompoundTag();
		extra.putString("chunk_status", "minecraft:full");
		extra.putLong("inhabited_time", 0L);
		extra.putByte("light_correct", (byte) 1);
		extra.putLong("sub_tick_count", 7L);
		extra.put("block_events", new ListTag());
		extra.put("biomes", new ListTag());
		extra.put("heightmaps", new ListTag());
		extra.put("light", new ListTag());
		root.put("extra", extra);
		var writer = new CanonicalWriter().rootCompound();
		CanonicalNbt.putAll(root, writer);
		return writer.end().toByteArray();
	}

	private static ListTag blocks(CompoundTag... sections) {
		var list = new ListTag();
		for (var section : sections) list.add(section);
		return list;
	}
}
