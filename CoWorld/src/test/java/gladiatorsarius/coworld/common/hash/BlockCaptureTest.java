package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockCaptureTest {
	private static final CanonicalReader.Limits LIMITS = new CanonicalReader.Limits(1 << 20, 8, 1 << 20);

	@BeforeAll
	static void bootstrapRegistries() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void anAllAirChunkWritesNoSectionAtAll() {
		var sections = new LevelChunkSection[] {
			SectionFixture.of(air(), Map.of()),
			SectionFixture.of(air(), Map.of()),
		};

		assertTrue(blocks(sections).isEmpty());
	}

	@Test
	void onlyTheSectionThatHoldsABlockIsWritten() {
		var sections = new LevelChunkSection[] {
			SectionFixture.of(air(), Map.of()),
			SectionFixture.of(stone(), Map.of(cell(1, 0, 0), dirt())),
			SectionFixture.of(air(), Map.of()),
		};

		var blocks = blocks(sections);

		assertEquals(1, blocks.size());
		assertEquals(16, ((IntTag) ((CompoundTag) blocks.get(0)).get(BlockSectionFormat.Y)).value());
	}

	@Test
	void theSectionDecodesBackToTheCellsTheCaptureRead() {
		var sections = new LevelChunkSection[] {
			SectionFixture.of(stone(), Map.of(cell(3, 4, 5), dirt(), cell(15, 15, 15), air())),
		};

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks(sections).get(0));

		assertEquals("minecraft:dirt", section.entry(cell(3, 4, 5)).state());
		assertEquals("minecraft:air", section.entry(cell(15, 15, 15)).state());
		assertEquals("minecraft:stone", section.entry(cell(0, 0, 0)).state());
	}

	@Test
	void theSameContentEncodesIdenticallyWhateverOrderTheStatesWereFirstSeen() {
		var forward = new LinkedHashMap<Integer, BlockState>();
		forward.put(cell(0, 0, 0), stone());
		forward.put(cell(1, 1, 1), dirt());
		var backward = new LinkedHashMap<Integer, BlockState>();
		backward.put(cell(1, 1, 1), dirt());
		backward.put(cell(0, 0, 0), stone());

		assertArrayEquals(bytes(new LevelChunkSection[] {SectionFixture.of(air(), forward)}),
			bytes(new LevelChunkSection[] {SectionFixture.of(air(), backward)}));
	}

	/** The documented canonical bytes of one captured section: air everywhere, stone at cells 0 and 4095. */
	private static final String GOLDEN_SECTION_BYTES = "0a0000000100000006626c6f636b7309000000010a0000000300000004646174610c00000040000000000000000100000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "0000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
		+ "000000000000000000000000000000000000000000000000000000000000000000000000000080000000000000000000000770616c657474"
		+ "6509000000020a000000020000000a70726f706572746965730a00000000000000057374617465080000000d6d696e6563726166743a6169"
		+ "720a000000020000000a70726f706572746965730a00000000000000057374617465080000000f6d696e6563726166743a73746f6e650000"
		+ "00017903fffffff0";

	@Test
	void theCapturedSectionBytesAreTheDocumentedOnes() {
		var cells = new java.util.HashMap<Integer, BlockState>();
		for (int cell = 0; cell < BlockSectionFormat.CELLS; cell++) cells.put(cell, air());
		cells.put(cell(0, 0, 0), stone());
		cells.put(cell(15, 15, 15), stone());

		var writer = new CanonicalWriter().rootCompound();
		BlockCapture.capture(new LevelChunkSection[] {SectionFixture.of(air(), cells)}, -16, writer);

		assertEquals(GOLDEN_SECTION_BYTES, java.util.HexFormat.of().formatHex(writer.end().toByteArray()));
	}

	@Test
	void aSectionThatHeldOneBlockAndIsAirAgainWritesNoRow() {
		var section = SectionFixture.of(air(), Map.of(cell(0, 0, 0), stone()));
		section.setBlockState(0, 0, 0, air());

		assertTrue(section.getStates().maybeHas(state -> !state.isAir()),
			"the native palette still remembers the stone, so only the cells can answer this");
		assertTrue(blocks(new LevelChunkSection[] {section}).isEmpty(), "an all-air section is absent from the list");
	}

	@Test
	void thePaletteIsWrittenInCanonicalOrder() {
		var sections = new LevelChunkSection[] {
			SectionFixture.of(stone(), Map.of(cell(0, 0, 0), dirt(), cell(1, 0, 0), air())),
		};

		var section = BlockSectionFormat.decodeSection((CompoundTag) blocks(sections).get(0));

		assertEquals("minecraft:air", section.palette().get(0).state());
		assertEquals("minecraft:dirt", section.palette().get(1).state());
		assertEquals("minecraft:stone", section.palette().get(2).state());
	}

	private static net.minecraft.nbt.ListTag blocks(LevelChunkSection[] sections) {
		return CanonicalReader.decodeRoot(bytes(sections), LIMITS).getList("blocks").orElseThrow();
	}

	private static byte[] bytes(LevelChunkSection[] sections) {
		var writer = new CanonicalWriter().rootCompound();
		BlockCapture.capture(sections, 0, writer);
		return writer.end().toByteArray();
	}

	private static BlockState air() {
		return Blocks.AIR.defaultBlockState();
	}

	private static BlockState stone() {
		return Blocks.STONE.defaultBlockState();
	}

	private static BlockState dirt() {
		return Blocks.DIRT.defaultBlockState();
	}

	private static int cell(int x, int y, int z) {
		return BlockSectionFormat.cellIndex(x, y, z);
	}
}
