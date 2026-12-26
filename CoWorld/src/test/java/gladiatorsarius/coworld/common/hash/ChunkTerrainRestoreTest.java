package gladiatorsarius.coworld.common.hash;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.levelgen.Heightmap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChunkTerrainRestoreTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void acceptsExactlyTheDefaultFullChunkHeightmapTypes() {
		assertDoesNotThrow(() -> ChunkTerrainRestore.requireFullHeightmaps(fullMaps()));
	}

	@Test
	void refusesToLetTheVanillaConstructorInventAnyMissingDefaultMap() {
		var all = fullMaps();
		for (var omitted : all) {
			var incomplete = all.stream().filter(layer -> layer != omitted).toList();
			assertThrows(IllegalArgumentException.class, () -> ChunkTerrainRestore.requireFullHeightmaps(incomplete));
		}
		assertThrows(IllegalArgumentException.class, () -> ChunkTerrainRestore.requireFullHeightmaps(List.of()));
	}

	@Test
	void acceptsAPresentOptionalMapWithoutSubstitutingItForADefault() {
		var maps = new ArrayList<>(fullMaps());
		maps.add(layer(Heightmap.Types.WORLD_SURFACE_WG));
		assertDoesNotThrow(() -> ChunkTerrainRestore.requireFullHeightmaps(maps));
		maps.removeIf(row -> row.type() == Heightmap.Types.WORLD_SURFACE);
		assertThrows(IllegalArgumentException.class, () -> ChunkTerrainRestore.requireFullHeightmaps(maps));
	}

	private static List<ChunkHeightmapRestore.Layer> fullMaps() {
		return List.of(layer(Heightmap.Types.WORLD_SURFACE), layer(Heightmap.Types.OCEAN_FLOOR),
			layer(Heightmap.Types.MOTION_BLOCKING), layer(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES));
	}

	private static ChunkHeightmapRestore.Layer layer(Heightmap.Types type) {
		return new ChunkHeightmapRestore.Layer(type, new SimpleBitStorage(9, 256));
	}
}
