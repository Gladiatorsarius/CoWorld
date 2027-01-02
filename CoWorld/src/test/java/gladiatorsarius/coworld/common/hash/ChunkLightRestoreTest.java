package gladiatorsarius.coworld.common.hash;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkLightRestoreTest {
	@Test
	void derivesRangeAndSupportedLayersFromNativeDestinationWithoutQueueing() {
		var engine = new LevelLightEngine(new LightChunkGetter() {
			@Override
			public LightChunk getChunkForLighting(int x, int z) {
				throw new AssertionError("light staging consulted a live chunk");
			}

			@Override
			public EmptyBlockGetter getLevel() {
				return EmptyBlockGetter.INSTANCE;
			}
		}, true, false);
		int y = engine.getMinLightSection() * 16;
		assertEquals(engine.getMinLightSection(), ChunkLightRestore.stage(
			rows(row(y, "block", new byte[DataLayer.SIZE])), engine).getFirst().sectionY());
		assertThrows(IllegalArgumentException.class, () -> ChunkLightRestore.stage(
			rows(row(y, "sky", new byte[DataLayer.SIZE])), engine));
		assertFalse(engine.hasLightWork());
	}

	@Test
	void refusesQueuedDataThatMatchesTheSnapshotButIsNotPublished() {
		var engine = new LevelLightEngine(new LightChunkGetter() {
			@Override
			public LightChunk getChunkForLighting(int x, int z) {
				throw new AssertionError("light publication verification consulted a live chunk");
			}

			@Override
			public EmptyBlockGetter getLevel() {
				return EmptyBlockGetter.INSTANCE;
			}
		}, true, false);
		var chunk = new ChunkPos(-2, 3);
		int y = engine.getMinLightSection();
		var section = SectionPos.of(chunk, y);
		var point = new BlockPos(chunk.getMinBlockX() + 5, y * 16 + 7, chunk.getMinBlockZ() + 12);
		var queued = new DataLayer();
		queued.set(5, 7, 12, 13);
		engine.queueSectionData(LightLayer.BLOCK, section, queued);
		var block = engine.getLayerListener(LightLayer.BLOCK);
		assertSame(queued, block.getDataLayerData(section));
		assertEquals(0, block.getLightValue(point));
		var staged = ChunkLightRestore.stage(rows(row(y * 16, "block", queued.getData())), engine);
		// A queued layer is not a verdict for this caller: the flag restore runs at a paused tail, and a later tail reads
		// the publication the engine has not written yet. The capture below still refuses the same state, because a
		// capture has no later tail of its own.
		var moved = assertThrows(ResidentChunkLightBoundary.PublicationMoved.class,
			() -> ResidentChunkLightBoundary.requirePublishedLayers(engine, chunk, staged));
		assertEquals("published native light is not the snapshot's yet: QUEUED", moved.getMessage());
		var writer = new CanonicalWriter().rootCompound();
		assertEquals("native target light still has queued layers", assertThrows(IllegalStateException.class,
			() -> ResidentChunkLightBoundary.capturePublishedLayers(engine, chunk, writer)).getMessage());
		var foreignWriter = new CanonicalWriter().rootCompound();
		ResidentChunkLightBoundary.capturePublishedLayers(engine, new ChunkPos(-1, 3), foreignWriter);
		var foreign = CanonicalReader.decodeRoot(foreignWriter.end().toByteArray(), new CanonicalReader.Limits(1024, 16, 64));
		assertTrue(foreign.getList("light").orElseThrow().isEmpty());
		ResidentChunkLightBoundary.requirePublishedLayers(engine, new ChunkPos(-1, 3), List.of());
		engine.queueSectionData(LightLayer.BLOCK, section, null);
		var missing = assertThrows(IllegalStateException.class,
			() -> ResidentChunkLightBoundary.requirePublishedLayers(engine, chunk, staged));
		assertEquals("published native light is not the snapshot's: MISSING", missing.getMessage());
		assertFalse(missing instanceof ResidentChunkLightBoundary.PublicationMoved,
			"a layer the engine never queued is no later tail's to fix");
	}

	@Test
	void retainsPaddedSectionsPackedNibbleOrderAndOmittedLayers() {
		var first = new DataLayer();
		first.set(5, 7, 12, 13);
		first.set(4, 7, 12, 9);
		var rows = rows(row(-80, "block", first.getData()), row(-80, "sky", new byte[DataLayer.SIZE]),
			row(320, "sky", new byte[DataLayer.SIZE]));
		var light = ChunkLightRestore.read(rows, -5, 21, true, true);
		assertEquals(3, light.size());
		assertEquals(-5, light.getFirst().sectionY());
		assertEquals(LightLayer.BLOCK, light.getFirst().light());
		assertEquals(13, light.getFirst().data().get(5, 7, 12));
		assertEquals(9, light.getFirst().data().get(4, 7, 12));
		assertEquals(0, light.getFirst().data().get(12, 7, 5));
		assertArrayEquals(first.getData(), light.getFirst().data().getData());
		assertEquals(20, light.getLast().sectionY());
		assertEquals(LightLayer.SKY, light.getLast().light());
		assertTrue(ChunkLightRestore.read(new ListTag(), -5, 21, true, true).isEmpty());
	}

	@Test
	void stagesIndependentDataLayerStorage() {
		var row = row(0, "sky", new byte[DataLayer.SIZE]);
		var layer = ChunkLightRestore.read(rows(row), -5, 21, true, true).getFirst().data();
		layer.set(1, 2, 3, 15);
		assertArrayEquals(new byte[DataLayer.SIZE], row.getByteArray("data").orElseThrow());
	}

	@Test
	void refusesInvalidLengthAlignmentRangeAndLayer() {
		assertRefuses(row(0, "block", new byte[DataLayer.SIZE - 1]));
		assertRefuses(row(-79, "block", new byte[DataLayer.SIZE]));
		assertRefuses(row(-96, "block", new byte[DataLayer.SIZE]));
		assertRefuses(row(336, "sky", new byte[DataLayer.SIZE]));
		assertRefuses(row(0, "foo", new byte[DataLayer.SIZE]));
	}

	@Test
	void refusesSkyWhenNotSupportedAndRejectsUnknownExtraKey() {
		var sky = row(0, "sky", new byte[DataLayer.SIZE]);
		assertThrows(IllegalArgumentException.class, () -> ChunkLightRestore.read(rows(sky), -5, 21, true, false));
		var block = row(0, "block", new byte[DataLayer.SIZE]);
		block.putInt("unexpected", 0);
		assertRefuses(block);
	}

	@Test
	void refusesDuplicatesAndUnorderedPairs() {
		var first = row(0, "sky", new byte[DataLayer.SIZE]);
		assertThrows(IllegalArgumentException.class, () -> ChunkLightRestore.read(rows(first, first), -5, 21, true, true));
		var second = row(0, "block", new byte[DataLayer.SIZE]);
		assertThrows(IllegalArgumentException.class, () -> ChunkLightRestore.read(rows(first, second), -5, 21, true, true));
	}

	@Test
	void acceptsAnEmptySectionRangeAndNoRows() {
		assertTrue(ChunkLightRestore.read(new ListTag(), 5, 5, true, true).isEmpty(),
			"a range with no section still stages the rows it was given, which is none");
	}

	@Test
	void acceptsAsManyRowsAsTheSupportedLayersAndSectionsAllow() {
		// Four sections times two supported layers is eight slots, and a row in every one of them is still a valid count.
		var rows = rows(row(0, "block", new byte[DataLayer.SIZE]), row(0, "sky", new byte[DataLayer.SIZE]),
			row(16, "block", new byte[DataLayer.SIZE]), row(16, "sky", new byte[DataLayer.SIZE]),
			row(32, "block", new byte[DataLayer.SIZE]), row(32, "sky", new byte[DataLayer.SIZE]),
			row(48, "block", new byte[DataLayer.SIZE]), row(48, "sky", new byte[DataLayer.SIZE]));
		assertEquals(8, ChunkLightRestore.read(rows, 0, 4, true, true).size());
	}

	private static void assertRefuses(CompoundTag row) {
		assertThrows(IllegalArgumentException.class, () -> ChunkLightRestore.read(rows(row), -5, 21, true, true));
	}

	private static CompoundTag row(int y, String layer, byte[] packed) {
		var row = new CompoundTag();
		row.putInt("y", y);
		row.putString("layer", layer);
		row.putByteArray("data", packed);
		return row;
	}

	private static ListTag rows(CompoundTag... entries) {
		var rows = new ListTag();
		for (var row : entries) rows.add(row);
		return rows;
	}
}
