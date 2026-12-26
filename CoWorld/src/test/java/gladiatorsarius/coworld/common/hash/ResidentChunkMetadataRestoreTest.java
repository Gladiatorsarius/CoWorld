package gladiatorsarius.coworld.common.hash;

import net.minecraft.world.level.levelgen.Heightmap;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResidentChunkMetadataRestoreTest {
	@Test
	void acceptsExactHeightmapInventory() {
		var maps = Set.of(Heightmap.Types.WORLD_SURFACE, Heightmap.Types.MOTION_BLOCKING);
		assertDoesNotThrow(() -> ResidentChunkMetadataRestore.requireSameInventory(maps, maps));
	}

	@Test
	void refusesToDeleteAResidentHeightmap() {
		assertThrows(IllegalArgumentException.class, () -> ResidentChunkMetadataRestore.requireSameInventory(
			Set.of(Heightmap.Types.WORLD_SURFACE), Set.of(Heightmap.Types.WORLD_SURFACE, Heightmap.Types.WORLD_SURFACE_WG)));
	}

	@Test
	void refusesToCreateAnAbsentHeightmap() {
		assertThrows(IllegalArgumentException.class, () -> ResidentChunkMetadataRestore.requireSameInventory(
			Set.of(Heightmap.Types.WORLD_SURFACE, Heightmap.Types.WORLD_SURFACE_WG), Set.of(Heightmap.Types.WORLD_SURFACE)));
	}

	@Test
	void permitsZeroButRejectsNegativeInhabitedTime() {
		assertEquals(0L, ResidentChunkMetadataRestore.checkedInhabitedTime(0));
		assertThrows(IllegalArgumentException.class, () -> ResidentChunkMetadataRestore.checkedInhabitedTime(-1));
	}
}
