package gladiatorsarius.coworld.common.hash;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkHeightmapRestoreTest {
	private static final LevelHeightAccessor HEIGHT = LevelHeightAccessor.create(-64, 384);

	@Test
	void preservesNativeWordsBoundariesAndAsymmetricColumns() {
		var source = new SimpleBitStorage(9, 256);
		source.set(12 * 16 + 5, 384);
		source.set(5 * 16 + 12, 17);
		source.set(255, 63);
		String key = Heightmap.Types.MOTION_BLOCKING.getSerializationKey();
		var row = row(key, source.getRaw());
		var staged = ChunkHeightmapRestore.stage(rows(row), HEIGHT).getFirst();
		assertEquals(Heightmap.Types.MOTION_BLOCKING, staged.type());
		assertArrayEquals(source.getRaw(), staged.cells().getRaw());
		assertEquals(384, staged.cells().get(12 * 16 + 5));
		assertEquals(17, staged.cells().get(5 * 16 + 12));
		assertEquals(0, staged.cells().get(0));
		staged.cells().set(0, 1);
		assertArrayEquals(source.getRaw(), row.getLongArray("data").orElseThrow());
	}

	@Test
	void retainsPresentTypesOnlyAndAllowsAnEmptyList() {
		var staged = ChunkHeightmapRestore.stage(rows(row("MOTION_BLOCKING", new long[37]),
			row("WORLD_SURFACE", new long[37])), HEIGHT);
		assertEquals(2, staged.size());
		assertEquals(Heightmap.Types.MOTION_BLOCKING, staged.getFirst().type());
		assertEquals(Heightmap.Types.WORLD_SURFACE, staged.getLast().type());
		assertTrue(ChunkHeightmapRestore.stage(new ListTag(), HEIGHT).isEmpty());
	}

	@Test
	void rejectsWrongWordCountForTheActualDestinationHeight() {
		var recorded = rows(row("WORLD_SURFACE", new long[37]));
		assertThrows(IllegalArgumentException.class, () -> ChunkHeightmapRestore.stage(recorded,
			LevelHeightAccessor.create(-64, 128)));
		assertThrows(IllegalArgumentException.class, () -> ChunkHeightmapRestore.stage(
			rows(row("WORLD_SURFACE", new long[38])), HEIGHT));
	}

	@Test
	void refusesValuesAboveTheHighestLegalColumn() {
		var bytes = new SimpleBitStorage(9, 256);
		bytes.set(255, 385);
		assertThrows(IllegalArgumentException.class, () -> ChunkHeightmapRestore.stage(
			rows(row("WORLD_SURFACE", bytes.getRaw())), HEIGHT));
	}

	@Test
	void refusesUnknownDuplicateOrUnorderedTypes() {
		var first = row("MOTION_BLOCKING", new long[37]);
		var second = row("WORLD_SURFACE", new long[37]);
		assertThrows(IllegalArgumentException.class, () -> ChunkHeightmapRestore.stage(rows(second, first), HEIGHT));
		assertThrows(IllegalArgumentException.class, () -> ChunkHeightmapRestore.stage(rows(first, first), HEIGHT));
		assertThrows(IllegalArgumentException.class, () -> ChunkHeightmapRestore.stage(
			rows(row("minecraft:world_surface", new long[37])), HEIGHT));
	}

	@Test
	void acceptsOneRowForEveryTypeTheNativeEnumCarries() {
		var keys = Arrays.stream(Heightmap.Types.values()).map(Heightmap.Types::getSerializationKey).sorted().toList();
		var list = rows();
		for (var key : keys) list.add(row(key, new long[37]));
		assertEquals(keys.size(), ChunkHeightmapRestore.stage(list, HEIGHT).size(),
			"every type is one row, so the whole enum is still within the count the snapshot may carry");
	}

	@Test
	void refusesADestinationWithoutAnyHeight() {
		var refused = assertThrows(IllegalArgumentException.class,
			() -> ChunkHeightmapRestore.stage(rows(row("WORLD_SURFACE", new long[0])), LevelHeightAccessor.create(-64, 0)));
		assertEquals("invalid snapshot heightmap range or count", refused.getMessage());
	}

	@Test
	void packsByADestinationHeightThatIsAPowerOfTwo() {
		// 256 cells to 384 make nine bits a cell; 255 would make eight, so the words follow the height and not a neighbour.
		var height = LevelHeightAccessor.create(-64, 256);
		assertEquals(1, ChunkHeightmapRestore.stage(rows(row("WORLD_SURFACE", new long[37])), height).size());
		assertThrows(IllegalArgumentException.class,
			() -> ChunkHeightmapRestore.stage(rows(row("WORLD_SURFACE", new long[32])), height));
	}

	@Test
	void packsAWordCountThatDividesTheCellsEvenly() {
		// A height of 200 packs eight cells a word, so 256 cells are 32 words with no remainder to round up.
		var height = LevelHeightAccessor.create(-64, 200);
		assertEquals(1, ChunkHeightmapRestore.stage(rows(row("WORLD_SURFACE", new long[32])), height).size());
		assertThrows(IllegalArgumentException.class,
			() -> ChunkHeightmapRestore.stage(rows(row("WORLD_SURFACE", new long[33])), height));
	}

	private static CompoundTag row(String type, long[] nativeWords) {
		var tag = new CompoundTag();
		tag.putString("type", type);
		tag.putLongArray("data", nativeWords);
		return tag;
	}

	private static ListTag rows(CompoundTag... values) {
		var list = new ListTag();
		for (var value : values) list.add(value);
		return list;
	}
}
