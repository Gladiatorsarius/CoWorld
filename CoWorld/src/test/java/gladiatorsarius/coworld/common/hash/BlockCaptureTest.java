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
